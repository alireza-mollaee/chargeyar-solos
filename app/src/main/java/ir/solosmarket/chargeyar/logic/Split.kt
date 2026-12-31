package ir.solosmarket.chargeyar.logic

import ir.solosmarket.chargeyar.data.BaseType
import ir.solosmarket.chargeyar.data.CatCfg
import ir.solosmarket.chargeyar.data.ChargePeriod
import ir.solosmarket.chargeyar.data.Expense
import ir.solosmarket.chargeyar.data.ExpenseCategory
import ir.solosmarket.chargeyar.data.FixedCharge
import ir.solosmarket.chargeyar.data.Payment
import ir.solosmarket.chargeyar.data.PeriodCfg
import ir.solosmarket.chargeyar.data.SplitMethod
import ir.solosmarket.chargeyar.data.UnitEntity
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali
import kotlin.math.floor

/** Fixed monthly charge (شارژ ثابت) helpers */
object Fixed {

    /** Current Jalali month as ym, e.g. 140407 */
    fun todayYm(): Int {
        val j = Jalali.fromEpoch(Jalali.todayEpoch())
        return j[0] * 100 + j[1]
    }

    fun monthLabel(ym: Int): String {
        val y = ym / 100
        val m = ym % 100
        if (m < 1 || m > 12) return Fmt.toFa(y.toString())
        return Jalali.monthNames[m - 1] + " " + Fmt.toFa(y.toString())
    }

    /** Applicable monthly amount for the given ym: latest change with fromYm <= ym */
    fun amountFor(history: List<FixedCharge>, ym: Int): Long =
        history.filter { it.fromYm <= ym }.maxByOrNull { it.fromYm }?.amount ?: 0L

    /** List of months from fromYm to toYm inclusive (handles year rollover) */
    fun monthsBetween(fromYm: Int, toYm: Int): List<Int> {
        val out = mutableListOf<Int>()
        if (fromYm <= 0 || toYm < fromYm) return out
        var y = fromYm / 100
        var m = fromYm % 100
        while (out.size < 1200) {
            val ym = y * 100 + m
            out.add(ym)
            if (ym >= toYm) break
            if (m == 12) { y += 1; m = 1 } else m += 1
        }
        return out
    }

    /** Total due per unit from start month through end month (inclusive) */
    fun accruedPerUnit(history: List<FixedCharge>, fromYm: Int, toYm: Int): Long {
        val months = monthsBetween(fromYm, toYm)
        if (months.isEmpty()) return 0L
        return months.sumOf { amountFor(history, it) }
    }
}

/** Computed share of one unit inside one period */
data class PeriodLine(
    val unitId: Long,
    val unitNo: String,
    val perCat: Map<Long, Long>,
    val base: Long,
    val adj: Long
) {
    val auto: Long get() = perCat.values.sum()
    val total: Long get() = auto + base + adj
}

object Split {

    /** Equal split with remainder distributed to first units */
    fun equal(total: Long, n: Int): List<Long> {
        if (n <= 0) return emptyList()
        val base = total / n
        val rem = total - base * n
        return List(n) { base + if (it < rem) 1L else 0L }
    }

    /** Proportional split by weights; zero-weight units get zero; remainder to largest fractions */
    fun prop(total: Long, weights: List<Double>): List<Long> {
        val n = weights.size
        if (n == 0) return emptyList()
        val sum = weights.sum()
        if (sum <= 0.0) return List(n) { 0L }
        val exact = weights.map { total * it / sum }
        val base = exact.map { floor(it).toLong() }
        var rem = total - base.sum()
        val out = base.toMutableList()
        if (rem > 0) {
            val order = exact.withIndex().sortedByDescending { it.value - floor(it.value) }.map { it.index }
            var k = 0
            while (rem > 0) {
                out[order[k % order.size]] += 1L
                rem -= 1L
                k += 1
            }
        }
        return out
    }

    private fun amountsFor(method: SplitMethod, cfg: CatCfg?, amount: Long, units: List<UnitEntity>): List<Long> {
        val n = units.size
        return when (method) {
            SplitMethod.PERSON -> prop(amount, units.map { it.residents.toDouble() })
            SplitMethod.UNIT -> equal(amount, n)
            SplitMethod.AREA -> prop(amount, units.map { it.area })
            SplitMethod.MIXED -> {
                val fixedPct = (cfg?.fixedPct ?: 50).coerceIn(0, 100)
                val fixed = amount * fixedPct / 100
                val variable = amount - fixed
                val fixedParts = equal(fixed, n)
                val varParts = when (cfg?.varMethod ?: SplitMethod.UNIT) {
                    SplitMethod.PERSON -> prop(variable, units.map { it.residents.toDouble() })
                    SplitMethod.AREA -> prop(variable, units.map { it.area })
                    else -> equal(variable, n)
                }
                fixedParts.zip(varParts) { a, b -> a + b }
            }
        }
    }

