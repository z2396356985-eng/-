package com.lingren.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.lingren.app.engine.LingRenEngine
import com.lingren.app.data.ActionEventType

/**
 * 第一版录制页：保存基础动作草稿和本地脚本。
 * 真实触摸监听、悬浮窗拾取、自动轨迹采样尚未接入；当前允许手动补点击/等待动作并保存。
 */
@Composable
fun RecordingScreen(navController: NavHostController) {
    val store = remember { LingRenEngine.localStore }
    var draft by remember { mutableStateOf(RecordDraft()) }
    var xText by remember { mutableStateOf("540") }
    var yText by remember { mutableStateOf("1200") }
    var durationText by remember { mutableStateOf("120") }
    var waitText by remember { mutableStateOf("300") }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("‹", color = Color.White, modifier = Modifier.padding(end = 12.dp), style = MaterialTheme.typography.headlineSmall)
                Text("新建录制", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF242E3F))) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = draft.name,
                        onValueChange = { draft = draft.copy(name = it) },
                        label = { Text("脚本名称", color = Color(0xFFB8C2D6)) },
                        singleLine = true,
                    )
                    Text("动作数量：${draft.events.size}，录制时长：${draft.events.lastOrNull()?.duration ?: 0} ms", color = Color(0xFFB8C2D6))
                    Text("当前为离线本地草稿；AI 不参与保存和改写原始脚本。", color = Color(0xFFB8C2D6), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF242E3F))) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("手动补一条点击", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextField(xText, { xText = it }, label = { Text("X") }, singleLine = true)
                        TextField(yText, { yText = it }, label = { Text("Y") }, singleLine = true)
                        TextField(durationText, { durationText = it }, label = { Text("时长 ms") }, singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionButton("添加点击", primary = true) {
                            val x = xText.toIntOrNull() ?: return@ActionButton
                            val y = yText.toIntOrNull() ?: return@ActionButton
                            val duration = durationText.toLongOrNull() ?: 120L
                            draft = draft.addTap(x, y, duration, System.currentTimeMillis())
                        }
                        ActionButton("添加等待") {
                            val duration = waitText.toLongOrNull() ?: 300L
                            draft = draft.addWait(duration, System.currentTimeMillis())
                        }
                    }
                }
            }
        }

        items(draft.events) { event ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2432))) {
                Column(Modifier.padding(14.dp)) {
                    Text(describeEvent(event.type, event.x, event.y, event.startX, event.startY, event.endX, event.endY), color = Color.White)
                    Text("时长 ${event.durationMs} ms，间隔 ${event.delayBeforeMs} ms", color = Color(0xFFB8C2D6), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            ActionButton("保存脚本", primary = true, modifier = Modifier.fillMaxWidth()) {
                val saved = store.save(draft.toRecordedScript(System.currentTimeMillis()))
                (LingRenEngine.scripts as? com.lingren.app.engine.InMemoryScriptRepository)
                    ?.putRecordedScript(saved)
                savedMessage = "已保存：${saved.name}"
            }
            savedMessage?.let { Text(it, color = Color(0xFF7BE0A8)) }
        }

        item {
            Text(
                "未完成：系统触摸轨迹监听、悬浮窗十字线、自动滑动轨迹采样、截图取点。",
                color = Color(0xFFF0C08A),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun describeEvent(
    type: ActionEventType,
    x: Int?,
    y: Int?,
    sx: Int?,
    sy: Int?,
    ex: Int?,
    ey: Int?,
): String = when (type) {
    ActionEventType.TAP -> "点击 ($x, $y)"
    ActionEventType.LONG_PRESS -> "长按 ($x, $y)"
    ActionEventType.SWIPE -> "滑动 ($sx, $sy) → ($ex, $ey)"
    ActionEventType.WAIT -> "等待"
    ActionEventType.FIND_IMAGE -> "找图"
    ActionEventType.FIND_TEXT -> "找字"
}

@Composable
private fun ActionButton(
    text: String,
    primary: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    androidx.compose.material3.Button(
        onClick = onClick,
        modifier = modifier,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = if (primary) Color(0xFF3B82F6) else Color(0xFF34425A),
        ),
    ) {
        Text(text, color = Color.White)
    }
}
