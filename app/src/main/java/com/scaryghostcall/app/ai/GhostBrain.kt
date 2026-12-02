package com.scaryghostcall.app.ai

import com.scaryghostcall.app.model.BrainMode
import com.scaryghostcall.app.model.CallMessage
import com.scaryghostcall.app.model.GhostReply

interface GhostBrain {
    val mode: BrainMode
    val modelDisplayName: String?

    fun generateCallGreeting(): GhostReply
    fun generateSilenceCheckIn(attempt: Int): GhostReply
    suspend fun generateReply(userText: String, history: List<CallMessage>): GhostReply
    fun resetSession()
    fun close() {}
}
