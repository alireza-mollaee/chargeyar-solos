package ir.solosmarket.chargeyar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import ir.solosmarket.chargeyar.logic.Calc
import ir.solosmarket.chargeyar.logic.Split
import ir.solosmarket.chargeyar.print.Printer
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MonthBar
import ir.solosmarket.chargeyar.ui.MiniBars
import ir.solosmarket.chargeyar.ui.Success
import ir.solosmarket.chargeyar.ui.CollectProgress
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

@Composable
fun DashboardScreen(vm: AppViewModel, nav: NavController) {
    val units by vm.units.collectAsState()
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()
    val pays by vm.payments.collectAsState()
    val incomes by vm.incomes.collectAsState()
    val periods by vm.periods.collectAsState()
    val settings by vm.settings.collectAsState()
    val bankAcc by vm.bankAccount.collectAsState()
    val bankTxs by vm.bankTxs.collectAsState()
    val fixedHist by vm.fixedList.collectAsState()
    val basics by vm.basics.collectAsState()
    val rial = LocalRial.current

    val ctx = androidx.compose.ui.platform.LocalContext.current
    val today = remember { Jalali.todayEpoch() }
    val expList = exps.map { it.e }

    val fund = Calc.fundBalance(settings?.startBalance ?: 0, pays, incomes, expList, basics)
    val mRange = remember(today) { Jalali.monthRange(today) }
    val monthIncome = pays.filter { it.epochDay >= mRange.first && it.epochDay < mRange.second }.sumOf { it.amount } +
            incomes.filter { it.epochDay >= mRange.first && it.epochDay < mRange.second }.sumOf { it.amount }
    val monthExpense = expList.filter { it.epochDay >= mRange.first && it.epochDay < mRange.second }.sumOf { it.amount }

    val debt = Split.overallDebt(
        periods, units, expList, cats, pays,
        settings?.fixedChargeOn ?: false, fixedHist
    )
    val debtors = units.filter { (debt[it.id] ?: 0L) > 0 }
        .sortedByDescending { debt[it.id] ?: 0L }.take(5)
    val creditors = units.filter { (debt[it.id] ?: 0L) < 0 }
        .sortedBy { debt[it.id] ?: 0L }.take(3)

    val lastPeriod = periods.maxByOrNull { it.fromEpoch }
    val lastPeriodPaid = lastPeriod?.let {
        pays.filter { pm -> pm.epochDay >= it.fromEpoch && pm.epochDay <= it.toEpoch }.sumOf { pm -> pm.amount }
    } ?: 0L

    val bars = remember(pays, incomes, expList, today) {
        val tj = Jalali.fromEpoch(today)
        val all = mutableListOf<MonthBar>()
        var y = tj[0]
        var m = tj[1]
        repeat(6) {
            val start = Jalali.startOfMonthEpoch(y, m)
            val ny = if (m == 12) y + 1 else y
            val nm = if (m == 12) 1 else m + 1
            val end = Jalali.startOfMonthEpoch(ny, nm)
            val inc = pays.filter { it.epochDay >= start && it.epochDay < end }.sumOf { it.amount } +
                    incomes.filter { it.epochDay >= start && it.epochDay < end }.sumOf { it.amount }
            val exp = expList.filter { it.epochDay >= start && it.epochDay < end }.sumOf { it.amount }
            all.add(0, MonthBar(Jalali.monthNames[m - 1], inc, exp))
            if (m == 1) { y -= 1; m = 12 } else { m -= 1 }
        }
        // حذف ماه‌های خالی از ابتدای نمودار؛ فقط ماه‌هایی که دریافتی یا هزینه داشته‌اند نمایش داده می‌شوند
        val firstData = all.indexOfFirst { it.income > 0 || it.expense > 0 }
        if (firstData >= 0) all.subList(firstData, all.size).toList() else emptyList()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "شارژیار سولوس",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    if (settings?.buildingName.isNullOrBlank()) "مدیریت شارژ و صندوق ساختمان"
                    else settings?.buildingName ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                Jalali.formatLong(today),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    "موجودی صندوق",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Text(
                    Fmt.money(fund, rial),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "دریافتی این ماه: " + Fmt.money(monthIncome, rial),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Text(
                    "هزینه این ماه: " + Fmt.money(monthExpense, rial),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        val acc = bankAcc ?: ir.solosmarket.chargeyar.data.BankAccount(id = 1)
        if (acc.bankName.isNotBlank()) {
            val mRangeBank = remember(today) { Jalali.monthRange(today) }
            val bankIn = bankTxs.filter { it.kind == ir.solosmarket.chargeyar.data.BankTxKind.DEPOSIT &&
                it.epochDay >= mRangeBank.first && it.epochDay < mRangeBank.second }.sumOf { it.amount }
            val bankOut = bankTxs.filter { it.kind == ir.solosmarket.chargeyar.data.BankTxKind.WITHDRAW &&
                it.epochDay >= mRangeBank.first && it.epochDay < mRangeBank.second }.sumOf { it.amount }
            val bankBalance = acc.startBalance +
                    bankTxs.filter { it.kind == ir.solosmarket.chargeyar.data.BankTxKind.DEPOSIT }.sumOf { it.amount } -
                    bankTxs.filter { it.kind == ir.solosmarket.chargeyar.data.BankTxKind.WITHDRAW }.sumOf { it.amount }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2980B9))
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "حساب بانکی — بانک " + acc.bankName,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Text(
                        Fmt.money(bankBalance, rial),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "واریز این ماه: " + Fmt.money(bankIn, rial) + " | برداشت این ماه: " + Fmt.money(bankOut, rial),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    TextButton(onClick = { nav.navigate("bank") }) {
                        Text("مشاهده گردش حساب", color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (lastPeriod != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "آخرین دوره شارژ: " + lastPeriod.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    val due = Split.computePeriod(
                        lastPeriod,
                        ir.solosmarket.chargeyar.data.PeriodCfg.fromJson(lastPeriod.configJson),
                        units, expList, cats
                    ).sumOf { it.total }
                    CollectProgress(lastPeriodPaid, due)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "شارژ: " + Fmt.money(due, rial) + " | وصول‌شده: " + Fmt.money(lastPeriodPaid, rial),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { nav.navigate("charges") }) { Text("مشاهده دوره‌ها") }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "بدهکاران و بستانکاران",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                if (debtors.isEmpty() && creditors.isEmpty()) {
                    Text(
                        "واحد یا دوره‌ای ثبت نشده است؛ از تب «واحدها» واحدها را اضافه کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    debtors.forEach { u ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("واحد " + Fmt.toFa(u.number), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                Fmt.money(debt[u.id] ?: 0L, rial),
                                color = Danger,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    creditors.forEach { u ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("واحد " + Fmt.toFa(u.number), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                Fmt.money(-(debt[u.id] ?: 0L), rial),
                                color = Success,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    TextButton(onClick = { nav.navigate("reports") }) { Text("گزارش کامل واحدها") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "نمودار ۶ ماه اخیر",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (bars.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "در ۶ ماه اخیر دریافتی یا هزینه‌ای ثبت نشده است. با ثبت پرداخت و هزینه، نمودار نمایش داده می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.padding(end = 4.dp).height(10.dp).width(10.dp)
                                .background(Success, CircleShape)
                        )
                        Text("دریافتی", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(12.dp))
                        Box(
                            Modifier.padding(end = 4.dp).height(10.dp).width(10.dp)
                                .background(Danger, CircleShape)
                        )
                        Text("هزینه", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    MiniBars(bars)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { nav.navigate("calendar") }, modifier = Modifier.weight(1f)) { Text("تقویم وقایع") }
            OutlinedButton(onClick = { nav.navigate("bank") }, modifier = Modifier.weight(1f)) { Text("حساب بانکی") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { nav.navigate("payments") }, modifier = Modifier.weight(1f)) { Text("ثبت پرداخت") }
            OutlinedButton(onClick = { nav.navigate("expenses") }, modifier = Modifier.weight(1f)) { Text("ثبت هزینه") }
            OutlinedButton(onClick = { nav.navigate("fund") }, modifier = Modifier.weight(1f)) { Text("صندوق") }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "نسخه پایدار با حذف و نصب جدید بدون از دست رفتن اطلاعات به‌روزرسانی می‌شود.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = {
            Printer.shareText(
                ctx,
                "شارژیار سولوس — مدیریت شارژ و صندوق ساختمان\nsolosmarket.ir"
            )
        }) { Text("معرفی برنامه به دیگران") }
    }
}
