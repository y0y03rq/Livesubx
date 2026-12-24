package com.livetranslate.app.data

object SubtitleSanitizer {
    const val STRICT_RULE =
        "\nSTRICT RULE: Output ONLY the Thai subtitle translation. NEVER reply as a chatbot, NEVER ask for input, NEVER apologize or explain. If the input is empty, silence, or non-speech noise, output an empty string. Do not use CJK punctuation (。、)."

    private val thinkRegex = Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE)
    private val cjkPunctRegex = Regex("""[。、，．｡､]+""")
    private val multiSpaceRegex = Regex("""\s+""")
    private val repeatWordRegex = Regex("""(\S+)(?:\s+\1){2,}""")
    private val repeatPairRegex = Regex("""(\S+\s+\S+)(?:\s+\1){1,}""")

    private val chatJunkPhrases = listOf(
        "กรุณาส่งข้อความ",
        "โปรดส่งข้อความ",
        "บทสนทนาที่ต้องการให้แปล",
        "ข้อความที่ต้องการแปล",
        "ข้อความที่ต้องการให้แปล",
        "ส่งข้อความมาได้เลย",
        "ไม่มีข้อความให้แปล",
        "ไม่สามารถแปลได้",
        "ขออภัย ฉันไม่",
        "please provide the text",
        "please send the text",
        "no text to translate",
        "i cannot translate",
        "i'm sorry"
    )

    private val pureFillerWords = setOf(
        "อืม", "อือ", "อ่า", "อา", "เอ่อ", "อ๋อ", "โอ้", "ใช่", "ครับ", "ค่ะ",
        "ฮะ", "หืม", "อื้อ", "อ๊ะ", "อ๊า", "อ๊าง", "อืมม", "嗯", "啊", "うん", "はい"
    )

    fun cleanTranslation(raw: String): String {
        if (raw.isBlank()) return ""
        var text = thinkRegex.replace(raw, "")
        text = cjkPunctRegex.replace(text, " ")
        text = text.replace("\n", " ").trim()
        text = multiSpaceRegex.replace(text, " ")
        if (text.isBlank()) return ""

        val lower = text.lowercase()
        if (chatJunkPhrases.any { lower.contains(it) }) return ""

        // ยุบคำหรือคู่คำที่ AI วนซ้ำหลอน
        text = repeatWordRegex.replace(text, "$1")
        text = repeatPairRegex.replace(text, "$1")
        text = multiSpaceRegex.replace(text, " ").trim()

        // ถ้าทั้งประโยคมีแต่คำอุทานสั้นๆ ซ้ำกันเกิน 2 คำ ให้ข้ามไป
        val tokens = text.split(" ").filter { it.isNotBlank() }
        if (tokens.size >= 3 && tokens.all { it.trim('.', ',', '!', '?', '~', '…') in pureFillerWords }) {
            return ""
        }
        return text
    }
}
