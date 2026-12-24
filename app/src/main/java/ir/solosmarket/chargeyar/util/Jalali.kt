package ir.solosmarket.chargeyar.util

import java.util.Calendar
import java.util.Locale

object Jalali {

    val monthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    /** Gregorian -> Jalali */
    fun toJalali(gy: Int, gm: Int, gd: Int): IntArray {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
                ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + days / 31
            jd = 1 + days % 31
        } else {
            jm = 7 + (days - 186) / 30
            jd = 1 + (days - 186) % 30
        }
        return intArrayOf(jy, jm, jd)
    }

    /** Jalali -> Gregorian */
    fun toGregorian(jy0: Int, jm: Int, jd: Int): IntArray {
        val jy = jy0 + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + jd
        days += if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days -= 1
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days += 1
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val leap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val ml = intArrayOf(31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 1
        for (m in ml) {
            if (gd <= m) break
            gd -= m
            gm += 1
        }
        return intArrayOf(gy, gm, gd)
    }

    private fun noonEpoch(gy: Int, gm: Int, gd: Int): Long {
        val c = Calendar.getInstance()
        c.clear()
        c.set(gy, gm - 1, gd, 12, 0, 0)
        return c.timeInMillis
    }

    fun epochFromJalali(jy: Int, jm: Int, jd: Int): Long {
        val g = toGregorian(jy, jm, jd)
        return noonEpoch(g[0], g[1], g[2])
    }

    fun fromEpoch(epoch: Long): IntArray {
        val c = Calendar.getInstance()
        c.timeInMillis = epoch
        return toJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun todayEpoch(): Long {
        val c = Calendar.getInstance()
        return noonEpoch(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** "1404/10/03" (latin digits; convert with Fmt.toFa for display) */
    fun formatJ(epoch: Long): String {
        val j = fromEpoch(epoch)
        return String.format(Locale.US, "%04d/%02d/%02d", j[0], j[1], j[2])
    }

    /** "۳ دی ۱۴۰۴" */
    fun formatLong(epoch: Long): String {
        val j = fromEpoch(epoch)
        return Fmt.toFa("${j[2]} ${monthNames[j[1] - 1]} ${j[0]}")
    }

    fun monthLen(jy: Int, jm: Int): Int {
        val a = epochFromJalali(jy, jm, 1)
        val ny = if (jm == 12) jy + 1 else jy
        val nm = if (jm == 12) 1 else jm + 1
        val b = epochFromJalali(ny, nm, 1)
        return ((b - a) / 86400000L).toInt()
    }

    fun startOfMonthEpoch(jy: Int, jm: Int): Long = epochFromJalali(jy, jm, 1)

    /** [start, end) range of the jalali month containing the given epoch */
    fun monthRange(epoch: Long): Pair<Long, Long> {
        val j = fromEpoch(epoch)
        val start = startOfMonthEpoch(j[0], j[1])
        val ny = if (j[1] == 12) j[0] + 1 else j[0]
        val nm = if (j[1] == 12) 1 else j[1] + 1
        return start to startOfMonthEpoch(ny, nm)
    }

    /** end-of-month epoch (day stored at noon) */
    fun endOfMonthEpoch(jy: Int, jm: Int): Long {
        val ny = if (jm == 12) jy + 1 else jy
        val nm = if (jm == 12) 1 else jm + 1
        return startOfMonthEpoch(ny, nm) - 86400000L
    }
}
