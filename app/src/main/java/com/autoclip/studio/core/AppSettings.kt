package com.autoclip.studio.core

import android.content.Context
import android.content.SharedPreferences

object AppSettings {
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences("autoclip_settings", Context.MODE_PRIVATE)
    }

    var defaultSegmentSeconds: Int
        get() = prefs.getInt("seg_sec", 60)
        set(v) = prefs.edit().putInt("seg_sec", v).apply()

    var quality: QualityMode
        get() = QualityMode.valueOf(prefs.getString("quality", QualityMode.PRECISE.name)!!)
        set(v) = prefs.edit().putString("quality", v.name).apply()

    var verticalByDefault: Boolean
        get() = prefs.getBoolean("vertical", true)
        set(v) = prefs.edit().putBoolean("vertical", v).apply()

    var burnSubtitles: Boolean
        get() = prefs.getBoolean("burn_subs", false)
        set(v) = prefs.edit().putBoolean("burn_subs", v).apply()

    var smartClipSeconds: Int
        get() = prefs.getInt("smart_sec", 30)
        set(v) = prefs.edit().putInt("smart_sec", v).apply()

    var smartClipCount: Int
        get() = prefs.getInt("smart_count", 8)
        set(v) = prefs.edit().putInt("smart_count", v).apply()

    // Optional cloud transcription (any OpenAI-compatible endpoint). Empty key = feature off.
    var transcribeBaseUrl: String
        get() = prefs.getString("tr_url", "https://api.openai.com/v1")!!
        set(v) = prefs.edit().putString("tr_url", v.trimEnd('/')).apply()

    var transcribeApiKey: String
        get() = prefs.getString("tr_key", "")!!
        set(v) = prefs.edit().putString("tr_key", v.trim()).apply()

    var transcribeModel: String
        get() = prefs.getString("tr_model", "whisper-1")!!
        set(v) = prefs.edit().putString("tr_model", v.trim()).apply()

    var subtitleLanguage: String
        get() = prefs.getString("sub_lang", "en")!!
        set(v) = prefs.edit().putString("sub_lang", v).apply()

    val transcriptionEnabled: Boolean get() = transcribeApiKey.isNotBlank()
}
