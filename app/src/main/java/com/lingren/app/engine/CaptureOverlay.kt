package com.lingren.app.engine

import android.accessibilityservice.AccessibilityService
import android.graphics.*
import android.os.Build
import android.view.*
import android.widget.*
import com.lingren.app.data.*
import com.lingren.app.engine.gesture.AccessibilityGestureExecutor
import com.lingren.app.engine.model.LingRenPoint
import com.lingren.app.engine.vision.AccessibilityScreenCaptureSource
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

/** 悬浮条：框图 → 框检测区域 → 保存；运行/停止最近一个找图脚本。 */
class CaptureOverlay(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var bar: View? = null
    private var picker: View? = null

    fun show() {
        val row = LinearLayout(service)
        row.orientation = LinearLayout.VERTICAL
        row.addView(button("连点录制/结束") { record(false) })
        row.addView(button("图像录制/结束") { record(true) })
        row.addView(button("框图") { capture(null) })
        row.addView(button("找字") { askText() })
        row.addView(button("撤销一步") { undo() })
        val saveView = button("保存(0)") { saveFlow() }
        saveButton = saveView
        row.addView(saveView)
        row.addView(button("运行/停止") { toggle() })
        row.addView(button("AI回复") { ai() })
        val lp = params(WindowManager.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        wm.addView(row, lp)
        bar = row
    }

    fun hide() {
        scope.cancel()
        clearMarks()
        listOfNotNull(recorder, bar, picker).forEach { runCatching { wm.removeView(it) } }
        bar = null
        picker = null
    }

    private fun button(label: String, onClick: () -> Unit) = Button(service).apply {
        text = label
        setOnClickListener { onClick() }
    }

    private fun toast(msg: String) = Toast.makeText(service, msg, Toast.LENGTH_LONG).show()

    private fun params(size: Int) = WindowManager.LayoutParams(
        size, size,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    private var runJob: Job? = null

    private suspend fun runWithRescue(first: com.lingren.app.engine.model.LingRenScript) {
        val controller = LingRenEngine.controller
        var script = first
        var tries = 0
        while (true) {
            controller.start(script)
            val end = controller.state.first {
                it.status != EngineStatus.RUNNING && it.status != EngineStatus.PAUSED
            }
            if (end.status != EngineStatus.ERROR) return
            val error = end.message ?: "运行失败"
            val prefs = service.getSharedPreferences("ai", 0)
            val key = prefs.getString("key", "").orEmpty()
            if (key.isEmpty() || tries++ >= 2) return toast(error)
            toast("出错，AI 判断中：$error")
            val goOn = try {
                Rescue.handle(service, key, prefs.getString("model", "").orEmpty(), error)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            if (!goOn) return toast("任务已停止：$error")
            delay(1500)
            // 从出错那一步继续，前面的不重复
            script = script.copy(actions = script.actions.drop(end.actionIndex))
        }
    }

    private fun toggle() {
        val controller = LingRenEngine.controller
        val status = controller.state.value.status
        if (runJob?.isActive == true || status == EngineStatus.RUNNING || status == EngineStatus.PAUSED) {
            runJob?.cancel()
            controller.stop()
            toast("已停止")
            return
        }
        if (recorder != null) return toast("请先结束录制")
        if (pending.isNotEmpty()) saveFlow()
        val latest = LingRenEngine.localStore.list().firstOrNull()
            ?: return toast("还没有脚本，请先录制或框图")
        val script = EventActionMapper.toEngineScript(latest)
        runJob = scope.launch { runWithRescue(script) }
    }

    private var recorder: View? = null
    private val events = mutableListOf<ActionEvent>()

    private val marks = mutableListOf<View>()

    private fun mark(number: Int, x: Int, y: Int) {
        val size = (28 * service.resources.displayMetrics.density).toInt()
        val dot = TextView(service).apply {
            text = "$number"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(0xCC3B82F6.toInt())
        }
        val lp = params(size).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x - size / 2
            this.y = y - size / 2
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        wm.addView(dot, lp)
        marks.add(dot)
    }

    private fun clearMarks() {
        marks.forEach { runCatching { wm.removeView(it) } }
        marks.clear()
    }

    private fun record(imageMode: Boolean) {
        recorder?.let {
            runCatching { wm.removeView(it) }
            recorder = null
            clearMarks()
            if (events.isEmpty()) return toast("没有录到动作")
            add(events.toList())
            return
        }
        if (picker != null) return
        LingRenEngine.controller.stop()
        events.clear()
        val view = View(service)
        view.setBackgroundColor(0x18FF0000)
        val lp = params(WindowManager.LayoutParams.MATCH_PARENT)
        val passFlag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        var x = 0f
        var y = 0f
        var down = 0L
        var lastEnd = 0L
        view.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                x = e.rawX; y = e.rawY; down = System.currentTimeMillis()
            } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                val ms = (System.currentTimeMillis() - down).coerceIn(50L, 10_000L)
                val moved = kotlin.math.hypot(e.rawX - x, e.rawY - y) > 30f
                val type = when {
                    moved -> ActionEventType.SWIPE
                    ms >= 500 -> ActionEventType.LONG_PRESS
                    else -> ActionEventType.TAP
                }
                val from = LingRenPoint(x.toInt().coerceAtLeast(0), y.toInt().coerceAtLeast(0))
                val to = LingRenPoint(e.rawX.toInt().coerceAtLeast(0), e.rawY.toInt().coerceAtLeast(0))
                events.add(
                    ActionEvent(
                        type = type, x = from.x, y = from.y,
                        startX = from.x, startY = from.y, endX = to.x, endY = to.y,
                        startTime = down, endTime = down + ms, durationMs = ms,
                        delayBeforeMs = if (lastEnd == 0L) 0L else (down - lastEnd).coerceAtLeast(0L),
                    ),
                )
                // 先让触摸穿透，把这一下补发给底下的应用，再继续录
                scope.launch {
                    lp.flags = lp.flags or passFlag
                    wm.updateViewLayout(view, lp)
                    if (imageMode && type == ActionEventType.TAP) view.setBackgroundColor(Color.TRANSPARENT)
                    marks.forEach { it.visibility = View.INVISIBLE }
                    delay(150)
                    // 图像录制：点击前先截下手指位置的图标，用图片代替点位
                    if (imageMode && type == ActionEventType.TAP) {
                        val index = events.lastIndex
                        val template = cropAt(from.x, from.y)
                        if (template == null) toast("这一步没截到图，保留为点位")
                        else if (index >= 0) events[index] = events[index].copy(
                            type = ActionEventType.FIND_IMAGE,
                            metadata = mapOf("template" to template),
                        )
                        view.setBackgroundColor(0x18FF0000)
                    }
                    val gesture = AccessibilityGestureExecutor()
                    when (type) {
                        ActionEventType.SWIPE -> gesture.swipe(from, to, ms)
                        ActionEventType.LONG_PRESS -> gesture.longPress(from, ms)
                        else -> gesture.click(from)
                    }
                    lastEnd = System.currentTimeMillis()
                    marks.forEach { it.visibility = View.VISIBLE }
                    if (recorder === view) mark(events.size, from.x, from.y)
                    lp.flags = lp.flags and passFlag.inv()
                    if (recorder === view) wm.updateViewLayout(view, lp)
                }
            }
            true
        }
        wm.addView(view, lp)
        recorder = view
        // 悬浮条要盖在录制层上面
        bar?.let { wm.removeView(it); wm.addView(it, it.layoutParams) }
    }

    /** 以点击点为中心裁一块，保证匹配后的中心就是原点位。返回文件路径。 */
    private suspend fun cropAt(x: Int, y: Int): String? {
        val shot = AccessibilityScreenCaptureSource().capture()?.bitmap ?: return null
        val base = (28 * service.resources.displayMetrics.density).toInt()
        val half = minOf(base, x, y, minOf(shot.width - x, shot.height - y))
        if (half < 16) return null
        val crop = Bitmap.createBitmap(shot, x - half, y - half, half * 2, half * 2)
        val file = File(service.filesDir, "template_${UUID.randomUUID()}.png")
        file.outputStream().use { crop.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }

    private fun askText() {
        if (picker != null || recorder != null) return
        val input = EditText(service).apply { hint = "要点击的文字" }
        val box = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            addView(input)
            addView(button("保存") {
                val word = input.text.toString().trim()
                if (word.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    add(listOf(ActionEvent(
                        type = ActionEventType.FIND_TEXT, startTime = now, endTime = now,
                        durationMs = 0, delayBeforeMs = 0, metadata = mapOf("text" to word),
                    )))
                }
                closePicker()
            })
            addView(button("取消") { closePicker() })
        }
        val lp = params(WindowManager.LayoutParams.WRAP_CONTENT)
        lp.width = 700
        lp.flags = 0
        wm.addView(box, lp)
        picker = box
    }

    private val pending = mutableListOf<ActionEvent>()
    private var saveButton: Button? = null

    private fun add(list: List<ActionEvent>) {
        pending.addAll(list)
        refresh()
        toast("已加入流程，共 ${pending.size} 步")
    }

    private fun refresh() {
        saveButton?.text = "保存(${pending.size})"
    }

    private fun undo() {
        if (recorder != null || pending.isEmpty()) return
        pending.removeAt(pending.lastIndex)
        refresh()
    }

    private fun saveFlow() {
        if (recorder != null) return toast("请先结束录制")
        if (pending.isEmpty()) return toast("流程是空的")
        val now = System.currentTimeMillis()
        val saved = LingRenEngine.localStore.save(
            RecordedScript(
                id = UUID.randomUUID().toString(), name = (if (pending.any { it.type == ActionEventType.FIND_IMAGE || it.type == ActionEventType.FIND_TEXT }) "图像 " else "连点 ") +
                    "${now % 100000}",
                createdAtMs = now, updatedAtMs = now, events = pending.toList(),
            ),
        )
        LingRenEngine.scripts.save(EventActionMapper.toEngineScript(saved))
        pending.clear()
        refresh()
        toast("已保存：${saved.name}")
    }

    private var aiJob: Job? = null

    private fun ai() {
        aiJob?.takeIf { it.isActive }?.let {
            it.cancel()
            return toast("AI 回复已停止")
        }
        if (picker != null || recorder != null) return
        val prefs = service.getSharedPreferences("ai", 0)
        val key = EditText(service).apply {
            hint = "硅基流动 API Key"
            setText(prefs.getString("key", ""))
        }
        val model = EditText(service).apply {
            setText(prefs.getString("model", "deepseek-ai/DeepSeek-V3"))
        }
        val prompt = EditText(service).apply {
            hint = "提示词（怎么说话，最多 2000 字）"
            filters = arrayOf(android.text.InputFilter.LengthFilter(2000))
            maxLines = 4
            setText(prefs.getString("prompt", ""))
        }
        val declare = CheckBox(service).apply {
            text = "回复时声明是 AI"
            isChecked = prefs.getBoolean("declare", true)
        }
        val box = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            addView(prompt)
            addView(declare)
            addView(key)
            addView(model)
            addView(button("下一步：框聊天区域") {
                val k = key.text.toString().trim()
                val m = model.text.toString().trim()
                if (k.isNotEmpty() && m.isNotEmpty()) {
                    val p = prompt.text.toString().trim()
                    val d = declare.isChecked
                    prefs.edit().putString("key", k).putString("model", m)
                        .putString("prompt", p).putBoolean("declare", d).apply()
                    closePicker()
                    capture { region ->
                        aiJob = scope.launch { AutoReply(service, region, k, m, p, d, ::toast).run() }
                    }
                }
            })
            addView(button("取消") { closePicker() })
        }
        val lp = params(WindowManager.LayoutParams.WRAP_CONTENT)
        lp.width = 700
        lp.flags = 0
        wm.addView(box, lp)
        picker = box
    }

    private fun capture(onRegion: ((Rect) -> Unit)? = null) {
        if (picker != null || recorder != null) return
        LingRenEngine.controller.stop()
        bar?.visibility = View.GONE
        scope.launch {
            delay(500)
            val shot = AccessibilityScreenCaptureSource().capture()
            if (shot == null) {
                bar?.visibility = View.VISIBLE
                toast("截屏失败（需要 Android 11 及以上）")
            } else {
                showPicker(shot.bitmap, onRegion)
            }
        }
    }

    private fun closePicker() {
        picker?.let { runCatching { wm.removeView(it) } }
        picker = null
        bar?.visibility = View.VISIBLE
    }

    private fun showPicker(shot: Bitmap, onRegion: ((Rect) -> Unit)?) {
        var template: Rect? = null
        val view = object : View(service) {
            val paint = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 4f }
            val text = Paint().apply {
                color = Color.WHITE; textSize = 44f; setShadowLayer(6f, 0f, 0f, Color.BLACK)
            }
            val drag = RectF()

            override fun onDraw(c: Canvas) {
                c.drawBitmap(shot, null, Rect(0, 0, width, height), null)
                val hint = if (onRegion != null) "框出聊天消息区域" else if (template == null) "第1步：拖框选出要找的图标"
                else "第2步：框出检测区域（点一下 = 全屏）"
                c.drawText(hint, 40f, height * 0.1f, text)
                paint.color = Color.GREEN
                c.drawRect(drag, paint)
            }

            override fun onTouchEvent(e: MotionEvent): Boolean {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> drag.set(e.x, e.y, e.x, e.y)
                    MotionEvent.ACTION_MOVE -> { drag.right = e.x; drag.bottom = e.y }
                    MotionEvent.ACTION_UP -> finishDrag()
                }
                invalidate()
                return true
            }

            fun finishDrag() {
                val sx = shot.width.toFloat() / width
                val sy = shot.height.toFloat() / height
                val r = RectF(drag).apply { sort() }
                val box = Rect(
                    (r.left * sx).toInt(), (r.top * sy).toInt(),
                    (r.right * sx).toInt(), (r.bottom * sy).toInt(),
                )
                val valid = box.intersect(0, 0, shot.width, shot.height)
                drag.setEmpty()
                if (onRegion != null) {
                    if (valid && box.height() > 100) { closePicker(); onRegion(box) }
                    return
                }
                val first = template
                if (first == null) {
                    if (valid && box.width() >= 16 && box.height() >= 16) template = box
                    return
                }
                val big = valid && box.width() >= first.width() && box.height() >= first.height()
                val tap = r.width() < 20 && r.height() < 20
                if (!big && !tap) return toast("区域要比图标大，请重画")
                save(shot, first, if (big) box else null)
                closePicker()
            }
        }
        val root = FrameLayout(service)
        root.addView(view)
        root.addView(
            button("取消") { closePicker() },
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                .apply { bottomMargin = 160 },
        )
        wm.addView(root, params(WindowManager.LayoutParams.MATCH_PARENT))
        picker = root
    }

    private fun save(shot: Bitmap, box: Rect, region: Rect?) {
        val id = UUID.randomUUID().toString()
        val file = File(service.filesDir, "template_$id.png")
        val crop = Bitmap.createBitmap(shot, box.left, box.top, box.width(), box.height())
        file.outputStream().use { crop.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val meta = mutableMapOf("template" to file.absolutePath)
        if (region != null) {
            meta["region"] = "${region.left},${region.top},${region.right},${region.bottom}"
        }
        val now = System.currentTimeMillis()
        add(listOf(ActionEvent(
            type = ActionEventType.FIND_IMAGE,
            startTime = now, endTime = now, durationMs = 0, delayBeforeMs = 0,
            metadata = meta,
        )))
    }
}
