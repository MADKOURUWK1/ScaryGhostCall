package com.scaryghostcall.app.model

import java.util.UUID

enum class CallPhase {
    IDLE,
    CONNECTING,
    ACTIVE,
    ENDED
}

enum class GhostAnimationState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    LAUGHING,
    SURPRISED,
    ANGRY
}

enum class BrainMode(val displayLabel: String) {
    CONTEXTUAL_ENGINE("محرك العفريت الذكي (أوفلاين بالكامل)"),
    LOCAL_LLM("نموذج لغوي محلي LiteRT-LM (أوفلاين)")
}

data class CallMessage(
    val id: String = UUID.randomUUID().toString(),
    val isGhost: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val mood: GhostAnimationState = GhostAnimationState.SPEAKING
)

data class GhostReply(
    val text: String,
    val mood: GhostAnimationState,
    val playLaughSfx: Boolean = false,
    val detectedIntent: String = ""
)

data class CallHistoryRecord(
    val id: String = UUID.randomUUID().toString(),
    val startedAtMs: Long,
    val durationSeconds: Int,
    val engineUsed: String,
    val messages: List<CallMessage>
)

data class TtsStatusInfo(
    val isReady: Boolean = false,
    val isOfflineVoiceAvailable: Boolean = false,
    val localeTag: String = "ar-EG",
    val note: String = ""
)

data class SttStatusInfo(
    val isRecognizerAvailable: Boolean = false,
    val note: String = ""
)

data class GhostCallUiState(
    val callPhase: CallPhase = CallPhase.IDLE,
    val ghostState: GhostAnimationState = GhostAnimationState.IDLE,
    val statusTextEn: String = "Ghost is lurking...",
    val statusTextAr: String = "العفريت مستني مكالمتك...",
    val durationSeconds: Int = 0,
    val isMicMuted: Boolean = false,
    val isListening: Boolean = false,
    val micLevel: Float = 0f,
    val speechAmplitude: Float = 0f,
    val partialTranscript: String = "",
    val messages: List<CallMessage> = emptyList(),
    val activeBrainMode: BrainMode = BrainMode.CONTEXTUAL_ENGINE,
    val loadedModelName: String? = null,
    val isModelLoading: Boolean = false,
    val modelStatusMessage: String = "شغال بالمحرك المحلي المدمج بدون نت",
    val ttsInfo: TtsStatusInfo = TtsStatusInfo(),
    val sttInfo: SttStatusInfo = SttStatusInfo(),
    val errorBanner: String? = null,
    val history: List<CallHistoryRecord> = emptyList()
)
