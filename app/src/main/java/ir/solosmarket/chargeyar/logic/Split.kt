package ir.solosmarket.chargeyar.logic

import ir.solosmarket.chargeyar.data.BaseType
import ir.solosmarket.chargeyar.data.CatCfg
import ir.solosmarket.chargeyar.data.CatPayer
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

/** دسته‌های «قبض» (آب/برق/گاز/تلفن) برای برچسب‌گذاری و گزارش */
object Cats {
    fun isBill(name: String): Boolean =
        listOf("آب", "برق", "گاز", "تلفن", "قبض").any { name.contains(it) }
}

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

    /** توزیع یک مبلغ بین واحدها بر اساس روش تقسیم (برای هزینه‌های خارج از دوره‌ها) */
    fun distribute(
        amount: Long,
        method: SplitMethod,
        cfg: CatCfg?,
        units: List<UnitEntity>
    ): List<Long> = amountsFor(method, cfg, amount, units)

    /** آیا این هزینه داخل بازهٔ دورهٔ شارژ است؟ */
    private fun inAnyPeriod(e: Expense, periods: List<ChargePeriod>): Boolean =
        periods.any { e.epochDay >= it.fromEpoch && e.epochDay <= it.toEpoch }

    /** Shares for all units of a period. Expenses are filtered to period range internally.
     *  دسته‌هایی که «از مالک ساختمان» وصول می‌شوند در سهم واحدها لحاظ نمی‌شوند. */
    fun computePeriod(
        period: ChargePeriod,
        cfg: PeriodCfg,
        units: List<UnitEntity>,
        expenses: List<Expense>,
        cats: List<ExpenseCategory>
    ): List<PeriodLine> {
        val payerCats = cats.filter { it.payer == CatPayer.BUILDING_OWNER }.map { it.id }.toSet()
        val amounts = HashMap<Long, Long>()
        expenses.forEach { e ->
            if (e.epochDay >= period.fromEpoch && e.epochDay <= period.toEpoch) {
                amounts[e.categoryId] = (amounts[e.categoryId] ?: 0L) + e.amount
            }
        }
        val perUnit = Array(units.size) { HashMap<Long, Long>() }
        cfg.cats.filter { it.include && it.catId !in payerCats }.forEach { cc ->
            val amount = amounts[cc.catId] ?: 0L
            if (amount <= 0) return@forEach
            val parts = amountsFor(cc.method, cc, amount, units)
            parts.forEachIndexed { i, p ->
                if (p != 0L) perUnit[i][cc.catId] = (perUnit[i][cc.catId] ?: 0L) + p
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

    /** debt > 0 → unit owes; debt < 0 → unit has credit (مازاد پرداخت).
     *  In fixed-charge mode (fixedOn=true) due accrues monthly per unit from the
     *  fixed-charge history instead of being computed from periods.
     *  initialDebt (بدهی اولیه واحد / مانده از قبل) is always added to the due.
     *
     *  اصلاح محاسبه: هزینه‌های ثبت‌شده خارج از بازهٔ همهٔ دوره‌ها (مثل قبض‌هایی که
     *  بعد از ساخت دوره وارد شده‌اند) نیز به سهم واحدها اضافه می‌شوند تا جمع
     *  «شارژ + قبض» درست وصول شود. دسته‌های «از مالک ساختمان» از سهم واحدها
     *  حذف می‌شوند. */
    fun overallDebt(
        periods: List<ChargePeriod>,
        units: List<UnitEntity>,
        expenses: List<Expense>,
        cats: List<ExpenseCategory>,
        payments: List<Payment>,
        fixedOn: Boolean = false,
        fixedHistory: List<FixedCharge> = emptyList()
    ): Map<Long, Long> {
        val stats = overallStats(periods, units, expenses, cats, payments, fixedOn, fixedHistory)
        return stats.balances
    }

    /** محاسبهٔ کامل: بدهی هر واحد + جمع‌های کل برای داشبورد و گزارش‌ها */
    fun overallStats(
        periods: List<ChargePeriod>,
        units: List<UnitEntity>,
        expenses: List<Expense>,
        cats: List<ExpenseCategory>,
        payments: List<Payment>,
        fixedOn: Boolean = false,
        fixedHistory: List<FixedCharge> = emptyList()
    ): DebtStats {
        val paid = HashMap<Long, Long>()
        payments.forEach { paid[it.unitId] = (paid[it.unitId] ?: 0L) + it.amount }
        val due = HashMap<Long, Long>()
        if (fixedOn && fixedHistory.isNotEmpty()) {
            val start = fixedHistory.minOf { it.fromYm }
            val dueFixed = Fixed.accruedPerUnit(fixedHistory, start, Fixed.todayYm())
            units.forEach { u -> due[u.id] = dueFixed + u.initialDebt }
        } else {
            periods.forEach { p ->
                computePeriod(p, PeriodCfg.fromJson(p.configJson), units, expenses, cats).forEach { l ->
                    due[l.unitId] = (due[l.unitId] ?: 0L) + l.total
                }
            }
            // هزینه‌های خارج از بازهٔ دوره‌ها (قبض‌ها/هزینه‌هایی که بعداً ثبت شده‌اند)
            val orphan = expenses.filter { !inAnyPeriod(it, periods) }
                .groupBy { it.categoryId }
            orphan.forEach { (catId, list) ->
                val cat = cats.firstOrNull { it.id == catId } ?: return@forEach
                if (cat.payer == CatPayer.BUILDING_OWNER) return@forEach
                val amount = list.sumOf { it.amount }
                if (amount <= 0) return@forEach
                val parts = distribute(amount, list.firstOrNull()?.methodOverride ?: cat.method, null, units)
                parts.forEachIndexed { i, p ->
                    if (p != 0L) due[units[i].id] = (due[units[i].id] ?: 0L) + p
                }
            }
        }
        val balances = HashMap<Long, Long>()
        units.forEach { u -> balances[u.id] = (due[u.id] ?: 0L) - (paid[u.id] ?: 0L) }
        val debtors = units.mapNotNull { u -> balances[u.id]?.takeIf { it > 0 } }
        val creditors = units.mapNotNull { u -> balances[u.id]?.takeIf { it < 0 }?.let { -it } }
        return DebtStats(
            balances = balances,
            dues = due,
            paid = paid,
            totalDue = due.values.sum(),
            totalPaid = paid.values.sum(),
            debtorsCount = debtors.size,
            debtorsTotal = debtors.sum(),
            creditorsCount = creditors.size,
            creditorsTotal = creditors.sum(),
            settledCount = units.count { (balances[it.id] ?: 0L) == 0L }
        )
    }
}

/** خلاصهٔ وضعیت بدهی/بستانکاری ساختمان برای داشبورد و گزارش‌ها */
data class DebtStats(
    val balances: Map<Long, Long>,
    val dues: Map<Long, Long>,
    val paid: Map<Long, Long>,
    val totalDue: Long,
    val totalPaid: Long,
    val debtorsCount: Int,
    val debtorsTotal: Long,
    val creditorsCount: Int,
    val creditorsTotal: Long,
    val settledCount: Int
)

object Calc {

    fun fundBalance(
        start: Long,
        payments: List<Payment>,
        incomes: List<ir.solosmarket.chargeyar.data.OtherIncome>,
        expenses: List<Expense>,
        essential: List<ir.solosmarket.chargeyar.data.EssentialExpense> = emptyList()
    ): Long = start + payments.sumOf { it.amount } + incomes.sumOf { it.amount } -
            expenses.sumOf { it.amount } - essential.sumOf { it.amount }
}
