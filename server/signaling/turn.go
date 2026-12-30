package main

import (
	"crypto/hmac"
	"crypto/sha1"
	"encoding/base64"
	"fmt"
	"time"
)

type TurnCredentials struct {
	Username string   `json:"username"`
	Password string   `json:"password"`
	TTL      int      `json:"ttl"`
	URIs     []string `json:"uris"`
}

// generateTurnCredentials creates short-lived coturn REST API credentials
// compatible with `use-auth-secret`. Never exposes static passwords to clients
// and never falls back to Google STUN servers (which may be blocked in China).
func generateTurnCredentials(host, secret, userID string, ttlSeconds int) TurnCredentials {
	if ttlSeconds <= 0 {
		ttlSeconds = 3600
	}
	expiry := time.Now().Add(time.Duration(ttlSeconds) * time.Second).Unix()
	username := fmt.Sprintf("%d:%s", expiry, userID)

	mac := hmac.New(sha1.New, []byte(secret))
	mac.Write([]byte(username))
	password := base64.StdEncoding.EncodeToString(mac.Sum(nil))

	return TurnCredentials{
		Username: username,
		Password: password,
		TTL:      ttlSeconds,
		URIs: []string{
			fmt.Sprintf("stun:%s:3478", host),
			fmt.Sprintf("turn:%s:3478?transport=udp", host),
			fmt.Sprintf("turn:%s:3478?transport=tcp", host),
			fmt.Sprintf("turns:%s:443?transport=tcp", host),
		},
	}
}
