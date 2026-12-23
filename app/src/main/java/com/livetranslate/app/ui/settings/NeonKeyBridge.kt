package com.livetranslate.app.ui.settings

import android.content.Context

object NeonKeyBridge {
    fun getKey(context: Context, providerHint: String = ""): String {
        val cfg = NeonProfileStore.load(context.applicationContext)
        val q = providerHint.lowercase()

        for (p in cfg.profiles) {
            val k = p.apiKey.trim()
            if (k.isBlank()) continue
            val meta = (p.toString()).lowercase()
            if (q.isNotEmpty() && meta.contains(q)) return k
            if (q.contains("groq") && k.startsWith("gsk_")) return k
            if (q.contains("gemini") && k.startsWith("AIza")) return k
            if (q.contains("nvidia") && k.startsWith("nvapi-")) return k
        }
        // Fallback: ถ้าหาตามชื่อไม่เจอ ให้ลองคืนคีย์ที่ขึ้นต้นตรงค่าย หรือคีย์ที่ใช้งานอยู่

        return ""
    }
}
