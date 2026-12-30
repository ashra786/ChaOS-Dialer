package main

import (
	"context"
	"crypto/rand"
	"crypto/subtle"
	"encoding/hex"
	"encoding/json"
	"errors"
	"log"
	"net/http"
	"os"
	"os/signal"
	"regexp"
	"strconv"
	"strings"
	"sync"
	"syscall"
	"time"

	"github.com/gorilla/websocket"
)

var (
	sha256HexRe = regexp.MustCompile(`^[0-9a-fA-F]{64}$`)
	chaosIDRe   = regexp.MustCompile(`^[a-zA-Z0-9._-]{3,40}$`)
)

type UserRecord struct {
	UserID       string     `json:"userId"`
	DisplayName  string     `json:"displayName"`
	PhoneHash    string     `json:"-"` // salted SHA-256 hex only; never plaintext phone numbers
	SessionToken string     `json:"-"`
	Push         PushTarget `json:"-"`
	CreatedAt    time.Time  `json:"createdAt"`
}

type SignalMessage struct {
	Type      string          `json:"type"`
	CallID    string          `json:"callId,omitempty"`
	From      string          `json:"from,omitempty"`
	To        string          `json:"to,omitempty"`
	MediaType string          `json:"mediaType,omitempty"`
	Payload   json.RawMessage `json:"payload,omitempty"`
	Timestamp int64           `json:"timestamp"`
}

type Registry struct {
	mu           sync.RWMutex
	users        map[string]*UserRecord
	phoneIndex   map[string]string
	conns        map[string]*ClientConn
	pushDispatch PushDispatcher
}

type ClientConn struct {
	userID string
	ws     *websocket.Conn
	send   chan []byte
}

func newRegistry(dispatch PushDispatcher) *Registry {
	return &Registry{
		users:        make(map[string]*UserRecord),
		phoneIndex:   make(map[string]string),
		conns:        make(map[string]*ClientConn),
		pushDispatch: dispatch,
	}
}

func randomToken(numBytes int) (string, error) {
	buf := make([]byte, numBytes)
	if _, err := rand.Read(buf); err != nil {
		return "", err
	}
	return hex.EncodeToString(buf), nil
}

func (r *Registry) register(userID, displayName, phoneHash string, push PushTarget) (*UserRecord, error) {
	if !chaosIDRe.MatchString(userID) {
		return nil, errors.New("userId must be 3-40 alphanumeric characters (._-)")
	}
	if phoneHash != "" && !sha256HexRe.MatchString(phoneHash) {
		return nil, errors.New("phoneHash must be a 64-char hex salted SHA-256 digest")
	}
	token, err := randomToken(32)
	if err != nil {
		return nil, err
	}
	normHash := strings.ToLower(strings.TrimSpace(phoneHash))
	if displayName == "" {
		displayName = userID
	}

	r.mu.Lock()
	defer r.mu.Unlock()

	if _, exists := r.users[userID]; exists {
		return nil, errors.New("userId already registered")
	}
	if normHash != "" {
		if _, taken := r.phoneIndex[normHash]; taken {
			return nil, errors.New("phoneHash already linked to another account")
		}
	}

	rec := &UserRecord{
		UserID:       userID,
		DisplayName:  displayName,
		PhoneHash:    normHash,
		SessionToken: token,
		Push:         push,
		CreatedAt:    time.Now().UTC(),
	}
	r.users[userID] = rec
	if normHash != "" {
		r.phoneIndex[normHash] = userID
	}
	return rec, nil
}

func (r *Registry) authenticate(userID, token string) bool {
	if userID == "" || token == "" {
		return false
	}
	r.mu.RLock()
	rec := r.users[userID]
	r.mu.RUnlock()
	if rec == nil {
		return false
	}
	return subtle.ConstantTimeCompare([]byte(rec.SessionToken), []byte(token)) == 1
}

func (r *Registry) lookup(userID, phoneHash string) (found bool, targetID string, online bool) {
	r.mu.RLock()
	defer r.mu.RUnlock()

	var rec *UserRecord
	if userID != "" {
		rec = r.users[userID]
	} else if phoneHash != "" {
		if mappedID, ok := r.phoneIndex[strings.ToLower(strings.TrimSpace(phoneHash))]; ok {
			rec = r.users[mappedID]
		}
	}
	if rec == nil {
		return false, "", false
	}
	_, isOnline := r.conns[rec.UserID]
	return true, rec.UserID, isOnline
}

