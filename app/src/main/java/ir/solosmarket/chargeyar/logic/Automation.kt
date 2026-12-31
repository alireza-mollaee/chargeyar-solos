package ir.solosmarket.chargeyar.logic

import ir.solosmarket.chargeyar.data.AppDatabase
import ir.solosmarket.chargeyar.data.BasicExpense
import ir.solosmarket.chargeyar.data.ChargePeriod
import ir.solosmarket.chargeyar.data.Expense
import ir.solosmarket.chargeyar.data.Recurrence
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

/**
 * موتور خودکارسازی ماهانه:
 * ۱) اگر دوره شارژ برای ماه جاری ثبت نشده باشد، از ابتدای ماه به‌صورت خودکار ساخته می‌شود
 *    (با الگوی آخرین دوره) و ماه‌های جاافتاده تا سقف ۲۴ ماه تکمیل می‌شوند.
 * ۲) رخداد ماه‌های جاریِ هزینه‌ها و هزینه‌های اساسی «دائمی» به‌صورت خودکار ساخته می‌شود.
 * این تابع در هر اجرای برنامه و روزانه توسط AutomationWorker فراخوانی می‌شود.
 */
object Automation {

    /** ym از روی epoch روز */
    private fun ymOf(epoch: Long): Int {
        val j = Jalali.fromEpoch(epoch)
        return j[0] * 100 + j[1]
    }

    private fun periodTitle(y: Int, m: Int): String = "شارژ " + Jalali.monthNames[m - 1] + " " + Fmt.toFa(y.toString())

    /** بازه دوره شارژ ماهانه برای ماه موردنظر (از ابتدا تا انتهای ماه) */
    private fun monthRange(ym: Int): Pair<Long, Long> {
        val y = ym / 100
        val m = ym % 100
        val start = Jalali.startOfMonthEpoch(y, m)
        val ny = if (m == 12) y + 1 else y
        val nm = if (m == 12) 1 else m + 1
        return start to (Jalali.startOfMonthEpoch(ny, nm) - 1)
    }

    /** ساخت دوره‌های شارژ جاافتاده تا ماه جاری */
    private suspend fun backfillPeriods(db: AppDatabase) {
        val units = db.unitDao().listOnce()
        if (units.isEmpty()) return
        val existing = db.periodDao().listOnce()
        val todayYm = Fixed.todayYm()
        val covered = HashSet<Int>()
        existing.forEach { p ->
            var m = ymOf(p.fromEpoch)
            val end = ymOf(p.toEpoch)
            // ماه پوشش‌داده‌شده = هر ماهی که هر دوره‌ای با آن هم‌پوشانی دارد
            while (m <= end) {
                val r = monthRange(m)
                if (p.fromEpoch <= r.second && p.toEpoch >= r.first) covered.add(m)
                m = nextYm(m)
            }
        }
        if (covered.contains(todayYm)) return

        // الگو: آخرین دوره ثبت‌شده
        val template = existing.maxByOrNull { it.fromEpoch }
        if (template == null) {
            // اگر هیچ دوره‌ای نیست، فقط ماه جاری ساخته می‌شود
            createMonthPeriod(db, todayYm, null)
            return
        }
        // ماه‌های جاافتاده از ماه بعد از آخرین دوره تا ماه جاری (حداکثر ۲۴ ماه)
        val lastYm = ymOf(template.toEpoch)
        val months = Fixed.monthsBetween(nextYm(lastYm), todayYm)
        months.takeLast(24).forEach { ym ->
            if (!covered.contains(ym)) createMonthPeriod(db, ym, template)
        }
    }

    private fun nextYm(ym: Int): Int {
        val y = ym / 100
        val m = ym % 100
        return if (m == 12) (y + 1) * 100 + 1 else ym + 1
    }

    private suspend fun createMonthPeriod(db: AppDatabase, ym: Int, template: ChargePeriod?) {
        val y = ym / 100
        val m = ym % 100
        val (from, to) = monthRange(ym)
        db.periodDao().upsert(
            ChargePeriod(
                title = periodTitle(y, m),
                fromEpoch = from,
                toEpoch = to,
                fromJ = Jalali.formatJ(from),
                toJ = Jalali.formatJ(to),
                configJson = template?.configJson ?: "{}",
                createdAt = System.currentTimeMillis()
            )
        )
    }

    /** ساخت رخداد ماه‌های جاری هزینه‌های دائمی */
    private suspend fun backfillPermanentExpenses(db: AppDatabase) {
        val all = db.expenseDao().listAll()
        val todayYm = Fixed.todayYm()
        all.filter { it.recurrence == Recurrence.PERMANENT && it.refTemplateId == 0L }.forEach { t ->
            val fromYm = ymOf(t.epochDay)
            if (fromYm >= todayYm) return@forEach
            val months = Fixed.monthsBetween(nextYm(fromYm), todayYm)
            val occurrences = all.filter { it.refTemplateId == t.id }
            val existingYms = occurrences.map { ymOf(it.epochDay) }.toSet()
            months.forEach { ym ->
                if (existingYms.contains(ym)) return@forEach
                val (epoch, jDate) = occurrenceDate(ym, t.epochDay)
                db.expenseDao().upsert(
                    t.copy(
                        id = 0,
                        epochDay = epoch,
                        jDate = jDate,
                        refTemplateId = t.id,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    /** ساخت رخداد ماه‌های جاری هزینه‌های اساسی دائمی */
    private suspend fun backfillPermanentBasics(db: AppDatabase) {
        val all = db.basicDao().listAll()
        val todayYm = Fixed.todayYm()
        all.filter { it.recurrence == Recurrence.PERMANENT && it.refTemplateId == 0L }.forEach { t ->
            val fromYm = ymOf(t.epochDay)
            if (fromYm >= todayYm) return@forEach
            val months = Fixed.monthsBetween(nextYm(fromYm), todayYm)
            val existingYms = all.filter { it.refTemplateId == t.id }.map { ymOf(it.epochDay) }.toSet()
            months.forEach { ym ->
                if (existingYms.contains(ym)) return@forEach
                val (epoch, jDate) = occurrenceDate(ym, t.epochDay)
                db.basicDao().upsert(
                    t.copy(
                        id = 0,
                        epochDay = epoch,
                        jDate = jDate,
                        refTemplateId = t.id,
                        paid = false,
                        paidJ = "",
                        paidEpoch = 0,
                        fishNo = "",
                        paidStages = 0,
                        paidAmount = 0,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    /** همان روزِ ماهِ الگو در ماه مقصد (با درنظرگرفتن طول ماه) */
    private fun occurrenceDate(ym: Int, templateEpoch: Long): Pair<Long, String> {
        val y = ym / 100
        val m = ym % 100
        val tj = Jalali.fromEpoch(templateEpoch)
        val day = tj[2].coerceIn(1, Jalali.monthLen(y, m))
        val epoch = Jalali.epochFromJalali(y, m, day)
        return epoch to Jalali.formatJ(epoch)
    }

    /** اجرای کامل خودکارسازی — در ابتدای برنامه و روزانه */
    suspend fun run(db: AppDatabase) {
        val s = db.settingsDao().getOnce()
        if (s == null || s.autoChargeOn) backfillPeriods(db)
        backfillPermanentExpenses(db)
        backfillPermanentBasics(db)
    }
}
