package com.scaryghostcall.app.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.scaryghostcall.app.model.GhostAnimationState
import com.scaryghostcall.app.model.TtsStatusInfo
import java.util.Locale
import java.util.UUID

/**
 * Egyptian Arabic TextToSpeech wrapper with automatic ar-EG -> ar fallback,
 * offline voice preference, emoji stripping, and real-time speech cadence callback
 * for Ghost lip-sync animation.
 */
class EgyptianGhostTts(
    context: Context,
    private val onStatusUpdated: (TtsStatusInfo) -> Unit,
    private val onSpeechStart: () -> Unit,
    private val onSpeechCadencePulse: (Float) -> Unit,
    private val onSpeechDone: () -> Unit
) : TextToSpeech.OnInitListener {

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext, this)
    private var isInitialized = false
    private var activeUtteranceId: String? = null

    private val emojiRegex = Regex("[\\p{So}\\p{Cn}]")

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            isInitialized = false
            onStatusUpdated(
                TtsStatusInfo(
                    isReady = false,
                    note = "محرك النطق غير متاح على هذا الجهاز"
                )
            )
            return
        }

        val egyptLocale = Locale("ar", "EG")
        val arabicLocale = Locale("ar")

        val egSupport = tts.setLanguage(egyptLocale)
        val selectedLocale = if (egSupport >= TextToSpeech.LANG_AVAILABLE) {
            egyptLocale
        } else {
            val arSupport = tts.setLanguage(arabicLocale)
            if (arSupport >= TextToSpeech.LANG_AVAILABLE) arabicLocale else null
        }

        var offlineAvailable = false
        if (selectedLocale != null) {
            val voices = runCatching { tts.voices }.getOrNull().orEmpty()
            val bestOfflineVoice: Voice? = voices
                .filter { v ->
                    v.locale.language == "ar" && !v.isNetworkConnectionRequired
                }
                .sortedByDescending { v ->
                    when {
                        v.locale.country.equals("EG", ignoreCase = true) -> 2
                        else -> 1
                    }
                }
                .firstOrNull()

            if (bestOfflineVoice != null) {
                tts.voice = bestOfflineVoice
                offlineAvailable = true
            }
        }

        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId == activeUtteranceId) {
                    onSpeechStart()
                    onSpeechCadencePulse(0.75f)
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                if (utteranceId == activeUtteranceId) {
                    val pulse = 0.55f + ((start + end) % 5) * 0.1f
                    onSpeechCadencePulse(pulse.coerceIn(0.4f, 1f))
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == activeUtteranceId) {
                    onSpeechCadencePulse(0f)
                    onSpeechDone()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == activeUtteranceId) {
                    onSpeechCadencePulse(0f)
                    onSpeechDone()
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == activeUtteranceId) {
                    onSpeechCadencePulse(0f)
                    onSpeechDone()
                }
            }
        })

        isInitialized = selectedLocale != null
        val note = when {
            selectedLocale == null ->
                "لم يتم العثور على صوت عربي في إعدادات Text-to-Speech"
            offlineAvailable ->
                "صوت عربي أوفلاين جاهز (${selectedLocale.toLanguageTag()})"
            else ->
                "صوت عربي متاح (${selectedLocale.toLanguageTag()}) — يفضل تحميل حزمة الأوفلاين من إعدادات الجهاز"
        }

        onStatusUpdated(
            TtsStatusInfo(
                isReady = isInitialized,
                isOfflineVoiceAvailable = offlineAvailable,
                localeTag = selectedLocale?.toLanguageTag() ?: "none",
                note = note
            )
        )
    }

    fun speak(text: String, mood: GhostAnimationState): Boolean {
        val speakable = text.replace(emojiRegex, "").trim()
        if (!isInitialized || speakable.isEmpty()) {
            return false
        }

        // Slightly deeper, playful-spooky ghost pitch depending on mood
        val pitch = when (mood) {
            GhostAnimationState.ANGRY -> 0.78f
            GhostAnimationState.LAUGHING -> 0.96f
            GhostAnimationState.SURPRISED -> 1.04f
            else -> 0.87f
        }
        val rate = when (mood) {
            GhostAnimationState.LAUGHING -> 1.08f
            GhostAnimationState.ANGRY -> 1.04f
            else -> 1.0f
        }

        tts.setPitch(pitch)
        tts.setSpeechRate(rate)

        val utteranceId = UUID.randomUUID().toString()
        activeUtteranceId = utteranceId
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }
        val result = tts.speak(speakable, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        return result == TextToSpeech.SUCCESS
    }

    fun stop() {
        activeUtteranceId = null
        runCatching { tts.stop() }
        onSpeechCadencePulse(0f)
    }

    fun release() {
        stop()
        runCatching { tts.shutdown() }
    }
}
