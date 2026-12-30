package com.hyperdial.app.ui.incall

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdial.app.data.util.PhoneNumberHelper
import com.hyperdial.app.telecom.voip.VoipCallController
import com.hyperdial.app.telecom.voip.VoipCallPhase
import com.hyperdial.app.telecom.voip.VoipCallUiState
import com.hyperdial.app.ui.theme.HyperGreen
import com.hyperdial.app.ui.theme.HyperRed
import kotlinx.coroutines.delay

@Composable
fun VoipInCallOverlay(
    state: VoipCallUiState
) {
    val context = LocalContext.current
    var elapsedSec by remember(state.callId, state.phase) { mutableLongStateOf(0L) }

    val answerPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) {
            VoipCallController.onSystemAnswer()
        } else {
            Toast.makeText(context, "Microphone permission is required to answer", Toast.LENGTH_SHORT).show()
            VoipCallController.declineIncomingCall()
        }
    }

    LaunchedEffect(state.phase, state.callId) {
        if (state.phase == VoipCallPhase.ACTIVE) {
            while (true) {
                delay(1000L)
                elapsedSec += 1L
            }
        }
    }

    val statusText = when (state.phase) {
        VoipCallPhase.ACTIVE -> PhoneNumberHelper.formatCallTimer(elapsedSec)
        VoipCallPhase.RINGING_IN -> "Incoming internet call…"
        VoipCallPhase.RINGING_OUT -> "Ringing…"
        VoipCallPhase.CONNECTING -> "Connecting…"
        else -> state.statusMessage
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 40.dp)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1C2430)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = HyperGreen,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = state.peerDisplayNumber.ifBlank { state.peerUserId },
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "WebRTC · $statusText",
                color = Color(0xFFB4BCC8),
                fontSize = 15.sp
            )
        }

        if (state.phase == VoipCallPhase.RINGING_IN) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                VoipCircleAction(
                    icon = Icons.Rounded.CallEnd,
                    label = "Decline",
                    container = HyperRed,
                    onClick = VoipCallController::declineIncomingCall
                )
                VoipCircleAction(
                    icon = Icons.Rounded.Call,
                    label = "Answer",
                    container = HyperGreen,
                    onClick = {
                        if (VoipCallController.hasMediaPermissions(context, state.mediaType)) {
                            VoipCallController.onSystemAnswer()
                        } else {
                            answerPermLauncher.launch(
                                VoipCallController.requiredRuntimePermissions(state.mediaType)
                            )
                        }
                    }
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    VoipCircleAction(
                        icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = if (state.isMuted) "Unmute" else "Mute",
                        container = if (state.isMuted) Color.White else Color(0xFF1E222A),
                        tint = if (state.isMuted) Color.Black else Color.White,
                        onClick = VoipCallController::toggleMute
                    )
                    VoipCircleAction(
                        icon = Icons.Rounded.VolumeUp,
                        label = "Speaker",
                        container = if (state.isSpeakerOn) Color.White else Color(0xFF1E222A),
                        tint = if (state.isSpeakerOn) Color.Black else Color.White,
                        onClick = VoipCallController::toggleSpeaker
                    )
                }
                VoipCircleAction(
                    icon = Icons.Rounded.CallEnd,
                    label = "End",
                    container = HyperRed,
                    onClick = VoipCallController::hangUp
                )
            }
        }
    }
}

@Composable
private fun VoipCircleAction(
    icon: ImageVector,
    label: String,
    container: Color,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(container)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = Color(0xFFD0D5DC),
            fontSize = 12.5.sp
        )
    }
}
