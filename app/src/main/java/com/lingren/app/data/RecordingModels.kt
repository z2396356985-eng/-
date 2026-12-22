package com.lingren.app.data

import kotlinx.serialization.Serializable
import com.lingren.app.engine.model.LingRenAction
import com.lingren.app.engine.model.LingRenLoopConfig
import com.lingren.app.engine.model.LingRenPoint
import java.util.UUID

/** 录制动作类型。 */
@Serializable
enum class ActionEventType { TAP, LONG_PRESS, SWIPE, WAIT, FIND_IMAGE, FIND_TEXT }

/** 滑动轨迹采样点。 */
@Serializable
data class TrajectoryPoint(
    val x: Int,
    val y: Int,
    val timestampMs: Long,
)

/**
 * 原始录制事件。第一版先保留基础坐标、时长、间隔和轨迹；
 * 真实触摸轨迹采集仍需在无障碍/悬浮窗层接入，当前结构为后续落地留接口。
 */
@Serializable
data class ActionEvent(
    val id: String = UUID.randomUUID().toString(),
    val type: ActionEventType,
    val x: Int? = null,
    val y: Int? = null,
    val startX: Int? = null,
    val startY: Int? = null,
    val endX: Int? = null,
    val endY: Int? = null,
    val trajectory: List<TrajectoryPoint> = emptyList(),
    val startTime: Long,
    val endTime: Long,
    val durationMs: Long,
    val delayBeforeMs: Long,
    val metadata: Map<String, String> = emptyMap(),
) {
    val duration: Long get() = (endTime - startTime).coerceAtLeast(durationMs)
}

/** 保存到本地的录制脚本元信息。 */
@Serializable
data class RecordedScript(
    val id: String,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val lastRunAtMs: Long? = null,
    val playbackMode: PlaybackMode = PlaybackMode.EXACT_PLAYBACK,
    val loopCount: Int = 1,
    val infiniteLoop: Boolean = false,
    val intervalMs: Long = 0L,
    val events: List<ActionEvent> = emptyList(),
)

/** 原样回放模式。AI 不能改写原始录制脚本。 */
@Serializable
enum class PlaybackMode { EXACT_PLAYBACK }

/** 事件与现有引擎动作的转换。 */
object EventActionMapper {

    fun toActions(events: List<ActionEvent>): List<LingRenAction> = events.mapIndexed<ActionEvent, LingRenAction> { index, event ->
        val label = "${index + 1}. ${event.type.label()}"
        val point = event.x?.let { x -> event.y?.let { y -> LingRenPoint(x, y) } }
        when (event.type) {
            ActionEventType.TAP -> LingRenAction.Click(
                id = event.id,
                name = label,
                point = point ?: LingRenPoint(0, 0),
                pressDurationMs = event.durationMs.coerceAtLeast(60L),
            )
            ActionEventType.LONG_PRESS -> LingRenAction.LongPress(
                id = event.id,
                name = label,
                point = point ?: LingRenPoint(0, 0),
                pressDurationMs = event.durationMs.coerceAtLeast(300L),
            )
            ActionEventType.SWIPE -> LingRenAction.Swipe(
                id = event.id,
                name = label,
                from = LingRenPoint(event.startX ?: 0, event.startY ?: 0),
                to = LingRenPoint(event.endX ?: 0, event.endY ?: 0),
                durationMs = event.durationMs.coerceAtLeast(100L),
            )
            ActionEventType.WAIT -> LingRenAction.Wait(
                id = event.id,
                name = label,
                durationMs = event.durationMs.coerceAtLeast(100L),
            )
            ActionEventType.FIND_IMAGE -> LingRenAction.FindImage(
                id = event.id,
                name = label,
                templatePath = event.metadata["template"].orEmpty(),
                region = event.metadata["region"]?.split(",")?.map { it.toInt() }
                    ?.let { com.lingren.app.engine.model.LingRenRect(it[0], it[1], it[2], it[3]) },
            )
            ActionEventType.FIND_TEXT -> LingRenAction.FindText(
                id = event.id,
                name = label,
                text = event.metadata["text"].orEmpty(),
                fuzzy = true,
            )
        }
    }.zip(events).flatMap { (action, event) ->
        // 录制的动作间隔：在动作前插入等待
        if (event.delayBeforeMs <= 0) listOf(action) else listOf(
            LingRenAction.Wait("${event.id}_d", event.delayBeforeMs.coerceAtMost(3_600_000L), "间隔"),
            action,
        )
    }

    fun toEngineScript(script: RecordedScript): com.lingren.app.engine.model.LingRenScript =
        com.lingren.app.engine.model.LingRenScript(
            id = script.id,
            name = script.name,
            actions = toActions(script.events),
            loop = LingRenLoopConfig(
                count = if (script.infiniteLoop) 1 else script.loopCount.coerceAtLeast(1),
                infinite = script.infiniteLoop,
                intervalMs = script.intervalMs,
            ),
        )
}

private fun ActionEventType.label(): String = when (this) {
    ActionEventType.TAP -> "点击"
    ActionEventType.LONG_PRESS -> "长按"
    ActionEventType.SWIPE -> "滑动"
    ActionEventType.WAIT -> "等待"
    ActionEventType.FIND_IMAGE -> "找图"
    ActionEventType.FIND_TEXT -> "找字"
}
