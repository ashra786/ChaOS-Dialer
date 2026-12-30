package main

import "log"

type PushTransport string

const (
	PushNone        PushTransport = "NONE"
	PushFCM         PushTransport = "FCM"
	PushUnifiedPush PushTransport = "UNIFIED_PUSH"
	PushMiPush      PushTransport = "MIPUSH"
	PushHMS         PushTransport = "HMS"
	PushOPPO        PushTransport = "OPPO"
	PushVivo        PushTransport = "VIVO"
	PushHonor       PushTransport = "HONOR"
)

type PushTarget struct {
	Transport PushTransport `json:"transport"`
	Token     string        `json:"token"`
}

type WakeSignal struct {
	CallID     string `json:"callId"`
	CallerID   string `json:"callerId"`
	MediaType  string `json:"mediaType"`
	SignalType string `json:"signalType"`
}

// PushDispatcher abstracts wake-up notifications so the signaling server stays
// GMS-free and supports global (FCM/UnifiedPush) and China non-GMS (MiPush/HMS/OEM)
// transports behind a single interface.
type PushDispatcher interface {
	SendIncomingCallWake(userID string, target PushTarget, signal WakeSignal) error
}

type LoggingPushDispatcher struct{}

func (LoggingPushDispatcher) SendIncomingCallWake(userID string, target PushTarget, signal WakeSignal) error {
	if target.Transport == "" || target.Transport == PushNone || target.Token == "" {
		return nil
	}
	log.Printf("push wake queued user=%s transport=%s callId=%s media=%s",
		userID, target.Transport, signal.CallID, signal.MediaType)
	return nil
}
