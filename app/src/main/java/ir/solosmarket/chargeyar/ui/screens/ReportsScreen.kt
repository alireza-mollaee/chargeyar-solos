package ir.solosmarket.chargeyar.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.solosmarket.chargeyar.data.PeriodCfg
import ir.solosmarket.chargeyar.data.occupantLabel
import ir.solosmarket.chargeyar.logic.Calc
import ir.solosmarket.chargeyar.logic.Split
import ir.solosmarket.chargeyar.print.Printer
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.SectionCard
import ir.solosmarket.chargeyar.ui.Success
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

@Composable
fun ReportsScreen(vm: AppViewModel) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("صورت‌حساب واحد", "خلاصه دوره", "گزارش کامل")
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        when (tab) {
            0 -> UnitReport(vm)
            1 -> PeriodReport(vm)
            else -> FullReport(vm)
        }
    }
}

@Composable
private fun UnitReport(vm: AppViewModel) {
    val units by vm.units.collectAsState()
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()
    val pays by vm.payments.collectAsState()
    val periods by vm.periods.collectAsState()
    val settings by vm.settings.collectAsState()
    val rial = LocalRial.current
    val ctx = LocalContext.current

    var unitIdx by remember { mutableStateOf(0) }
    var periodIdx by remember { mutableStateOf(0) } // 0 = all periods

    val expList = exps.map { it.e }
    val periodOptions = listOf("همه دوره‌ها") + periods.map { it.title }

    if (units.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyState(Icons.Filled.Print, "ابتدا واحد و دوره شارژ بسازید تا صورت‌حساب قابل چاپ باشد.")
        }
        return
    }

    val u = units[unitIdx.coerceIn(0, units.size - 1)]
    val unitPays = pays.filter { it.unitId == u.id }
    val dueAll = periods.sumOf { p ->
        Split.computePeriod(p, PeriodCfg.fromJson(p.configJson), listOf(u), expList, cats)
            .firstOrNull()?.total ?: 0L
    }
    val selectedPeriod = if (periodIdx == 0) null else periods.getOrNull(periodIdx - 1)
    // بدهی قبلی واحد فقط در نمای «همه دوره‌ها» جمع می‌شود تا با وضعیت واحدها و چاپ صورت‌حساب هم‌خوان باشد
    val dueShown = if (selectedPeriod == null) dueAll + u.initialDebt
    else Split.computePeriod(selectedPeriod, PeriodCfg.fromJson(selectedPeriod.configJson), listOf(u), expList, cats)
        .firstOrNull()?.total ?: 0L
    val paidShown = if (selectedPeriod == null) unitPays.sumOf { it.amount }
    else unitPays.filter { it.epochDay >= selectedPeriod.fromEpoch && it.epochDay <= selectedPeriod.toEpoch }
        .sumOf { it.amount }
    val balance = dueShown - paidShown

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        LabeledDropdown(
            "واحد",
            units.map { "واحد " + Fmt.toFa(it.number) },
            unitIdx,
            modifier = Modifier.fillMaxWidth()
        ) { unitIdx = it }
        Spacer(Modifier.height(8.dp))
        LabeledDropdown(
            "دوره",
            periodOptions,
            periodIdx,
            modifier = Modifier.fillMaxWidth()
        ) { periodIdx = it }
        Spacer(Modifier.height(12.dp))

        SectionCard("صورت‌حساب واحد " + Fmt.toFa(u.number)) {
            Text(
                if (u.occupantLabel().isNotBlank()) "ساکن: " + u.occupantLabel() else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("سهم شارژ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Fmt.money(dueShown, rial), fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("پرداخت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Fmt.money(paidShown, rial), color = Success, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text(if (balance > 0) "بدهی" else "بستانکاری", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Fmt.money(if (balance > 0) balance else -balance, rial),
                        color = if (balance > 0) Danger else Success,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                "تعداد پرداخت‌ها: " + Fmt.toFa(unitPays.size.toString()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    Printer.printHtml(
                        ctx,
                        "صورت‌حساب واحد " + u.number,
                        Printer.unitHtml(settings, u, periods, cats, expList, pays)
                    )
                }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Print, contentDescription = null)
                    Text("چاپ")
                }
                OutlinedButton(onClick = {
                    Printer.shareText(
                        ctx,
                        Printer.shareUnitText(settings, u, periods, cats, expList, pays)
                    )
                }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Text("اشتراک")
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "در نسخه چاپی، سهم هر دوره، تاریخچه کامل پرداخت‌ها و مانده نهایی همراه اطلاعات ساختمان و پانوشت کپی‌رایت درج می‌شود.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PeriodReport(vm: AppViewModel) {
    val units by vm.units.collectAsState()
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()
    val pays by vm.payments.collectAsState()
    val periods by vm.periods.collectAsState()
    val settings by vm.settings.collectAsState()
    val rial = LocalRial.current
    val ctx = LocalContext.current

    var periodIdx by remember { mutableStateOf(0) }
    val expList = exps.map { it.e }

    if (periods.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyState(Icons.Filled.Print, "دوره‌ای ساخته نشده است.")
        }
        return
    }

    val idx = periodIdx.coerceIn(0, periods.size - 1)
    val p = periods[idx]
    val lines = Split.computePeriod(p, PeriodCfg.fromJson(p.configJson), units, expList, cats)
    val inRange = pays.filter { it.epochDay >= p.fromEpoch && it.epochDay <= p.toEpoch }
    val due = lines.sumOf { it.total }
    val paid = inRange.sumOf { it.amount }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        LabeledDropdown(
            "دوره",
            periods.map { it.title },
            periodIdx,
            modifier = Modifier.fillMaxWidth()
        ) { periodIdx = it }
        Spacer(Modifier.height(12.dp))

        SectionCard("خلاصه دوره «" + p.title + "»") {
            Text(
                "جمع شارژ: " + Fmt.money(due, rial) + " | وصول‌شده: " + Fmt.money(paid, rial) +
                        " | مانده: " + Fmt.money((due - paid).coerceAtLeast(0), rial),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(10.dp))
            lines.forEach { l ->
                val paidU = inRange.filter { it.unitId == l.unitId }.sumOf { it.amount }
                val bal = l.total - paidU
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "واحد " + Fmt.toFa(l.unitNo),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "سهم " + Fmt.num(l.total) + " | پرداخت " + Fmt.num(paidU) +
                                " | مانده " + Fmt.num(bal),
                        color = if (bal > 0) Danger else Success,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    Printer.printHtml(
                        ctx,
                        "خلاصه دوره " + p.title,
                        Printer.periodHtml(settings, p, lines, cats, expList, pays, units)
                    )
                }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Print, contentDescription = null)
                    Text("چاپ")
                }
                OutlinedButton(onClick = {
                    Printer.shareText(ctx, Printer.sharePeriodText(settings, p, lines, pays))
                }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Text("اشتراک")
                }
            }
        }
    }
}

