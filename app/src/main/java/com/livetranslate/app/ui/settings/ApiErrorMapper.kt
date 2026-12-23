package com.livetranslate.app.ui.settings

object ApiErrorMapper {
    fun toThaiMessage(code: Int, rawBody: String = ""): String {
        val lower = rawBody.lowercase()
        return when {
            code == 401 || code == 403 ->
                "คีย์ไม่ถูกต้องหรือไม่มีสิทธิ์ใช้งาน (HTTP $code) — ตรวจสอบ API Key ว่าคัดลอกมาครบและยังไม่หมดอายุ"
            code == 404 ->
                "ไม่พบ Endpoint หรือชื่อโมเดล (HTTP 404) — ตรวจสอบ Base URL และ Model ID (เช่น qwen/qwen3.8-27b)"
            code == 429 ->
                "ใช้งานเกินโควตา / Rate Limit (HTTP 429) — รอสักครู่ เพิ่มคีย์สำรองคั่นด้วยเครื่องหมาย , หรือตั้ง Fallback"
            code in 500..599 ->
                "เซิร์ฟเวอร์ปลายทางขัดข้องชั่วคราว (HTTP $code) — ระบบจะสลับไปใช้ตัวสำรองให้อัตโนมัติ"
            code == 1008 || lower.contains("1008") ->
                "WebSocket ปิดการเชื่อมต่อ (1008) — มักเกิดจากชื่อโมเดลหรือสิทธิ์ API Key ไม่รองรับ Live API"
            lower.contains("timeout") || lower.contains("timed out") ->
                "หมดเวลาการเชื่อมต่อ (Timeout) — ตรวจสอบอินเทอร์เน็ตหรือลองกดทดสอบใหม่อีกครั้ง"
            lower.contains("unable to resolve host") || lower.contains("unknownhost") ->
                "ไม่พบเซิร์ฟเวอร์ปลายทาง — ตรวจสอบ URL หรือการเชื่อมต่ออินเทอร์เน็ต"
            else ->
                "เชื่อมต่อไม่สำเร็จ (HTTP $code) — ${rawBody.take(120).ifBlank { "โปรดตรวจสอบการตั้งค่าอีกครั้ง" }}"
        }
    }

    fun maskKey(key: String): String {
        val clean = key.trim()
        if (clean.isEmpty()) return "ยังไม่ใส่คีย์"
        if (clean.length <= 8) return "••••••••"
        return "${clean.take(4)}••••${clean.takeLast(4)}"
    }
}
