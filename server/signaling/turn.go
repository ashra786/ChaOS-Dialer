package main

import (
	"crypto/hmac"
	"crypto/sha1"
	"encoding/base64"
	"fmt"
	"os"
	"strings"
	"time"
)

type TurnCredentials struct {
	Username string   `json:"username"`
	Password string   `json:"password"`
	TTL      int      `json:"ttl"`
	URIs     []string `json:"uris"`
}

// generateTurnCredentials creates short-lived coturn REST API credentials
// compatible with `use-auth-secret`. Also supports optional TURN_STATIC_USERNAME,
// TURN_STATIC_PASSWORD, and TURN_URIS env vars for free-tier TURN relay testing.
// Never exposes static passwords in the APK and never falls back to Google STUN servers.
func generateTurnCredentials(host, secret, userID string, ttlSeconds int) TurnCredentials {
	if ttlSeconds <= 0 {
		ttlSeconds = 3600
	}

	var uris []string
	if rawUris := strings.TrimSpace(os.Getenv("TURN_URIS")); rawUris != "" {
		for _, part := range strings.Split(rawUris, ",") {
			if u := strings.TrimSpace(part); u != "" {
				uris = append(uris, u)
			}
		}
	}
	if len(uris) == 0 {
		uris = []string{
			fmt.Sprintf("stun:%s:3478", host),
			fmt.Sprintf("turn:%s:3478?transport=udp", host),
			fmt.Sprintf("turn:%s:3478?transport=tcp", host),
			fmt.Sprintf("turns:%s:443?transport=tcp", host),
		}
	}

	staticUser := strings.TrimSpace(os.Getenv("TURN_STATIC_USERNAME"))
	staticPass := os.Getenv("TURN_STATIC_PASSWORD")
	if staticUser != "" && staticPass != "" {
		return TurnCredentials{
			Username: staticUser,
			Password: staticPass,
			TTL:      ttlSeconds,
			URIs:     uris,
		}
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
		URIs:     uris,
	}
}
