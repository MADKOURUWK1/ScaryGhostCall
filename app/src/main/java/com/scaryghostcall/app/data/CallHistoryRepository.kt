package com.scaryghostcall.app.data

import android.content.Context
import com.scaryghostcall.app.model.CallHistoryRecord
import com.scaryghostcall.app.model.CallMessage
import com.scaryghostcall.app.model.GhostAnimationState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class CallHistoryRepository(context: Context) {

    private val historyFile = File(context.filesDir, "ghost_call_history.json")

    suspend fun loadHistory(): List<CallHistoryRecord> = withContext(Dispatchers.IO) {
        if (!historyFile.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(historyFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val msgsJson = obj.optJSONArray("messages") ?: JSONArray()
                    val messages = buildList {
                        for (m in 0 until msgsJson.length()) {
                            val mo = msgsJson.getJSONObject(m)
                            add(
                                CallMessage(
                                    id = mo.optString("id"),
                                    isGhost = mo.optBoolean("isGhost"),
                                    text = mo.optString("text"),
                                    timestampMs = mo.optLong("timestampMs"),
                                    mood = runCatching {
                                        GhostAnimationState.valueOf(mo.optString("mood", "SPEAKING"))
                                    }.getOrDefault(GhostAnimationState.SPEAKING)
                                )
                            )
                        }
                    }
                    add(
                        CallHistoryRecord(
                            id = obj.optString("id"),
                            startedAtMs = obj.optLong("startedAtMs"),
                            durationSeconds = obj.optInt("durationSeconds"),
                            engineUsed = obj.optString("engineUsed"),
                            messages = messages
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveRecord(record: CallHistoryRecord): List<CallHistoryRecord> =
        withContext(Dispatchers.IO) {
            val updated = (listOf(record) + loadHistory()).take(25)
            persist(updated)
            updated
        }

    suspend fun clearHistory(): List<CallHistoryRecord> = withContext(Dispatchers.IO) {
        runCatching { historyFile.delete() }
        emptyList()
    }

    private fun persist(records: List<CallHistoryRecord>) {
        val arr = JSONArray()
        records.forEach { rec ->
            val msgsArr = JSONArray()
            rec.messages.forEach { msg ->
                msgsArr.put(
                    JSONObject().apply {
                        put("id", msg.id)
                        put("isGhost", msg.isGhost)
                        put("text", msg.text)
                        put("timestampMs", msg.timestampMs)
                        put("mood", msg.mood.name)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("startedAtMs", rec.startedAtMs)
                    put("durationSeconds", rec.durationSeconds)
                    put("engineUsed", rec.engineUsed)
                    put("messages", msgsArr)
                }
            )
        }
        historyFile.writeText(arr.toString())
    }
}
