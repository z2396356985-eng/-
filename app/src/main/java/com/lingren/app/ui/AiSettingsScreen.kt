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
import androidx.compose.material3.TextField
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.compose.ui.platform.LocalContext
import com.lingren.app.data.SettingsStore

@Composable
fun AiSettingsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    var address by remember { mutableStateOf(store.aiModelAddress) }
    var model by remember { mutableStateOf(store.aiModelName) }

    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("AI 助手", color = Color.White, style = MaterialTheme.typography.headlineSmall) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF242E3F))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(address, { address = it }, label = { Text("模型地址", color = Color(0xFFB8C2D6)) }, singleLine = true)
                    TextField(model, { model = it }, label = { Text("模型名称", color = Color(0xFFB8C2D6)) }, singleLine = true)
                    Button(onClick = {
                        store.aiModelAddress = address
                        store.aiModelName = model
                    }) { Text("保存配置", color = Color.White) }
                    Text("连接测试、聊天消息列表、图片输入和超时错误提示尚未接入；当前只保存模型配置。", color = Color(0xFFB8C2D6), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
