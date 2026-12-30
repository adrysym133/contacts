package phone.alidrisi.core

/**
 * Arabic text normalization, Eastern Arabic numeral formatting,
 * phone number normalization, and smart T9 search utilities.
 */
object ArabicTextUtils {
    private val arabicDiacritics = Regex("[\u064B-\u065F\u0670\u0640]")

    private val easternDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    fun normalizeForSearch(input: String): String {
        return input
            .lowercase()
            .replace(arabicDiacritics, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .trim()
    }

    fun normalizePhoneNumber(phone: String): String {
        val latinized = toWesternDigits(phone)
        val hasPlus = latinized.trimStart().startsWith("+")
        val digitsOnly = latinized.filter { it.isDigit() }
        return if (hasPlus) "+$digitsOnly" else digitsOnly
    }

    /**
     * Last 9 digits comparison key for matching local vs international phone formats
     * (e.g. 0501234567 == +966501234567).
     */
    fun phoneMatchKey(phone: String): String {
        val digits = toWesternDigits(phone).filter { it.isDigit() }
        return if (digits.length > 9) digits.takeLast(9) else digits
    }

    fun toWesternDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                in '٠'..'٩' -> ('0' + (ch - '٠'))
                in '۰'..'۹' -> ('0' + (ch - '۰'))
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    fun formatDigits(input: String, useArabicNumerals: Boolean): String {
        if (!useArabicNumerals) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(easternDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatDuration(seconds: Long, useArabicNumerals: Boolean): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        val raw = if (h > 0) {
            String.format("%d:%02d:%02d", h, m, s)
        } else {
            String.format("%02d:%02d", m, s)
        }
        return formatDigits(raw, useArabicNumerals)
    }

    /**
     * Maps both Latin and Arabic letters to standard dialpad T9 digits (2..9).
     */
    fun toT9Digits(text: String): String {
        val normalized = normalizeForSearch(text)
        val sb = StringBuilder(normalized.length)
        for (ch in normalized) {
            val d = when (ch) {
                'a', 'b', 'c', 'ب', 'ت', 'ث' -> '2'
                'd', 'e', 'f', 'ا' -> '3'
                'g', 'h', 'i', 'س', 'ش', 'ص', 'ض' -> '4'
                'j', 'k', 'l', 'د', 'ذ', 'ر', 'ز' -> '5'
                'm', 'n', 'o', 'ج', 'ح', 'خ' -> '6'
                'p', 'q', 'r', 's', 'ن', 'ه', 'و', 'ي' -> '7'
                't', 'u', 'v', 'ف', 'ق', 'ك', 'ل', 'م' -> '8'
                'w', 'x', 'y', 'z', 'ط', 'ظ', 'ع', 'غ' -> '9'
                in '0'..'9' -> ch
                else -> continue
            }
            sb.append(d)
        }
        return sb.toString()
    }

    fun firstLetterSection(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "#"
        val first = normalizeForSearch(trimmed.take(1)).firstOrNull() ?: return "#"
        return when {
            first in '\u0621'..'\u064A' -> trimmed.take(1)
            first in 'a'..'z' -> first.uppercase()
            first.isDigit() -> "#"
            else -> "#"
        }
    }
}
