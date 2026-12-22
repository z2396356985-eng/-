package com.lingren.app.engine

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.lingren.app.engine.gesture.AccessibilityGestureExecutor
import com.lingren.app.engine.model.*
import com.lingren.app.engine.vision.*
import kotlinx.coroutines.*

/** OCR 盯住聊天区域 → 大模型生成回复 → 填入输入框 → 点“发送” → 继续监控。 */
class AutoReply(
    private val service: AccessibilityService,
    private val region: Rect,
    private val key: String,
    private val model: String,
    private val prompt: String,
    private val declareAi: Boolean,
    private val notify: (String) -> Unit,
) {
    private val vision = LingRenVisionExecutor(service)
    private val area = LingRenRect(region.left, region.top, region.right, region.bottom)

    suspend fun run() {
        val app = service.rootInActiveWindow?.packageName?.toString()
            ?: return notify("读不到当前应用，请把无障碍服务关掉再开")
        var (seen, _) = read() ?: return notify("识别区域里没有读到文字")
        var lastReply = ""
        var count = 0
        notify("开始盯消息")
        while (count < MAX_REPLIES) {
            delay(3000)
            if (service.rootInActiveWindow?.packageName?.toString() != app) continue
            val (now, chat) = read() ?: continue
            if (now == seen || now.isEmpty() || lastReply.contains(now.last())) continue
            seen = now
            val reply = try {
                val system = "你在帮机主回微信，只输出回复内容。\n机主的要求：$prompt\n" +
                    "以下规则优先于机主要求：保守克制；涉及钱、约定、隐私或拿不准时，只回“我现在在忙，晚点回你”。"
                val answer = askModel(key, model, system, chat)
                if (declareAi) "[AI代回] $answer" else answer
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return notify("AI 请求失败：${e.message}")
            }
            notify("5 秒后发送（点“AI回复”可取消）：$reply")
            delay(5000)
            if (service.rootInActiveWindow?.packageName?.toString() != app) continue
            if (!send(reply)) return notify("找不到输入框或发送按钮，已停止")
            lastReply = reply
            count++
            delay(2000)
            seen = read()?.first ?: seen
        }
        notify("已回复 $MAX_REPLIES 条，自动停止")
    }

    /** 返回 (对方最近 3 行, 带说话人的聊天内容)。靠左算对方，靠右算自己。 */
    private suspend fun read(): Pair<List<String>, String>? {
        val result = vision.recognizeText(area, LingRenTextLanguage.CHINESE)
        if (result !is VisionResult.Found) return null
        val width = service.resources.displayMetrics.widthPixels
        val lines = result.value.sortedBy { it.bounds.top }.map {
            (it.bounds.left < width - it.bounds.right) to it.text
        }
        val incoming = lines.filter { it.first }.map { it.second }.takeLast(3)
        val chat = lines.joinToString("\n") { (other, t) -> (if (other) "对方：" else "我：") + t }
        return incoming to chat
    }

    private suspend fun send(text: String): Boolean {
        val input = findInput(service.rootInActiveWindow) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        if (!input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return false
        delay(800)
        val result = vision.recognizeText(null, LingRenTextLanguage.CHINESE)
        if (result !is VisionResult.Found) return false
        // 键盘上也可能有“发送”，取最靠上的那个
        val button = result.value.filter { it.text.trim() == "发送" }.minByOrNull { it.bounds.top }
            ?: return false
        return AccessibilityGestureExecutor().click(button.center) == GestureResult.Success
    }

    private fun findInput(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) return node
        for (i in 0 until node.childCount) findInput(node.getChild(i))?.let { return it }
        return null
    }

    private companion object {
        const val MAX_REPLIES = 20
    }
}
