package com.lingren.app.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * 第一版本地脚本仓库。使用 JSON 文件保存，避免引入 Room。
 * 数据与 UI 状态分离：Compose 只观察仓库快照。
 */
class JsonScriptStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val scriptsDir: File by lazy {
        File(context.filesDir, "scripts").apply { mkdirs() }
    }

    fun list(): List<RecordedScript> = scriptsDir.listFiles()
        ?.filter { it.extension == "json" }
        ?.mapNotNull { read(it) }
        ?.sortedByDescending { it.updatedAtMs }
        .orEmpty()

    fun get(id: String): RecordedScript? = list().firstOrNull { it.id == id }

    fun save(script: RecordedScript): RecordedScript {
        val saved = script.copy(
            updatedAtMs = System.currentTimeMillis(),
            id = script.id.ifBlank { UUID.randomUUID().toString() },
        )
        val file = File(scriptsDir, "${saved.id}.json")
        file.writeText(json.encodeToString(saved), Charsets.UTF_8)
        return saved
    }

    fun delete(id: String) {
        File(scriptsDir, "$id.json").delete()
    }

    fun markRun(id: String) {
        val current = get(id) ?: return
        save(current.copy(lastRunAtMs = System.currentTimeMillis()))
    }

    private fun read(file: File): RecordedScript? = try {
        json.decodeFromString<RecordedScript>(file.readText(Charsets.UTF_8))
    } catch (_: Throwable) {
        null
    }
}
