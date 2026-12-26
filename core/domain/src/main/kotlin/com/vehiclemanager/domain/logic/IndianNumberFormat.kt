package com.vehiclemanager.domain.logic

/** Indian digit grouping: 1,23,45,678 (last three digits, then pairs). */
object IndianNumberFormat {
    fun group(n: Long): String {
        if (n < 0) return "-" + group(-n)
        val s = n.toString()
        if (s.length <= 3) return s
        val parts = ArrayDeque<String>()
        var rest = s.dropLast(3)
        while (rest.length > 2) {
            parts.addFirst(rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) parts.addFirst(rest)
        return parts.joinToString(",") + "," + s.takeLast(3)
    }
}
