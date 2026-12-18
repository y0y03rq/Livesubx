package com.livetranslate.app.data

data class PromptProfile(
    val id: String,
    val name: String,
    val systemPrompt: String,
    val systemMemory: String,
)

object BuiltInPromptProfiles {
    val presets: List<PromptProfile> = listOf(
        PromptProfile(
            id = "default",
            name = "ทั่วไป (มาตรฐาน)",
            systemPrompt = "แปลเป็นภาษาไทยที่เป็นธรรมชาติ กระชับ อ่านง่ายแบบซับไตเติล ตอบเฉพาะคำแปลเท่านั้น ห้ามอธิบายเพิ่ม",
            systemMemory = "",
        ),
        PromptProfile(
            id = "anime",
            name = "อนิเมะ / ญี่ปุ่น",
            systemPrompt = "แปลบทสนทนาอนิเมะเป็นภาษาไทยให้ได้อารมณ์ตัวละคร ใช้สรรพนามเหมาะสม (เช่น นาย/ฉัน/ข้า/เจ้า ตามบริบท) กระชับอ่านทัน ตอบเฉพาะคำแปล",
            systemMemory = "- คำลงท้าย -san/-kun/-chan แปลตามความสนิท\n- ท่าไม้ตายหรือชื่อเฉพาะทับศัพท์ให้คงเดิม",
        ),
        PromptProfile(
            id = "series",
            name = "ซีรีส์ / ภาพยนตร์",
            systemPrompt = "แปลซับภาพยนตร์เป็นภาษาไทยแบบภาษาพูดธรรมชาติ ลื่นไหลเหมือนซับสตรีมมิ่ง ไม่แปลตรงตัวเกินไป ตอบเฉพาะคำแปล",
            systemMemory = "- รักษาโทนอารมณ์และมุกตลกให้เข้ากับภาษาไทย\n- ชื่อคนและสถานที่ทับศัพท์ตามมาตรฐาน",
        ),
        PromptProfile(
            id = "tech",
            name = "ข่าว / เทค / ประชุม",
            systemPrompt = "แปลเป็นภาษาไทยเชิงวิชาการและธุรกิจที่ชัดเจน แม่นยำ ทับศัพท์คำเทคนิคภาษาอังกฤษที่นิยมใช้ (เช่น API, AI, Cloud, Server) ตอบเฉพาะคำแปล",
            systemMemory = "- คงคำศัพท์เทคนิคภาษาอังกฤษไว้เพื่อความแม่นยำ\n- สรุปประโยคยาวให้กระชับอ่านง่าย",
        ),
    )
}
