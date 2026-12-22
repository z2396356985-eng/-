package com.lingren.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController

enum class DrawerRoute(
    val label: String,
    val route: String,
) {
    Workbench("工作台", "home"),
    Scripts("脚本管理", "scripts"),
    Ocr("OCR 图片识别", "ocr"),
    Ai("AI 助手", "ai-chat"),
    RunCenter("运行中心", "run-center"),
    GlobalSettings("全局设置", "global-settings"),
    AntiDetection("防检测设置", "anti-detection"),
    Appearance("外观设置", "appearance"),
    Language("语言设置", "language"),
    About("关于开源", "about");

}

@Composable
fun LingRenDrawerSheet(
    navController: NavHostController,
    currentRoute: String?,
    statusLabel: String,
    version: String,
) {
    ModalDrawerSheet(drawerContainerColor = Color(0xFF151D29)) {
        Text(
            text = "LingRen",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(20.dp, 20.dp, 20.dp, 8.dp),
        )
        Text(
            text = "当前版本：$version",
            color = Color(0xFFB8C2D6),
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            text = "运行状态：$statusLabel",
            color = Color(0xFFB8C2D6),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )
        Divider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFF2E3A4F))
        DrawerRoute.entries.forEach { item ->
            NavigationDrawerItem(
                label = { Text(item.label, color = Color.White) },
                selected = currentRoute == item.route,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo("home")
                        launchSingleTop = true
                    }
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = Color(0xFF243348),
                    unselectedContainerColor = Color.Transparent,
                ),
            )
        }
    }
}