func (r *Registry) attach(c *ClientConn) {
	r.mu.Lock()
	if old := r.conns[c.userID]; old != nil && old != c {
		close(old.send)
		_ = old.ws.Close()
	}
	r.conns[c.userID] = c
	r.mu.Unlock()
}

func (r *Registry) detach(c *ClientConn) {
	r.mu.Lock()
	if cur := r.conns[c.userID]; cur == c {
		delete(r.conns, c.userID)
		close(c.send)
	}
	r.mu.Unlock()
}

func (r *Registry) route(msg SignalMessage) bool {
	data, err := json.Marshal(msg)
	if err != nil {
		return false
	}
	r.mu.RLock()
	dst := r.conns[msg.To]
	dstUser := r.users[msg.To]
	r.mu.RUnlock()

	if dst != nil {
		select {
		case dst.send <- data:
			return true
		default:
			return false
		}
	}
	if msg.Type == "call_invite" && dstUser != nil && r.pushDispatch != nil {
		_ = r.pushDispatch.SendIncomingCallWake(dstUser.UserID, dstUser.Push, WakeSignal{
			CallID:     msg.CallID,
			CallerID:   msg.From,
			MediaType:  msg.MediaType,
			SignalType: "incoming_call",
		})
	}
	return false
}

func writeJSON(w http.ResponseWriter, status int, v any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}

func parseBearer(r *http.Request) (userID, token string) {
	userID = strings.TrimSpace(r.Header.Get("X-Chaos-User"))
	auth := strings.TrimSpace(r.Header.Get("Authorization"))
	if strings.HasPrefix(strings.ToLower(auth), "bearer ") {
		token = strings.TrimSpace(auth[7:])
	}
	if userID == "" {
		userID = strings.TrimSpace(r.URL.Query().Get("userId"))
	}
	if token == "" {
		token = strings.TrimSpace(r.URL.Query().Get("token"))
	}
	return userID, token
}

