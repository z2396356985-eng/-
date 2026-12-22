package com.lingren.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.lingren.app.engine.EngineStatus
import com.lingren.app.engine.LingRenEngine

@Composable
fun RunCenterScreen(navController: NavHostController) {
    val controller = LingRenEngine.controller
    val state by controller.state.collectAsState()
    val stats by controller.stats.collectAsState()

    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("运行中心", color = Color.White, style = MaterialTheme.typography.headlineSmall) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF242E3F))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("状态：${statusLabel(state.status)}", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text("任务：${state.scriptId ?: "未选择"}", color = Color(0xFFB8C2D6))
                    Text("当前动作：${state.actionName ?: "—"}", color = Color(0xFFB8C2D6))
                    Text("循环 ${stats.loopCount} · 动作 ${stats.actionCount} · 失败 ${stats.failedCount} · 时长 ${stats.elapsedMs} ms", color = Color(0xFFB8C2D6))
                    state.message?.let { Text(it, color = Color(0xFFF28B82)) }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2432))) {
                Column(Modifier.padding(16.dp)) {
                    Text("录制 / OCR / AI 状态", color = Color.White)
                    Text("录制中、OCR 识别、AI 连接和最近运行记录仍需接入真实状态流。", color = Color(0xFFB8C2D6), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun statusLabel(status: EngineStatus): String = when (status) {
    EngineStatus.IDLE -> "空闲"
    EngineStatus.RUNNING -> "运行中"
    EngineStatus.PAUSED -> "暂停"
    EngineStatus.STOPPED -> "完成/停止"
    EngineStatus.ERROR -> "失败"
}