    /** Shares for all units of a period. Expenses are filtered to period range internally.
     *  دسته‌هایی که پس از ساختن دوره اضافه شده‌اند (و در پیکربندی دوره نیستند) با روش پیش‌فرض خودشان محاسبه می‌شوند. */
    fun computePeriod(
        period: ChargePeriod,
        cfg: PeriodCfg,
        units: List<UnitEntity>,
        expenses: List<Expense>,
        cats: List<ExpenseCategory>
    ): List<PeriodLine> {
        val amounts = HashMap<Long, Long>()
        expenses.forEach { e ->
            if (e.epochDay >= period.fromEpoch && e.epochDay <= period.toEpoch) {
                amounts[e.categoryId] = (amounts[e.categoryId] ?: 0L) + e.amount
            }
        }
        val perUnit = Array(units.size) { HashMap<Long, Long>() }
        cfg.cats.filter { it.include }.forEach { cc ->
            val amount = amounts[cc.catId] ?: 0L
            if (amount <= 0) return@forEach
            val parts = amountsFor(cc.method, cc, amount, units)
            parts.forEachIndexed { i, p ->
                if (p != 0L) perUnit[i][cc.catId] = (perUnit[i][cc.catId] ?: 0L) + p
            }
        }
        // دسته‌های جدیدی که هنگام ساختن دوره وجود نداشتند
        val configured = cfg.cats.associateBy { it.catId }
        cats.forEach { c ->
            if (configured[c.id] == null) {
                val amount = amounts[c.id] ?: 0L
                if (amount > 0) {
                    amountsFor(c.method, null, amount, units).forEachIndexed { i, p ->
                        if (p != 0L) perUnit[i][c.id] = (perUnit[i][c.id] ?: 0L) + p
                    }
                }
            }
        }
        val baseParts = when (cfg.baseType) {
            BaseType.NONE -> List(units.size) { 0L }
            BaseType.PER_UNIT -> equal(cfg.baseAmount, units.size)
            BaseType.PER_AREA -> prop(cfg.baseAmount, units.map { it.area })
            BaseType.PER_PERSON -> prop(cfg.baseAmount, units.map { it.residents.toDouble() })
        }
        return units.mapIndexed { i, u ->
            PeriodLine(u.id, u.number, perUnit[i], baseParts[i], cfg.adjFor(u.id))
        }
    }

    /** debt > 0 → unit owes; debt < 0 → unit has credit.
     *  In fixed-charge mode (fixedOn=true) due accrues monthly per unit from the
     *  fixed-charge history instead of being computed from periods.
     *  initialDebt (بدهی اولیه واحد / مانده از قبل) is always added to the due. */
    fun overallDebt(
        periods: List<ChargePeriod>,
        units: List<UnitEntity>,
        expenses: List<Expense>,
        cats: List<ExpenseCategory>,
        payments: List<Payment>,
        fixedOn: Boolean = false,
        fixedHistory: List<FixedCharge> = emptyList()
    ): Map<Long, Long> =
        overallDebtDetailed(periods, units, expenses, cats, payments, fixedOn, fixedHistory)
            .mapValues { it.value.balance }

    /** همان محاسبه بدهی با تفکیک کامل (سهم / بدهی قبلی / پرداخت) برای نمایش شفاف در رابط کاربری */
    fun overallDebtDetailed(
        periods: List<ChargePeriod>,
        units: List<UnitEntity>,
        expenses: List<Expense>,
        cats: List<ExpenseCategory>,
        payments: List<Payment>,
        fixedOn: Boolean = false,
        fixedHistory: List<FixedCharge> = emptyList()
    ): Map<Long, UnitDebt> {
        val paidAll = HashMap<Long, Long>()
        payments.forEach { paidAll[it.unitId] = (paidAll[it.unitId] ?: 0L) + it.amount }
        val out = HashMap<Long, UnitDebt>()
        if (fixedOn && fixedHistory.isNotEmpty()) {
            val start = fixedHistory.minOf { it.fromYm }
            val dueFixed = Fixed.accruedPerUnit(fixedHistory, start, Fixed.todayYm())
            // فقط پرداخت‌های از ابتدای ماهِ شروع شارژ ثابت به بعد از بدهی این مدل کسر می‌شوند؛
            // پرداخت‌های ثبت‌شده در دوره‌ی مدل قبلی (یا قبل از ماه اعمال شارژ ثابت) نباید
            // شارژ ثابت ماه‌های جدید را تسویه کنند وگرنه واحدهای پرداخت‌کرده به اشتباه بستانکار می‌شدند
            val startEpoch = Jalali.startOfMonthEpoch(start / 100, start % 100)
            val paidFixed = HashMap<Long, Long>()
            payments.forEach { p ->
                if (p.epochDay >= startEpoch) {
                    paidFixed[p.unitId] = (paidFixed[p.unitId] ?: 0L) + p.amount
                }
            }
            units.forEach { u ->
                out[u.id] = UnitDebt.of(dueFixed, u.initialDebt, paidFixed[u.id] ?: 0L)
            }
            return out
        }
        // هر هزینه فقط در «اولین دوره‌ای که بازه‌اش آن را در بر می‌گیرد» حساب می‌شود؛
        // در غیر این صورت دو دوره با بازه‌های هم‌پوشان، سهم هر واحد را دوبرابر کرده و
        // واحدهای پرداخت‌کرده به‌اشتباه بدهکار نمایش داده می‌شدند
        val owner = HashMap<Long, ChargePeriod>()
        periods.sortedBy { it.fromEpoch }.forEach { p ->
            expenses.forEach { e ->
                if (e.epochDay >= p.fromEpoch && e.epochDay <= p.toEpoch && !owner.containsKey(e.id)) {
                    owner[e.id] = p
                }
            }
        }
        val due = HashMap<Long, Long>()
        periods.forEach { p ->
            val ownExpenses = expenses.filter { owner[it.id] == p }
            computePeriod(p, PeriodCfg.fromJson(p.configJson), units, ownExpenses, cats).forEach { l ->
                due[l.unitId] = (due[l.unitId] ?: 0L) + l.total
            }
        }
        units.forEach { u -> out[u.id] = UnitDebt.of(due[u.id] ?: 0L, u.initialDebt, paidAll[u.id] ?: 0L) }
        return out
    }
}

