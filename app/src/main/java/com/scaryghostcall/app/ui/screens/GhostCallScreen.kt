package com.scaryghostcall.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scaryghostcall.app.model.CallMessage
import com.scaryghostcall.app.model.CallPhase
import com.scaryghostcall.app.model.GhostCallUiState
import com.scaryghostcall.app.ui.components.GhostCharacter
import com.scaryghostcall.app.ui.components.MicWaveformView
import com.scaryghostcall.app.ui.components.SpookyAtmosphereBackground
import com.scaryghostcall.app.ui.theme.AbyssPurple
import com.scaryghostcall.app.ui.theme.BloodCrimson
import com.scaryghostcall.app.ui.theme.CryptPurple
import com.scaryghostcall.app.ui.theme.EctoplasmCyan
import com.scaryghostcall.app.ui.theme.GhostGlowGreen
import com.scaryghostcall.app.ui.theme.SpectralLavender
import com.scaryghostcall.app.ui.theme.VoidBlack
import com.scaryghostcall.app.ui.theme.WarningAmber

@Composable
fun GhostCallScreen(
    uiState: GhostCallUiState,
    onToggleMic: () -> Unit,
    onSendTyped: (String) -> Unit,
    onEndCall: () -> Unit
) {
    val listState = rememberLazyListState()
    var showKeyboardFallback by remember { mutableStateOf(false) }
    var typedText by remember { mutableStateOf("") }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SpookyAtmosphereBackground(ghostState = uiState.ghostState)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Call Header: Ghost Identity, Timer & Status Indicator
            Surface(
                color = AbyssPurple.copy(alpha = 0.72f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, SpectralLavender.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "العفريت زغلول 👻",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = formatDuration(uiState.durationSeconds),
                            color = EctoplasmCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${uiState.statusTextEn}  •  ${uiState.statusTextAr}",
                        color = GhostGlowGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Central Animated Ghost Character (anchored in the middle)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.05f),
                contentAlignment = Alignment.Center
            ) {
                GhostCharacter(
                    state = uiState.ghostState,
                    micLevel = uiState.micLevel,
                    speechAmplitude = uiState.speechAmplitude,
                    isConnecting = uiState.callPhase == CallPhase.CONNECTING,
                    size = 240.dp
                )
            }

            // Live partial speech preview or subtle error banner
            AnimatedVisibility(visible = uiState.partialTranscript.isNotBlank()) {
                Surface(
                    color = EctoplasmCyan.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Text(
                        text = "بتقول: \"${uiState.partialTranscript}\"",
                        color = EctoplasmCyan,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(visible = uiState.errorBanner != null) {
                Surface(
                    color = WarningAmber.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Text(
                        text = uiState.errorBanner.orEmpty(),
                        color = WarningAmber,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Compact live transcript feed
            Surface(
                color = AbyssPurple.copy(alpha = 0.62f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.75f)
            ) {
                if (uiState.messages.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (uiState.callPhase == CallPhase.CONNECTING) {
                                "الخط بيجمع مع عالم الأشباح..."
                            } else {
                                "اتكلم في المايك، العفريت سامعك!"
                            },
                            color = SpectralLavender.copy(alpha = 0.7f),
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.messages, key = { it.id }) { msg ->
                            TranscriptBubble(message = msg)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Subtle real-time Microphone Waveform
            MicWaveformView(
                isActive = uiState.isListening,
                micLevel = uiState.micLevel
            )

            // Optional fallback text box if device lacks offline Arabic SpeechRecognizer
            AnimatedVisibility(visible = showKeyboardFallback) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = typedText,
                        onValueChange = { typedText = it },
                        placeholder = { Text("اكتب للعفريت بالمصري...", fontSize = 13.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EctoplasmCyan,
                            unfocusedBorderColor = SpectralLavender.copy(alpha = 0.4f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (typedText.isNotBlank()) {
                                onSendTyped(typedText)
                                typedText = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(EctoplasmCyan, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "إرسال",
                            tint = VoidBlack
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Call Controls: Keyboard fallback toggle | Microphone Button | End Call Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showKeyboardFallback = !showKeyboardFallback },
                    shape = CircleShape,
                    color = CryptPurple.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, SpectralLavender.copy(alpha = 0.3f)),
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = "كتابة بديلة",
                            tint = SpectralLavender
                        )
                    }
                }

                FloatingActionButton(
                    onClick = onToggleMic,
                    shape = CircleShape,
                    containerColor = when {
                        uiState.isListening -> EctoplasmCyan
                        uiState.isMicMuted -> CryptPurple
                        else -> SpectralLavender
                    },
                    contentColor = if (uiState.isMicMuted) Color.White else VoidBlack,
                    modifier = Modifier.size(72.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isMicMuted || !uiState.isListening) {
                            Icons.Rounded.MicOff
                        } else {
                            Icons.Rounded.Mic
                        },
                        contentDescription = "الميكروفون",
                        modifier = Modifier.size(32.dp)
                    )
                }

                FloatingActionButton(
                    onClick = onEndCall,
                    shape = CircleShape,
                    containerColor = BloodCrimson,
                    contentColor = Color.White,
                    modifier = Modifier.size(66.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "إنهاء المكالمة",
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TranscriptBubble(message: CallMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isGhost) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            color = if (message.isGhost) CryptPurple else EctoplasmCyan.copy(alpha = 0.22f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (message.isGhost) {
                    SpectralLavender.copy(alpha = 0.25f)
                } else {
                    EctoplasmCyan.copy(alpha = 0.4f)
                }
            )
        ) {
            Text(
                text = if (message.isGhost) "👻 ${message.text}" else "🎙️ ${message.text}",
                color = Color.White,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

private fun formatDuration(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "%02d:%02d".format(mins, secs)
}
