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

    fun num(v: Long): String = fmt.format(v)

    fun money(v: Long, rial: Boolean): String =
        toFa(fmt.format(v)) + if (rial) " ریال" else " تومان"

    /** Keep digits only and parse */
    fun parse(s: String): Long {
        val d = s.filter { it in '0'..'9' }
        return if (d.isEmpty()) 0L else d.toLong()
    }
}
