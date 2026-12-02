package com.scaryghostcall.app.viewmodel

import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scaryghostcall.app.ai.HybridGhostBrain
import com.scaryghostcall.app.audio.EgyptianGhostTts
import com.scaryghostcall.app.audio.EgyptianSpeechRecognizer
import com.scaryghostcall.app.audio.SpookySoundEngine
import com.scaryghostcall.app.data.CallHistoryRepository
import com.scaryghostcall.app.model.CallHistoryRecord
import com.scaryghostcall.app.model.CallMessage
import com.scaryghostcall.app.model.CallPhase
import com.scaryghostcall.app.model.GhostAnimationState
import com.scaryghostcall.app.model.GhostCallUiState
import com.scaryghostcall.app.model.GhostReply
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GhostCallViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null

    private val brain = HybridGhostBrain(appContext)
    private val historyRepo = CallHistoryRepository(appContext)
    private val soundEngine = SpookySoundEngine()

    private val _uiState = MutableStateFlow(GhostCallUiState())
    val uiState: StateFlow<GhostCallUiState> = _uiState.asStateFlow()

    private var callTimerJob: Job? = null
    private var callConnectJob: Job? = null
    private var postSpeechArmJob: Job? = null
    private var callStartEpochMs: Long = 0L
    private var consecutiveSilenceCount = 0

    private val speechRecognizer: EgyptianSpeechRecognizer = EgyptianSpeechRecognizer(
        context = appContext,
        onReady = {
            if (_uiState.value.callPhase == CallPhase.ACTIVE) {
                _uiState.update {
                    it.copy(
                        isListening = true,
                        ghostState = GhostAnimationState.LISTENING,
                        statusTextEn = "Ghost is listening...",
                        statusTextAr = "العفريت بيسمعك..."
                    )
                }
            }
        },
        onRmsNormalized = { level ->
            _uiState.update { it.copy(micLevel = level) }
        },
        onPartialResult = { partial ->
            _uiState.update { it.copy(partialTranscript = partial) }
        },
        onFinalResult = { spokenText ->
            consecutiveSilenceCount = 0
            _uiState.update {
                it.copy(
                    isListening = false,
                    micLevel = 0f,
                    partialTranscript = ""
                )
            }
            processUserInput(spokenText)
        },
        onErrorOccurred = { _, isSilenceTimeout, message ->
            _uiState.update {
                it.copy(
                    isListening = false,
                    micLevel = 0f,
                    partialTranscript = ""
                )
            }
            handleSpeechError(isSilenceTimeout, message)
        }
    )

    private val ghostTts: EgyptianGhostTts = EgyptianGhostTts(
        context = appContext,
        onStatusUpdated = { ttsInfo ->
            _uiState.update { it.copy(ttsInfo = ttsInfo) }
        },
        onSpeechStart = {
            if (_uiState.value.callPhase == CallPhase.ACTIVE) {
                _uiState.update {
                    it.copy(
                        statusTextEn = "Ghost is speaking...",
                        statusTextAr = "العفريت بيتكلم..."
                    )
                }
            }
        },
        onSpeechCadencePulse = { amp ->
            _uiState.update { it.copy(speechAmplitude = amp) }
        },
        onSpeechDone = {
            onGhostFinishedSpeaking()
        }
    )

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
            focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        ) {
            if (_uiState.value.callPhase == CallPhase.ACTIVE ||
                _uiState.value.callPhase == CallPhase.CONNECTING
            ) {
                endCall()
            }
        }
    }

    init {
        _uiState.update {
            it.copy(sttInfo = speechRecognizer.checkAvailability())
        }
        viewModelScope.launch {
            val savedHistory = historyRepo.loadHistory()
            _uiState.update { it.copy(history = savedHistory) }
        }
        viewModelScope.launch {
            brain.autoDetectLocalModel().onSuccess { modelName ->
                if (modelName != null) {
                    _uiState.update {
                        it.copy(
                            activeBrainMode = brain.mode,
                            loadedModelName = modelName,
                            modelStatusMessage = "تم تفعيل النموذج المحلي: $modelName"
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        modelStatusMessage = "تعذر تحميل ملف .litertlm (${err.message})، شغال بالمحرك المدمج"
                    )
                }
            }
        }
    }

    fun startGhostCall() {
        if (_uiState.value.callPhase == CallPhase.CONNECTING ||
            _uiState.value.callPhase == CallPhase.ACTIVE
        ) {
            return
        }

        requestAudioFocus()
        brain.resetSession()
        consecutiveSilenceCount = 0
        callStartEpochMs = System.currentTimeMillis()

        _uiState.update {
            it.copy(
                callPhase = CallPhase.CONNECTING,
                ghostState = GhostAnimationState.IDLE,
                statusTextEn = "Connecting...",
                statusTextAr = "جاري الاتصال بالعالم السفلي...",
                durationSeconds = 0,
                isMicMuted = false,
                isListening = false,
                micLevel = 0f,
                speechAmplitude = 0f,
                partialTranscript = "",
                messages = emptyList(),
                errorBanner = null
            )
        }

        soundEngine.playDialingTone()

        callConnectJob?.cancel()
        callConnectJob = viewModelScope.launch {
            delay(2350L)
            if (_uiState.value.callPhase != CallPhase.CONNECTING) return@launch

            soundEngine.playAnswerClick()
            soundEngine.startAmbience()

            _uiState.update {
                it.copy(
                    callPhase = CallPhase.ACTIVE,
                    statusTextEn = "Ghost is speaking...",
                    statusTextAr = "العفريت رد عليك!"
                )
            }

            startCallTimer()

            val greeting = brain.generateCallGreeting()
            deliverGhostReply(greeting)
        }
    }

    fun toggleMicrophone() {
        val state = _uiState.value
        if (state.callPhase != CallPhase.ACTIVE) return

        if (state.isListening) {
            speechRecognizer.stopAndRelease()
            _uiState.update {
                it.copy(
                    isListening = false,
                    isMicMuted = true,
                    micLevel = 0f,
                    ghostState = GhostAnimationState.IDLE,
                    statusTextEn = "Microphone paused",
                    statusTextAr = "المايك مكتوم — دوس عشان تتكلم"
                )
            }
        } else {
            // Stop ghost TTS if user interrupts to talk
            ghostTts.stop()
            postSpeechArmJob?.cancel()
            consecutiveSilenceCount = 0
            _uiState.update {
                it.copy(
                    isMicMuted = false,
                    errorBanner = null,
                    ghostState = GhostAnimationState.LISTENING,
                    statusTextEn = "Ghost is listening...",
                    statusTextAr = "العفريت بيسمعك..."
                )
            }
            speechRecognizer.startListening(preferOffline = true)
        }
    }

    fun sendTypedMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _uiState.value.callPhase != CallPhase.ACTIVE) return

        speechRecognizer.stopAndRelease()
        ghostTts.stop()
        postSpeechArmJob?.cancel()
        _uiState.update { it.copy(isListening = false, errorBanner = null) }
        processUserInput(clean)
    }

    fun endCall() {
        val currentPhase = _uiState.value.callPhase
        if (currentPhase == CallPhase.IDLE || currentPhase == CallPhase.ENDED) return

        callConnectJob?.cancel()
        callTimerJob?.cancel()
        postSpeechArmJob?.cancel()

        speechRecognizer.stopAndRelease()
        ghostTts.stop()
        soundEngine.stopAll()

        if (currentPhase == CallPhase.ACTIVE) {
            soundEngine.playHangupSound()
        }
        abandonAudioFocus()

        val snapshot = _uiState.value
        if (snapshot.messages.isNotEmpty()) {
            val record = CallHistoryRecord(
                startedAtMs = callStartEpochMs,
                durationSeconds = snapshot.durationSeconds,
                engineUsed = snapshot.activeBrainMode.displayLabel,
                messages = snapshot.messages
            )
            viewModelScope.launch {
                val updated = historyRepo.saveRecord(record)
                _uiState.update { it.copy(history = updated) }
            }
        }

        _uiState.update {
            it.copy(
                callPhase = CallPhase.ENDED,
                ghostState = GhostAnimationState.IDLE,
                isListening = false,
                micLevel = 0f,
                speechAmplitude = 0f,
                partialTranscript = "",
                statusTextEn = "Call ended",
                statusTextAr = "المكالمة خلصت.. بس العفريت لسه حواليك!"
            )
        }
    }

    fun resetToIdle() {
        _uiState.update {
            it.copy(
                callPhase = CallPhase.IDLE,
                ghostState = GhostAnimationState.IDLE,
                statusTextEn = "Ghost is lurking...",
                statusTextAr = "العفريت مستني مكالمتك...",
                errorBanner = null
            )
        }
    }

    fun importLocalModel(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isModelLoading = true, modelStatusMessage = "جاري تجهيز النموذج المحلي...") }
            brain.importAndLoadModel(uri)
                .onSuccess { modelName ->
                    _uiState.update {
                        it.copy(
                            isModelLoading = false,
                            activeBrainMode = brain.mode,
                            loadedModelName = modelName,
                            modelStatusMessage = "تم تفعيل النموذج المحلي: $modelName"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isModelLoading = false,
                            modelStatusMessage = "فشل تحميل النموذج (${err.message ?: "خطأ غير معروف"}) — شغال بالمحرك المدمج"
                        )
                    }
                }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            val cleared = historyRepo.clearHistory()
            _uiState.update { it.copy(history = cleared) }
        }
    }

    private fun startCallTimer() {
        callTimerJob?.cancel()
        callTimerJob = viewModelScope.launch {
            while (_uiState.value.callPhase == CallPhase.ACTIVE) {
                delay(1000L)
                if (_uiState.value.callPhase == CallPhase.ACTIVE) {
                    _uiState.update { it.copy(durationSeconds = it.durationSeconds + 1) }
                }
            }
        }
    }

    private fun processUserInput(userText: String) {
        if (_uiState.value.callPhase != CallPhase.ACTIVE) return

        val userMsg = CallMessage(isGhost = false, text = userText)
        val updatedHistory = _uiState.value.messages + userMsg

        _uiState.update {
            it.copy(
                messages = updatedHistory,
                ghostState = GhostAnimationState.THINKING,
                statusTextEn = "Ghost is thinking...",
                statusTextAr = "العفريت بيفكر...",
                errorBanner = null
            )
        }

        viewModelScope.launch {
            // Brief natural thinking pause for realism
            delay(320L)
            if (_uiState.value.callPhase != CallPhase.ACTIVE) return@launch

            val reply = brain.generateReply(userText, updatedHistory)
            deliverGhostReply(reply)
        }
    }

    private fun deliverGhostReply(reply: GhostReply) {
        if (_uiState.value.callPhase != CallPhase.ACTIVE) return

        if (reply.playLaughSfx) {
            soundEngine.playGhostLaugh()
        }

        val ghostMsg = CallMessage(
            isGhost = true,
            text = reply.text,
            mood = reply.mood
        )

        _uiState.update {
            it.copy(
                messages = it.messages + ghostMsg,
                ghostState = reply.mood,
                statusTextEn = "Ghost is speaking...",
                statusTextAr = "العفريت بيتكلم..."
            )
        }

        val spoken = ghostTts.speak(reply.text, reply.mood)
        if (!spoken) {
            // Fallback if device lacks Arabic TTS completely: animate mouth briefly then resume listening
            postSpeechArmJob?.cancel()
            postSpeechArmJob = viewModelScope.launch {
                val estimatedMs = (reply.text.length * 48L).coerceIn(1400L, 4200L)
                _uiState.update { it.copy(speechAmplitude = 0.7f) }
                delay(estimatedMs)
                _uiState.update { it.copy(speechAmplitude = 0f) }
                onGhostFinishedSpeaking()
            }
        }
    }

    private fun onGhostFinishedSpeaking() {
        if (_uiState.value.callPhase != CallPhase.ACTIVE) return

        postSpeechArmJob?.cancel()
        postSpeechArmJob = viewModelScope.launch {
            delay(280L)
            val state = _uiState.value
            if (state.callPhase != CallPhase.ACTIVE) return@launch

            if (!state.isMicMuted && state.sttInfo.isRecognizerAvailable) {
                speechRecognizer.startListening(preferOffline = true)
            } else {
                _uiState.update {
                    it.copy(
                        ghostState = GhostAnimationState.IDLE,
                        statusTextEn = if (state.isMicMuted) "Microphone muted" else "Tap mic or type",
                        statusTextAr = if (state.isMicMuted) "المايك مكتوم" else "دوس المايك أو اكتب للعفريت"
                    )
                }
            }
        }
    }

    private fun handleSpeechError(isSilenceTimeout: Boolean, message: String) {
        val state = _uiState.value
        if (state.callPhase != CallPhase.ACTIVE) return

        if (isSilenceTimeout && !state.isMicMuted) {
            consecutiveSilenceCount++
            if (consecutiveSilenceCount <= 1) {
                val checkIn = brain.generateSilenceCheckIn(consecutiveSilenceCount)
                deliverGhostReply(checkIn)
                return
            } else {
                _uiState.update {
                    it.copy(
                        ghostState = GhostAnimationState.IDLE,
                        statusTextEn = "Tap mic to speak",
                        statusTextAr = "دوس على زرار المايك واتكلم",
                        errorBanner = "العفريت مستنيك تضغط على المايك وتتكلم"
                    )
                }
                return
            }
        }

        _uiState.update {
            it.copy(
                ghostState = GhostAnimationState.IDLE,
                statusTextEn = "Tap mic or type",
                statusTextAr = "دوس المايك أو اكتب رسالة",
                errorBanner = message
            )
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
            audioFocusRequest = req
            audioManager.requestAudioFocus(req)
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        }
    }

    override fun onCleared() {
        super.onCleared()
        callConnectJob?.cancel()
        callTimerJob?.cancel()
        postSpeechArmJob?.cancel()
        speechRecognizer.stopAndRelease()
        ghostTts.release()
        soundEngine.release()
        abandonAudioFocus()
        brain.close()
    }
}
