package com.scaryghostcall.app.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.scaryghostcall.app.model.SttStatusInfo

/**
 * Main-thread-safe wrapper around Android's built-in SpeechRecognizer,
 * configured for Egyptian Arabic (ar-EG) with offline preference when supported.
 */
class EgyptianSpeechRecognizer(
    private val context: Context,
    private val onReady: () -> Unit,
    private val onRmsNormalized: (Float) -> Unit,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onErrorOccurred: (errorCode: Int, isSilenceTimeout: Boolean, message: String) -> Unit
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isListeningActive = false

    fun checkAvailability(): SttStatusInfo {
        val available = SpeechRecognizer.isRecognitionAvailable(context)
        val note = if (available) {
            "التعرف الصوتي متاح (مفضل العربية المصرية أوفلاين عند التوفر)"
        } else {
            "خدمة التعرف الصوتي غير متوفرة على هذا الجهاز — يمكنك استخدام الكتابة البديلة"
        }
        return SttStatusInfo(isRecognizerAvailable = available, note = note)
    }

    fun startListening(preferOffline: Boolean = true) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onErrorOccurred(
                    SpeechRecognizer.ERROR_CLIENT,
                    false,
                    "التعرف الصوتي غير مدعوم على الجهاز ده"
                )
                return@post
            }

            destroyInternal()

            val sr = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = sr
            sr.setRecognitionListener(createListener(preferOffline))

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-EG")
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            }

            isListeningActive = true
            runCatching {
                sr.startListening(intent)
            }.onFailure {
                isListeningActive = false
                onErrorOccurred(
                    SpeechRecognizer.ERROR_CLIENT,
                    false,
                    "تعذر تشغيل الميكروفون للتعرف الصوتي"
                )
            }
        }
    }

    fun stopAndRelease() {
        mainHandler.post {
            destroyInternal()
        }
    }

    private fun destroyInternal() {
        isListeningActive = false
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    private fun createListener(preferOffline: Boolean) = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            onReady()
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            // Normalize typical Android rmsdB (-2..10+) into 0f..1f
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            onRmsNormalized(normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            onRmsNormalized(0f)
        }

        override fun onError(error: Int) {
            if (!isListeningActive) return
            isListeningActive = false
            onRmsNormalized(0f)

            // If offline pack is missing on device, retry once without strict offline preference
            if (preferOffline && (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                        error == SpeechRecognizer.ERROR_NETWORK)
            ) {
                startListening(preferOffline = false)
                return
            }

            val isSilence = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

            val humanMsg = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH -> "ما سمعتش كلام واضح"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "انتهى وقت الاستماع"
                SpeechRecognizer.ERROR_AUDIO -> "مشكلة في التقاط الصوت من المايك"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "برجاء تفعيل إذن الميكروفون"
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    "حزمة اللغة العربية غير مثبتة أوفلاين على الجهاز"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "الميكروفون مشغول، حاول مجدداً"
                else -> "حصل خطأ في التعرف على الصوت"
            }
            onErrorOccurred(error, isSilence, humanMsg)
        }

        override fun onResults(results: Bundle?) {
            isListeningActive = false
            onRmsNormalized(0f)
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull { it.isNotBlank() }?.trim()
            if (best.isNullOrBlank()) {
                onErrorOccurred(SpeechRecognizer.ERROR_NO_MATCH, true, "ما سمعتش حاجة")
            } else {
                onFinalResult(best)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
            if (!partial.isNullOrBlank()) {
                onPartialResult(partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
