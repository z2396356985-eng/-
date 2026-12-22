package com.lingren.app.data

import android.content.Context

/** 本地设置仓库。第一版只保存原始索引/字符串，不把复杂对象交给 rememberSaveable。 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("lingren_settings", Context.MODE_PRIVATE)

    var fontSize: Int
        get() = prefs.getInt(KEY_FONT_SIZE, 1)
        set(value) = prefs.edit().putInt(KEY_FONT_SIZE, value.coerceIn(0, 2)).apply()

    var buttonSize: Int
        get() = prefs.getInt(KEY_BUTTON_SIZE, 1)
        set(value) = prefs.edit().putInt(KEY_BUTTON_SIZE, value.coerceIn(0, 2)).apply()

    var spacing: Int
        get() = prefs.getInt(KEY_SPACING, 1)
        set(value) = prefs.edit().putInt(KEY_SPACING, value.coerceIn(0, 2)).apply()

    var aiModelAddress: String
        get() = prefs.getString(KEY_AI_ADDRESS, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_AI_ADDRESS, value).apply()

    var aiModelName: String
        get() = prefs.getString(KEY_AI_MODEL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_AI_MODEL, value).apply()

    var languageCode: String
        get() = prefs.getString(KEY_LANGUAGE, "system").orEmpty()
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    companion object {
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_BUTTON_SIZE = "button_size"
        private const val KEY_SPACING = "spacing"
        private const val KEY_AI_ADDRESS = "ai_address"
        private const val KEY_AI_MODEL = "ai_model"
        private const val KEY_LANGUAGE = "language"
    }
}
