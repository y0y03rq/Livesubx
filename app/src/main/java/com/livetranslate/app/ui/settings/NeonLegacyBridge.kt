package com.livetranslate.app.ui.settings

import android.content.Context

object NeonLegacyBridge {
    /**
     * ซิงค์ค่าจาก NeonConfigState ไปเก็บใน SharedPreferences กลาง
     * เพื่อให้ Service หรือ Client เดิมที่ยังอ่านค่าแบบเก่าดึงคีย์และโมเดลใหม่ไปใช้ได้ทันที
     */
    fun sync(context: Context, state: NeonConfigState) {
        val groq = state.profiles.firstOrNull { it.type.equals("groq", ignoreCase = true) }
        val gemini = state.profiles.firstOrNull { it.type.equals("gemini", ignoreCase = true) }
        val sp = context.getSharedPreferences("livesub_neon_bridge", Context.MODE_PRIVATE)
        sp.edit()
            .putString("asr_mode", state.asrMode)
            .putString("sensevoice_url", state.senseVoiceUrl)
            .putString("sensevoice_key", state.senseVoiceKey)
            .putString("sensevoice_model", state.senseVoiceModel)
            .putString("primary_id", state.primaryProfileId)
            .putString("fallback_id", state.fallbackProfileId)
            .putString("groq_key", groq?.apiKey.orEmpty())
            .putString("groq_model", groq?.model.orEmpty().ifEmpty { "qwen/qwen3.8-27b" })
            .putString("gemini_key", gemini?.apiKey.orEmpty())
            .putString("gemini_model", gemini?.model.orEmpty().ifEmpty { "gemini-3.5-flash-lite" })
            .putString("custom_prompt", state.customPrompt)
            .putString("system_memory", state.systemMemory)
            .putFloat("overlay_font_sp", state.fontSizeSp)
            .putFloat("overlay_bg_opacity", state.bgOpacity)
            .apply()
    }
}
