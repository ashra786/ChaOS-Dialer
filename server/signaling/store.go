package main

import (
	"bytes"
	"context"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strings"
	"time"
)

func hashTokenSHA256(token string) string {
	sum := sha256.Sum256([]byte(token))
	return hex.EncodeToString(sum[:])
}

// AccountStore persists signaling accounts so User IDs and linked phone hashes
// survive Render free-tier restarts and sleeps.
type AccountStore interface {
	Create(ctx context.Context, rec *UserRecord) error
	GetByUserID(ctx context.Context, userID string) (*UserRecord, error)
	GetByPhoneHash(ctx context.Context, phoneHash string) (*UserRecord, error)
	Ping(ctx context.Context) error
	BackendName() string
}

type supabaseRow struct {
	UserID           string    `json:"user_id"`
	DisplayName      string    `json:"display_name"`
	PhoneHash        *string   `json:"phone_hash,omitempty"`
	SessionTokenHash string    `json:"session_token_hash"`
	RecoveryPinHash  *string   `json:"recovery_pin_hash,omitempty"`
	PushProvider     string    `json:"push_provider,omitempty"`
	PushEndpoint     string    `json:"push_endpoint,omitempty"`
	PushToken        string    `json:"push_token,omitempty"`
	CreatedAt        time.Time `json:"created_at,omitempty"`
}

func (row supabaseRow) toUserRecord() *UserRecord {
	ph := ""
	if row.PhoneHash != nil {
		ph = *row.PhoneHash
	}
	pin := ""
	if row.RecoveryPinHash != nil {
		pin = *row.RecoveryPinHash
	}
	return &UserRecord{
		UserID:           row.UserID,
		DisplayName:      row.DisplayName,
		PhoneHash:        ph,
		SessionTokenHash: row.SessionTokenHash,
		RecoveryPinHash:  pin,
		Push: PushTarget{
			Transport: PushTransport(row.PushProvider),
			Token:     row.PushToken,
		},
		CreatedAt: row.CreatedAt,
	}
}

type SupabaseStore struct {
	baseURL string
	apiKey  string
	client  *http.Client
}

func newSupabaseStore(rawURL, apiKey string) *SupabaseStore {
	return &SupabaseStore{
		baseURL: strings.TrimRight(strings.TrimSpace(rawURL), "/"),
		apiKey:  strings.TrimSpace(apiKey),
		client:  &http.Client{Timeout: 8 * time.Second},
	}
}

func (s *SupabaseStore) BackendName() string { return "supabase" }

func (s *SupabaseStore) setHeaders(req *http.Request) {
	req.Header.Set("apikey", s.apiKey)
	// Modern sb_secret_ keys are NOT JWTs — only send Authorization: Bearer for legacy JWT service_role keys
	if !strings.HasPrefix(s.apiKey, "sb_secret_") && !strings.HasPrefix(s.apiKey, "sb_publishable_") {
		req.Header.Set("Authorization", "Bearer "+s.apiKey)
	}
	req.Header.Set("Content-Type", "application/json")
}

func (s *SupabaseStore) Create(ctx context.Context, rec *UserRecord) error {
	var ph *string
	if rec.PhoneHash != "" {
		v := strings.ToLower(strings.TrimSpace(rec.PhoneHash))
		ph = &v
	}
	var pin *string
	if rec.RecoveryPinHash != "" {
		v := strings.ToLower(strings.TrimSpace(rec.RecoveryPinHash))
		pin = &v
	}
	row := supabaseRow{
		UserID:           rec.UserID,
		DisplayName:      rec.DisplayName,
		PhoneHash:        ph,
		SessionTokenHash: rec.SessionTokenHash,
		RecoveryPinHash:  pin,
		PushProvider:     string(rec.Push.Transport),
		PushEndpoint:     "",
		PushToken:        rec.Push.Token,
		CreatedAt:        rec.CreatedAt,
	}
	body, err := json.Marshal(row)
	if err != nil {
		return err
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, s.baseURL+"/rest/v1/signaling_users", bytes.NewReader(body))
	if err != nil {
		return err
	}
	s.setHeaders(req)
	req.Header.Set("Prefer", "return=minimal")

	resp, err := s.client.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()

	if resp.StatusCode >= 200 && resp.StatusCode < 300 {
		return nil
	}
	errBody, _ := io.ReadAll(io.LimitReader(resp.Body, 2048))
	msg := string(errBody)
	if resp.StatusCode == http.StatusConflict || strings.Contains(msg, "23505") {
		if strings.Contains(msg, "phone_hash") {
			return errors.New("phoneHash already linked to another account")
		}
		return errors.New("userId already registered")
	}
	return fmt.Errorf("supabase insert failed (%d): %s", resp.StatusCode, strings.TrimSpace(msg))
}

func (s *SupabaseStore) queryOne(ctx context.Context, filterColumn, filterValue string) (*UserRecord, error) {
	q := url.Values{}
	q.Set("select", "user_id,display_name,phone_hash,session_token_hash,recovery_pin_hash,push_provider,push_endpoint,push_token,created_at")
	q.Set(filterColumn, "eq."+filterValue)
	q.Set("limit", "1")
	endpoint := s.baseURL + "/rest/v1/signaling_users?" + q.Encode()

	req, err := http.NewRequestWithContext(ctx, http.MethodGet, endpoint, nil)
	if err != nil {
		return nil, err
	}
	s.setHeaders(req)

	resp, err := s.client.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		errBody, _ := io.ReadAll(io.LimitReader(resp.Body, 1024))
		return nil, fmt.Errorf("supabase query failed (%d): %s", resp.StatusCode, strings.TrimSpace(string(errBody)))
	}
	var rows []supabaseRow
	if err := json.NewDecoder(resp.Body).Decode(&rows); err != nil {
		return nil, err
	}
	if len(rows) == 0 {
		return nil, nil
	}
	return rows[0].toUserRecord(), nil
}

func (s *SupabaseStore) GetByUserID(ctx context.Context, userID string) (*UserRecord, error) {
	return s.queryOne(ctx, "user_id", userID)
}

func (s *SupabaseStore) GetByPhoneHash(ctx context.Context, phoneHash string) (*UserRecord, error) {
	return s.queryOne(ctx, "phone_hash", strings.ToLower(strings.TrimSpace(phoneHash)))
}

func (s *SupabaseStore) Ping(ctx context.Context) error {
	endpoint := s.baseURL + "/rest/v1/signaling_users?select=user_id&limit=1"
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, endpoint, nil)
	if err != nil {
		return err
	}
	s.setHeaders(req)
	resp, err := s.client.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	_, _ = io.Copy(io.Discard, io.LimitReader(resp.Body, 512))
	if resp.StatusCode != http.StatusOK {
		return fmt.Errorf("supabase ping failed (%d)", resp.StatusCode)
	}
	return nil
}
