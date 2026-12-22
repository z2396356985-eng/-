package com.lingren.app.engine

import android.content.Context
import com.lingren.app.engine.gesture.AccessibilityGestureExecutor
import com.lingren.app.engine.model.LingRenTextLanguage
import com.lingren.app.engine.vision.LingRenVisionExecutor
import com.lingren.app.engine.vision.VisionResult

/** 脚本出错时让模型判断：关广告 / 重试 / 停止。只允许点白名单里的关闭类按钮。 */
object Rescue {
    private val SAFE = setOf("关闭", "跳过", "取消", "我知道了", "以后再说", "暂不", "×", "X")

    /** 返回 true 表示可以从出错那一步继续。 */
    suspend fun handle(context: Context, key: String, model: String, error: String): Boolean {
        val result = LingRenVisionExecutor(context).recognizeText(null, LingRenTextLanguage.CHINESE)
        if (result !is VisionResult.Found) return false
        val lines = result.value
        val screen = lines.mapIndexed { i, b -> "$i:${b.text}" }.joinToString("\n")
        val answer = askModel(
            key, model,
            "自动点击任务出错了。根据屏幕文字判断，只回复一个词：" +
                "“点 序号”（关掉广告或弹窗）、“重试”（画面还在加载）、“停止”（其他情况，拿不准也停止）。",
            "错误：$error\n屏幕文字：\n$screen",
        ).trim()
        if (answer.startsWith("重试")) return true
        if (!answer.startsWith("点")) return false
        val index = answer.filter { it.isDigit() }.toIntOrNull() ?: return false
        val target = lines.getOrNull(index) ?: return false
        if (target.text.trim() !in SAFE) return false
        return AccessibilityGestureExecutor().click(target.center) == GestureResult.Success
    }
}
