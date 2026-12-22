package com.lingren.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController

@Composable
fun OcrScreen(navController: NavHostController) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
        item {
            Text("OCR 图片识别", color = Color.White, style = MaterialTheme.typography.headlineSmall)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF242E3F))) {
                Column(Modifier.padding(16.dp)) {
                    Text("本地 OCR 第一版能力", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text("图片选择、区域设置、识别结果和历史记录页面框架已预留；截图必须经过用户授权，不能在未授权情况下读取其他应用画面。", color = Color(0xFFB8C2D6))
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2432))) {
                Column(Modifier.padding(16.dp)) {
                    Text("未完成项", color = Color(0xFFF0C08A))
                    Text("图片预览、ML Kit 结果回填、区域裁剪、识别历史持久化。", color = Color(0xFFB8C2D6), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