func main() {
	port := strings.TrimSpace(os.Getenv("PORT"))
	if port == "" {
		port = "8443"
	}
	turnHost := strings.TrimSpace(os.Getenv("TURN_HOST"))
	if turnHost == "" {
		turnHost = "turn.example.com"
	}
	turnSecret := os.Getenv("TURN_SHARED_SECRET")
	if turnSecret == "" {
		log.Fatal("TURN_SHARED_SECRET is required")
	}
	ttl := 3600
	if raw := strings.TrimSpace(os.Getenv("TURN_TTL_SECONDS")); raw != "" {
		if parsed, err := strconv.Atoi(raw); err == nil && parsed > 0 {
			ttl = parsed
		}
	}
	allowedOrigin := strings.TrimSpace(os.Getenv("ALLOWED_ORIGIN"))

	upgrader := websocket.Upgrader{
		ReadBufferSize:  4096,
		WriteBufferSize: 4096,
		CheckOrigin: func(r *http.Request) bool {
			if allowedOrigin == "" {
				return true // native Android clients omit browser Origin header
			}
			origin := r.Header.Get("Origin")
			return origin == "" || origin == allowedOrigin
		},
	}

	reg := newRegistry(LoggingPushDispatcher{})
	mux := http.NewServeMux()

	mux.HandleFunc("GET /healthz", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusOK, map[string]any{
			"status": "ok",
			"time":   time.Now().UTC().Format(time.RFC3339),
		})
	})

	mux.HandleFunc("POST /v1/register", func(w http.ResponseWriter, r *http.Request) {
		r.Body = http.MaxBytesReader(w, r.Body, 16<<10)
		var req struct {
			UserID      string     `json:"userId"`
			DisplayName string     `json:"displayName"`
			PhoneHash   string     `json:"phoneHash"`
			Push        PushTarget `json:"push"`
		}
		if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
			return
		}
		rec, err := reg.register(strings.TrimSpace(req.UserID), strings.TrimSpace(req.DisplayName), req.PhoneHash, req.Push)
		if err != nil {
			writeJSON(w, http.StatusConflict, map[string]string{"error": err.Error()})
			return
		}
		writeJSON(w, http.StatusCreated, map[string]any{
			"userId":       rec.UserID,
			"displayName":  rec.DisplayName,
			"sessionToken": rec.SessionToken,
		})
	})

	mux.HandleFunc("POST /v1/lookup", func(w http.ResponseWriter, r *http.Request) {
		uid, tok := parseBearer(r)
		if !reg.authenticate(uid, tok) {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}
		r.Body = http.MaxBytesReader(w, r.Body, 8<<10)
		var req struct {
			UserID    string `json:"userId"`
			PhoneHash string `json:"phoneHash"`
		}
		if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json"})
			return
		}
		found, targetID, online := reg.lookup(strings.TrimSpace(req.UserID), req.PhoneHash)
		writeJSON(w, http.StatusOK, map[string]any{
			"found":  found,
			"userId": targetID,
			"online": online,
		})
	})

	mux.HandleFunc("GET /v1/turn-credentials", func(w http.ResponseWriter, r *http.Request) {
		uid, tok := parseBearer(r)
		if !reg.authenticate(uid, tok) {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}
		creds := generateTurnCredentials(turnHost, turnSecret, uid, ttl)
		writeJSON(w, http.StatusOK, creds)
	})

	mux.HandleFunc("GET /ws", func(w http.ResponseWriter, r *http.Request) {
		uid, tok := parseBearer(r)
		if !reg.authenticate(uid, tok) {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}
		ws, err := upgrader.Upgrade(w, r, nil)
		if err != nil {
			return
		}
		client := &ClientConn{
			userID: uid,
			ws:     ws,
			send:   make(chan []byte, 64),
		}
		reg.attach(client)
		log.Printf("ws connected user=%s", uid)

		go func() {
			pingTicker := time.NewTicker(25 * time.Second)
			defer pingTicker.Stop()
			defer ws.Close()
			for {
				select {
				case payload, ok := <-client.send:
					_ = ws.SetWriteDeadline(time.Now().Add(10 * time.Second))
					if !ok {
						_ = ws.WriteMessage(websocket.CloseMessage, []byte{})
						return
					}
					if err := ws.WriteMessage(websocket.TextMessage, payload); err != nil {
						return
					}
				case <-pingTicker.C:
					_ = ws.SetWriteDeadline(time.Now().Add(10 * time.Second))
					if err := ws.WriteMessage(websocket.PingMessage, nil); err != nil {
						return
					}
				}
			}
		}()

		ws.SetReadLimit(64 << 10)
		_ = ws.SetReadDeadline(time.Now().Add(65 * time.Second))
		ws.SetPongHandler(func(string) error {
			return ws.SetReadDeadline(time.Now().Add(65 * time.Second))
		})

		for {
			_, raw, err := ws.ReadMessage()
			if err != nil {
				break
			}
			_ = ws.SetReadDeadline(time.Now().Add(65 * time.Second))

			var msg SignalMessage
			if err := json.Unmarshal(raw, &msg); err != nil {
				continue
			}
			msg.From = uid
			msg.Timestamp = time.Now().UTC().UnixMilli()

			switch msg.Type {
			case "heartbeat":
				ack, _ := json.Marshal(SignalMessage{Type: "heartbeat_ack", Timestamp: msg.Timestamp})
				select {
				case client.send <- ack:
				default:
				}
			case "call_invite", "call_ringing", "call_answer", "call_reject", "call_cancel", "call_hangup", "ice_candidate":
				if msg.To != "" {
					delivered := reg.route(msg)
					if !delivered && msg.Type == "call_invite" {
						notice, _ := json.Marshal(SignalMessage{
							Type:      "peer_offline",
							CallID:    msg.CallID,
							To:        uid,
							From:      msg.To,
							Timestamp: msg.Timestamp,
						})
						select {
						case client.send <- notice:
						default:
						}
					}
				}
			}
		}

		reg.detach(client)
		log.Printf("ws disconnected user=%s", uid)
	})

	srv := &http.Server{
		Addr:              ":" + port,
		Handler:           mux,
		ReadHeaderTimeout: 10 * time.Second,
	}

	stop := make(chan os.Signal, 1)
	signal.Notify(stop, syscall.SIGINT, syscall.SIGTERM)

	go func() {
		log.Printf("ChaOS Dialer signaling server listening on :%s", port)
		if err := srv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			log.Fatalf("server error: %v", err)
		}
	}()

	<-stop
	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	_ = srv.Shutdown(ctx)
}
