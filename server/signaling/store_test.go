package main

import (
	"context"
	"errors"
	"testing"
)

type fakeStore struct {
	byID    map[string]*UserRecord
	byPhone map[string]*UserRecord
}

func newFakeStore() *fakeStore {
	return &fakeStore{
		byID:    make(map[string]*UserRecord),
		byPhone: make(map[string]*UserRecord),
	}
}

func (f *fakeStore) Create(_ context.Context, rec *UserRecord) error {
	if _, ok := f.byID[rec.UserID]; ok {
		return errors.New("userId already registered")
	}
	if rec.PhoneHash != "" {
		if _, ok := f.byPhone[rec.PhoneHash]; ok {
			return errors.New("phoneHash already linked to another account")
		}
	}
	cp := *rec
	cp.SessionToken = ""
	f.byID[rec.UserID] = &cp
	if rec.PhoneHash != "" {
		f.byPhone[rec.PhoneHash] = &cp
	}
	return nil
}

func (f *fakeStore) GetByUserID(_ context.Context, userID string) (*UserRecord, error) {
	return f.byID[userID], nil
}

func (f *fakeStore) GetByPhoneHash(_ context.Context, phoneHash string) (*UserRecord, error) {
	return f.byPhone[phoneHash], nil
}

func (f *fakeStore) Ping(_ context.Context) error { return nil }
func (f *fakeStore) BackendName() string          { return "fake" }

func TestRegisterSurvivesRegistryRestart(t *testing.T) {
	ctx := context.Background()
	store := newFakeStore()
	phoneHash := hashTokenSHA256("+919876543210")

	reg1 := newRegistry(nil, store)
	rec, err := reg1.register(ctx, "ashra_01", "Ashraful", phoneHash, "", PushTarget{})
	if err != nil {
		t.Fatalf("register failed: %v", err)
	}
	if rec.SessionToken == "" || rec.SessionTokenHash == "" {
		t.Fatal("expected session token and hash to be populated")
	}
	if rec.SessionToken == rec.SessionTokenHash {
		t.Fatal("token must be hashed, not stored plaintext")
	}

	// Simulate fresh Render restart (empty RAM cache, same persistent store)
	reg2 := newRegistry(nil, store)
	if !reg2.authenticate(ctx, "ashra_01", rec.SessionToken) {
		t.Fatal("expected authentication to succeed after restart")
	}
	if reg2.authenticate(ctx, "ashra_01", "wrong-token") {
		t.Fatal("wrong token must fail")
	}
	found, targetID, online := reg2.lookup(ctx, "", phoneHash)
	if !found || targetID != "ashra_01" || online {
		t.Fatalf("unexpected lookup result: found=%v target=%s online=%v", found, targetID, online)
	}
	if _, err := reg2.register(ctx, "ashra_01", "Dup", "", "", PushTarget{}); err == nil {
		t.Fatal("duplicate userId must be rejected")
	}
	if _, err := reg2.register(ctx, "other_02", "DupPhone", phoneHash, "", PushTarget{}); err == nil {
		t.Fatal("duplicate phoneHash must be rejected")
	}
}
