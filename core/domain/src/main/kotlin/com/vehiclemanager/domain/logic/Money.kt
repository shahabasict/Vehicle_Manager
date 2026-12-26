package com.vehiclemanager.domain.logic

/** Money is stored as Long paise (₹1 = 100 paise). */
object Money {
    /** ₹10 crore. */
    const val MAX_PAISE = 10_000_000_000L
    private val pattern = Regex("""^\d{1,10}(\.\d{1,2})?$""")

    /** "1,250.5" → 125050. Returns null for empty, negative, malformed or too-large input. */
    fun parseToPaise(input: String): Long? {
        val s = input.trim().replace("₹", "").replace(",", "").trim()
        if (s.isEmpty() || !pattern.matches(s)) return null
        val parts = s.split('.')
        val rupees = parts[0].toLong()
        val paise = if (parts.size == 2) parts[1].padEnd(2, '0').toLong() else 0L
        val total = rupees * 100 + paise
        return if (total > MAX_PAISE) null else total
    }

    /** 12500000 → "₹1,25,000"; 125050 → "₹1,250.50". */
    fun format(paise: Long): String {
        val abs = kotlin.math.abs(paise)
        val rupees = abs / 100
        val rest = abs % 100
        val body = "₹" + IndianNumberFormat.group(rupees) + if (rest == 0L) "" else "." + rest.toString().padStart(2, '0')
        return if (paise < 0) "-$body" else body
    }

    /** Text for an editable field: 125000 → "1250", 125050 → "1250.50", 0 → "". */
    fun toInputText(paise: Long): String {
        if (paise == 0L) return ""
        val rest = paise % 100
        return if (rest == 0L) "${paise / 100}" else "${paise / 100}." + rest.toString().padStart(2, '0')
    }
}
