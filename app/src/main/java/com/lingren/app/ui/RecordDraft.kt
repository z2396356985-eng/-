package com.lingren.app.ui

import com.lingren.app.data.ActionEvent
import com.lingren.app.data.ActionEventType
import com.lingren.app.data.RecordedScript
import java.util.UUID

/** 编辑器/录制页使用的草稿状态。 */
data class RecordDraft(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "未命名脚本",
    val loopCount: Int = 1,
    val infiniteLoop: Boolean = false,
    val intervalMs: Long = 0L,
    val events: List<ActionEvent> = emptyList(),
) {
    fun toRecordedScript(createdAtMs: Long, lastRunAtMs: Long? = null): RecordedScript =
        RecordedScript(
            id = id,
            name = name.ifBlank { "未命名脚本" },
            createdAtMs = createdAtMs,
            updatedAtMs = System.currentTimeMillis(),
            lastRunAtMs = lastRunAtMs,
            loopCount = loopCount.coerceAtLeast(1),
            infiniteLoop = infiniteLoop,
            intervalMs = intervalMs,
            events = events,
        )

    fun addTap(x: Int, y: Int, durationMs: Long, now: Long): RecordDraft {
        val delay = 0L
        val event = ActionEvent(
            type = ActionEventType.TAP,
            x = x,
            y = y,
            startTime = now,
            endTime = now + durationMs,
            durationMs = durationMs,
            delayBeforeMs = delay,
        )
        return copy(events = events + event)
    }

    fun addWait(durationMs: Long, now: Long): RecordDraft {
        val delay = 0L
        val event = ActionEvent(
            type = ActionEventType.WAIT,
            startTime = now,
            endTime = now + durationMs,
            durationMs = durationMs,
            delayBeforeMs = delay,
        )
        return copy(events = events + event)
    }
}
