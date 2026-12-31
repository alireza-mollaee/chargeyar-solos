package ir.solosmarket.chargeyar.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object Fmt {

    private val fmt = DecimalFormat("#,###", DecimalFormatSymbols(Locale.US))

    /** Convert latin digits to Persian digits */
    fun toFa(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            if (ch in '0'..'9') sb.append(('۰' + (ch - '0')))
            else sb.append(ch)
        }
        return sb.toString()
    }

    /** Convert Persian/Arabic digits to Latin so parsing works with any keyboard */
    fun toEn(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
                in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun num(v: Long): String = fmt.format(v)

    fun money(v: Long, rial: Boolean): String =
        toFa(fmt.format(v)) + if (rial) " ریال" else " تومان"

    /** Keep digits only (any script) and parse */
    fun parse(s: String): Long {
        val d = toEn(s).filter { it in '0'..'9' }
        return if (d.isEmpty()) 0L else d.toLong()
    }

    /**
     * ورودی مبلغ را تمیز و سه‌رقمی سه‌رقمی جدا می‌کند:
     * حذف هر کاراکتر غیر عددی، حذف صفرهای ابتدایی و درج جداکننده «,».
     * خواسته ۱.۵: «در حین تایپ سه رقم سه رقم جدا کنه»
     */
    fun group(input: String): String {
        val d = toEn(input).filter { it in '0'..'9' }
        if (d.isEmpty()) return ""
        val stripped = d.dropWhile { it == '0' }
        if (stripped.isEmpty()) return "0"
        val n = stripped.length
        val sb = StringBuilder(n + n / 3)
        for (i in stripped.indices) {
            sb.append(stripped[i])
            val rest = n - 1 - i
            if (rest > 0 && rest % 3 == 0) sb.append(',')
        }
        return sb.toString()
    }

    /** فقط ارقام را نگه می‌دارد (برای فیلدهای شمارشی مثل تعداد اقساط) */
    fun digits(input: String): String {
        val d = toEn(input).filter { it in '0'..'9' }
        return d.dropWhile { it == '0' }
    }
}
