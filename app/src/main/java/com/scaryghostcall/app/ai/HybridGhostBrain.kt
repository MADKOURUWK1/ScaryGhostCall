package com.scaryghostcall.app.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.scaryghostcall.app.model.BrainMode
import com.scaryghostcall.app.model.CallMessage
import com.scaryghostcall.app.model.GhostReply
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class HybridGhostBrain(private val context: Context) : GhostBrain {

    private val contextualBrain = EgyptianContextualBrain()
    private val liteRtLmBrain = LiteRtLmGhostBrain(context, contextualBrain)

    override val mode: BrainMode
        get() = if (liteRtLmBrain.isReady) BrainMode.LOCAL_LLM else BrainMode.CONTEXTUAL_ENGINE

    override val modelDisplayName: String?
        get() = liteRtLmBrain.modelDisplayName

    val modelsDirectory: File
        get() = File(context.filesDir, "models").apply { mkdirs() }

    suspend fun autoDetectLocalModel(): Result<String?> = withContext(Dispatchers.IO) {
        val candidate = modelsDirectory.listFiles()
            ?.firstOrNull { it.isFile && it.name.endsWith(".litertlm", ignoreCase = true) }
            ?: context.getExternalFilesDir("models")?.listFiles()
                ?.firstOrNull { it.isFile && it.name.endsWith(".litertlm", ignoreCase = true) }

        if (candidate == null) {
            return@withContext Result.success(null)
        }
        liteRtLmBrain.initializeModel(candidate).map { it }
    }

    suspend fun importAndLoadModel(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveFileName(uri) ?: "local_ghost_model.litertlm"
            require(fileName.endsWith(".litertlm", ignoreCase = true)) {
                "يرجى اختيار ملف بامتداد .litertlm"
            }
            val targetFile = File(modelsDirectory, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: error("تعذر قراءة الملف المختار")

            liteRtLmBrain.initializeModel(targetFile).getOrThrow()
        }
    }

    override fun generateCallGreeting(): GhostReply = contextualBrain.generateCallGreeting()

    override fun generateSilenceCheckIn(attempt: Int): GhostReply =
        contextualBrain.generateSilenceCheckIn(attempt)

    override suspend fun generateReply(userText: String, history: List<CallMessage>): GhostReply {
        return if (liteRtLmBrain.isReady) {
            liteRtLmBrain.generateReply(userText, history)
        } else {
            contextualBrain.generateReply(userText, history)
        }
    }

    override fun resetSession() {
        contextualBrain.resetSession()
        if (liteRtLmBrain.isReady) {
            liteRtLmBrain.resetSession()
        }
    }

    override fun close() {
        liteRtLmBrain.close()
    }

    private fun resolveFileName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }
}
