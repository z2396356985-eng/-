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
import com.lingren.app.data.EventActionMapper
import androidx.compose.foundation.clickable
import com.lingren.app.data.RecordedScript
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScriptsScreen(navController: NavHostController) {
    val store = remember { LingRenEngine.localStore }
    var scripts by remember { mutableStateOf(store.list()) }
    var selected by remember { mutableStateOf<RecordedScript?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("‹", color = Color.White, modifier = Modifier.padding(end = 12.dp), style = MaterialTheme.typography.headlineSmall)
                Text("脚本管理", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            }
        }

        message?.let { item { Text(it, color = Color(0xFFF0C08A)) } }

        items(scripts) { script ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF242E3F)),
                onClick = { selected = script },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(script.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text("创建 ${formatTime(script.createdAtMs)} · 最近运行 ${script.lastRunAtMs?.let { formatTime(it) } ?: "未运行"}", color = Color(0xFFB8C2D6), style = MaterialTheme.typography.bodySmall)
                    Text("动作 ${script.events.size} · 点击 ${script.events.count { it.type == com.lingren.app.data.ActionEventType.TAP }} · 滑动 ${script.events.count { it.type == com.lingren.app.data.ActionEventType.SWIPE }}", color = Color(0xFFB8C2D6), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("运行", color = Color(0xFF6EA8FE), modifier = Modifier.clickable {
                            val engineScript = EventActionMapper.toEngineScript(script)
                            LingRenEngine.scripts.save(engineScript)
                            LingRenEngine.controller.start(engineScript)
                            store.markRun(script.id)
                            scripts = store.list()
                            message = LingRenEngine.controller.state.value.message
                        }.padding(4.dp))
                        Text("编辑", color = Color(0xFF6EA8FE), modifier = Modifier.padding(4.dp))
                        Text("删除", color = Color(0xFFF28B82), modifier = Modifier.clickable {
                            store.delete(script.id)
                            LingRenEngine.scripts.delete(script.id)
                            scripts = store.list()
                            if (selected?.id == script.id) selected = null
                        }.padding(4.dp))
                    }
                }
            }
        }

        selected?.let { detail ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2432))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("脚本详情", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text("回放模式：${detail.playbackMode}", color = Color(0xFFB8C2D6))
                        Text("循环：${if (detail.infiniteLoop) "无限" else "${detail.loopCount} 次"}，间隔 ${detail.intervalMs} ms", color = Color(0xFFB8C2D6))
                        detail.events.forEachIndexed { index, event ->
                            Text("${index + 1}. ${event.type.name} · ${event.durationMs} ms", color = Color(0xFFD6DEEC), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