/** تفکیک وضعیت مالی یک واحد برای نمایش شفاف «چرا بدهکار/بستانکار است»
 *
 *  خواسته ۱.۵: وقتی واحد بدهی قبلی‌اش را پرداخت کرده، دیگر نباید در توضیحات آن واحد نمایش داده شود.
 *  برای این کار پرداخت‌های ثبت‌شده ابتدا بدهی قبلی را می‌پوشانند (paidInitial) و باقیِ پرداخت
 *  به سهم شارژ تعلق می‌گیرد؛ مانده کل دقیقاً مثل قبل است:
 *  balance = due + (initial − paidInitial) − (paid − paidInitial) = due + initial − paid */
data class UnitDebt(
    val due: Long,          // جمع سهم شارژ (دوره‌ها یا شارژ ثابت)
    val initial: Long,      // بدهی قبلی ثبت‌شده واحد
    val paid: Long,         // جمع پرداخت‌های ثبت‌شده
    val paidInitial: Long = 0 // بخشی از پرداخت‌ها که بدهی قبلی را پوشانده است
) {
    /** باقیمانده بدهی قبلی؛ وقتی صفر است دیگر در توضیحات واحد نمایش داده نمی‌شود */
    val initialRemaining: Long get() = (initial - paidInitial).coerceAtLeast(0L)
    /** پرداخت‌هایی که سهم شارژ را پوشانده‌اند */
    val paidCharge: Long get() = paid - paidInitial
    val balance: Long get() = due + initialRemaining - paidCharge

    companion object {
        fun of(due: Long, initial: Long, paid: Long): UnitDebt {
            val pi = initial.coerceAtLeast(0L).coerceAtMost(paid.coerceAtLeast(0L))
            return UnitDebt(due, initial, paid, pi)
        }
    }
}

object Calc {

    /** موجودی صندوق = موجودی اولیه + پرداخت‌ها + درآمدها − هزینه‌های پرداخت‌شده −
     *  هزینه‌های اساسی که واقعاً پرداخت شده‌اند (خواسته ۱.۵: کسر از صندوق فقط با ثبت پرداخت
     *  در هر مرحله انجام می‌شود، نه با ثبت هزینه) */
    fun fundBalance(
        start: Long,
        payments: List<Payment>,
        incomes: List<ir.solosmarket.chargeyar.data.OtherIncome>,
        expenses: List<Expense>,
        basics: List<ir.solosmarket.chargeyar.data.BasicExpense> = emptyList()
    ): Long =
        start + payments.sumOf { it.amount } + incomes.sumOf { it.amount } -
                expenses.filter { it.paid }.sumOf { it.amount } -
                basics.sumOf { it.paidAmount.coerceAtLeast(0L) }

    /** جمع هزینه‌ها و قبض‌های پرداخت‌نشده (در انتظار وصول/پرداخت) */
    fun unpaidExpenses(expenses: List<Expense>): Long =
        expenses.filter { !it.paid }.sumOf { it.amount }

    /** جمع باقیمانده پرداخت هزینه‌های اساسی (ثبت‌شده ولی هنوز کامل پرداخت نشده) */
    fun pendingBasics(basics: List<ir.solosmarket.chargeyar.data.BasicExpense>): Long =
        basics.sumOf { (it.amount - it.paidAmount).coerceAtLeast(0L) }
}
