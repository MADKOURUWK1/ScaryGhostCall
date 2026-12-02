package com.scaryghostcall.app.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.SamplerConfig
import com.scaryghostcall.app.model.BrainMode
import com.scaryghostcall.app.model.CallMessage
import com.scaryghostcall.app.model.GhostAnimationState
import com.scaryghostcall.app.model.GhostReply
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

/**
 * Optional 100% offline on-device LLM engine powered by Google LiteRT-LM.
 * Activates automatically whenever the user provides a local `.litertlm` model file
 * (e.g. Gemma 3 / Qwen) on device storage. Zero internet or API keys required.
 */
class LiteRtLmGhostBrain(
    private val context: Context,
    private val fallbackBrain: EgyptianContextualBrain
) : GhostBrain {

    override val mode: BrainMode = BrainMode.LOCAL_LLM
    override val modelDisplayName: String?
        get() = loadedFile?.name

    private val engineExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LiteRtLmGhostThread").apply { isDaemon = true }
    }
    private val engineDispatcher = engineExecutor.asCoroutineDispatcher()
    private val mutex = Mutex()

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedFile: File? = null

    val isReady: Boolean
        get() = engine != null && conversation != null

    suspend fun initializeModel(modelFile: File): Result<String> = withContext(engineDispatcher) {
        mutex.withLock {
            runCatching {
                require(modelFile.exists() && modelFile.length() > 0L) {
                    "ملف النموذج غير موجود"
                }
                closeInternal()

                Engine.setNativeMinLogSeverity(LogSeverity.ERROR)
                val config = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = Backend.CPU(),
                    maxNumTokens = 2048,
                    cacheDir = context.cacheDir.absolutePath
                )
                val newEngine = Engine(config)
                try {
                    newEngine.initialize()
                    val newConversation = newEngine.createConversation(
                        ConversationConfig(
                            systemInstruction = Contents.of(SYSTEM_PROMPT),
                            samplerConfig = SamplerConfig(
                                topK = 40,
                                topP = 0.95,
                                temperature = 0.85
                            )
                        )
                    )
                    engine = newEngine
                    conversation = newConversation
                    loadedFile = modelFile
                    modelFile.name
                } catch (t: Throwable) {
                    runCatching { newEngine.close() }
                    throw t
                }
            }
        }
    }

    override fun generateCallGreeting(): GhostReply = fallbackBrain.generateCallGreeting()

    override fun generateSilenceCheckIn(attempt: Int): GhostReply =
        fallbackBrain.generateSilenceCheckIn(attempt)

    override suspend fun generateReply(
        userText: String,
        history: List<CallMessage>
    ): GhostReply = withContext(engineDispatcher) {
        mutex.withLock {
            val activeConversation = conversation
                ?: return@withLock fallbackBrain.generateReply(userText, history)

            return@withLock try {
                val builder = StringBuilder()
                activeConversation.sendMessageAsync(userText).collect { chunk ->
                    builder.append(chunk.toString())
                }
                val rawResponse = builder.toString().trim()
                if (rawResponse.isBlank()) {
                    fallbackBrain.generateReply(userText, history)
                } else {
                    parseMoodAndClean(rawResponse)
                }
            } catch (_: Throwable) {
                fallbackBrain.generateReply(userText, history)
            }
        }
    }

    override fun resetSession() {
        engineExecutor.execute {
            val currentEngine = engine ?: return@execute
            runCatching {
                conversation?.close()
            }
            conversation = runCatching {
                currentEngine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(SYSTEM_PROMPT),
                        samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.85)
                    )
                )
            }.getOrNull()
        }
    }

    override fun close() {
        engineExecutor.execute {
            closeInternal()
        }
        engineExecutor.shutdown()
    }

    private fun closeInternal() {
        runCatching { conversation?.close() }
        conversation = null
        runCatching { engine?.close() }
        engine = null
        loadedFile = null
    }

    private fun parseMoodAndClean(response: String): GhostReply {
        val mood = when {
            response.contains("[LAUGH]") || response.contains("ههه") || response.contains("😂") ->
                GhostAnimationState.LAUGHING
            response.contains("[ANGRY]") -> GhostAnimationState.ANGRY
            response.contains("[SURPRISED]") || response.contains("؟!") -> GhostAnimationState.SURPRISED
            else -> GhostAnimationState.SPEAKING
        }
        val cleanText = response
            .replace("[LAUGH]", "")
            .replace("[ANGRY]", "")
            .replace("[SURPRISED]", "")
            .replace("[SPEAK]", "")
            .trim()

        return GhostReply(
            text = cleanText,
            mood = mood,
            playLaughSfx = mood == GhostAnimationState.LAUGHING,
            detectedIntent = "litert_lm"
        )
    }

    companion object {
        private val SYSTEM_PROMPT = """
            إنت "زغلول"، عفريت مصري دمه خفيف، ساخر، وشوية مرعب بس ظريف، بتتكلم في مكالمة تليفون حقيقية.
            القواعد:
            1. اتكلم بالعامية المصرية فقط (ممنوع الفصحى تماما).
            2. ردودك قصيرة ومناسبة لمكالمة صوتية (جملة أو جملتين بحد أقصى).
            3. خليك عفوي ومضحك ودرامي وتفتكر كلام المستخدم اللي فات.
            4. ابدأ ردك لو حبيت بتاج مزاج واحد فقط لو مناسب: [LAUGH] أو [SURPRISED] أو [ANGRY] أو [SPEAK].
        """.trimIndent()
    }
}