@Composable
private fun FullReport(vm: AppViewModel) {
    val units by vm.units.collectAsState()
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()
    val pays by vm.payments.collectAsState()
    val incomes by vm.incomes.collectAsState()
    val periods by vm.periods.collectAsState()
    val settings by vm.settings.collectAsState()
    val fixedHist by vm.fixedList.collectAsState()
    val basics by vm.basics.collectAsState()
    val rial = LocalRial.current
    val ctx = LocalContext.current

    val expList = exps.map { it.e }
    val fund = Calc.fundBalance(settings?.startBalance ?: 0, pays, incomes, expList, basics)
    val mRange = remember { Jalali.monthRange(Jalali.todayEpoch()) }
    val monthIncome = pays.filter { it.epochDay >= mRange.first && it.epochDay < mRange.second }.sumOf { it.amount } +
            incomes.filter { it.epochDay >= mRange.first && it.epochDay < mRange.second }.sumOf { it.amount }
    val monthExpense = expList.filter { it.epochDay >= mRange.first && it.epochDay < mRange.second }.sumOf { it.amount }
    val tj = remember { Jalali.fromEpoch(Jalali.todayEpoch()) }
    val monthLabel = Jalali.monthNames[tj[1] - 1] + " " + tj[0]

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        SectionCard("گزارش کامل ساختمان") {
            Text(
                "موجودی صندوق: " + Fmt.money(fund, rial),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "دریافتی " + monthLabel + ": " + Fmt.money(monthIncome, rial) +
                        " | هزینه " + monthLabel + ": " + Fmt.money(monthExpense, rial),
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(10.dp))
            Text("جمع هزینه‌ها بر اساس دسته:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            cats.forEach { c ->
                val amount = expList.filter { it.categoryId == c.id }.sumOf { it.amount }
                if (amount > 0) {
                    Text(
                        c.name + ": " + Fmt.money(amount, rial),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            val debt = Split.overallDebt(
                periods, units, expList, cats, pays,
                settings?.fixedChargeOn ?: false, fixedHist
            )
            units.forEach { u ->
                val d = debt[u.id] ?: 0L
                Text(
                    "واحد " + Fmt.toFa(u.number) + ": " +
                            if (d > 0) "بدهکار " + Fmt.money(d, rial)
                            else if (d < 0) "بستانکار " + Fmt.money(-d, rial)
                            else "تسویه",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (d > 0) Danger else if (d < 0) Success else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    Printer.printHtml(
                        ctx,
                        "گزارش کامل ساختمان",
                        Printer.fullHtml(
                            settings, units, cats, expList, pays, incomes, periods,
                            fund, monthLabel, monthIncome, monthExpense,
                            settings?.fixedChargeOn ?: false, fixedHist
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Print, contentDescription = null)
                Text("چاپ گزارش کامل")
            }
        }
    }
}
