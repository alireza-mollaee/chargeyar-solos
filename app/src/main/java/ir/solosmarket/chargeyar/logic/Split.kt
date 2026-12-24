package ir.solosmarket.chargeyar.logic

import ir.solosmarket.chargeyar.data.BaseType
import ir.solosmarket.chargeyar.data.CatCfg
import ir.solosmarket.chargeyar.data.ChargePeriod
import ir.solosmarket.chargeyar.data.Expense
import ir.solosmarket.chargeyar.data.ExpenseCategory
import ir.solosmarket.chargeyar.data.Payment
import ir.solosmarket.chargeyar.data.PeriodCfg
import ir.solosmarket.chargeyar.data.SplitMethod
import ir.solosmarket.chargeyar.data.UnitEntity
import kotlin.math.floor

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

    /** Shares for all units of a period. Expenses are filtered to period range internally. */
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

    /** debt > 0 → unit owes; debt < 0 → unit has credit */
    fun overallDebt(
        periods: List<ChargePeriod>,
        units: List<UnitEntity>,
        expenses: List<Expense>,
        cats: List<ExpenseCategory>,
        payments: List<Payment>
    ): Map<Long, Long> {
        val due = HashMap<Long, Long>()
        periods.forEach { p ->
            computePeriod(p, PeriodCfg.fromJson(p.configJson), units, expenses, cats).forEach { l ->
                due[l.unitId] = (due[l.unitId] ?: 0L) + l.total
            }
        }
        val paid = HashMap<Long, Long>()
        payments.forEach { paid[it.unitId] = (paid[it.unitId] ?: 0L) + it.amount }
        val out = HashMap<Long, Long>()
        units.forEach { u -> out[u.id] = (due[u.id] ?: 0L) - (paid[u.id] ?: 0L) }
        return out
    }
}

object Calc {

    fun fundBalance(
        start: Long,
        payments: List<Payment>,
        incomes: List<ir.solosmarket.chargeyar.data.OtherIncome>,
        expenses: List<Expense>
    ): Long = start + payments.sumOf { it.amount } + incomes.sumOf { it.amount } - expenses.sumOf { it.amount }
}
