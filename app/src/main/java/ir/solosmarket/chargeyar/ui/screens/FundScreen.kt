package ir.solosmarket.chargeyar.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.solosmarket.chargeyar.data.OtherIncome
import ir.solosmarket.chargeyar.logic.Calc
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.JDateField
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.Success
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

private data class LedgerRow(val title: String, val amount: Long, val epoch: Long, val income: Boolean, val receiptNo: String = "")

@Composable
fun FundScreen(vm: AppViewModel) {
    val units by vm.units.collectAsState()
    val pays by vm.payments.collectAsState()
    val incomes by vm.incomes.collectAsState()
    val exps by vm.expenses.collectAsState()
    val settings by vm.settings.collectAsState()
    val cats by vm.cats.collectAsState()
    val basics by vm.basics.collectAsState()
    val rial = LocalRial.current

    var showIncome by remember { mutableStateOf(false) }
    var showExpense by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<OtherIncome?>(null) }

    val expList = exps.map { it.e }
    val fund = Calc.fundBalance(settings?.startBalance ?: 0, pays, incomes, expList, basics)
    val unitMap = units.associate { it.id to it.number }

    val rows = remember(pays, incomes, expList, unitMap) {
        val list = mutableListOf<LedgerRow>()
        pays.forEach { p ->
            list.add(
                LedgerRow(
                    "پرداخت واحد " + (unitMap[p.unitId] ?: "؟"),
                    p.amount, p.epochDay, true
                )
            )
        }
        incomes.forEach { i -> list.add(LedgerRow(i.title, i.amount, i.epochDay, true)) }
        expList.forEach { e ->
            list.add(
                LedgerRow(
                    e.title, -e.amount, e.epochDay, false,
                    if (e.receiptNo.isNotBlank()) "قبض/رسید: " + Fmt.toFa(e.receiptNo) else ""
                )
            )
        }
        list.sortedByDescending { it.epoch }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                "صندوق ساختمان",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "تراکنش‌های صندوق: پرداخت واحدها و درآمدها (+) و هزینه‌ها و قبض‌ها (−) — قبض برق، آب و گاز را با دکمهٔ + پایین ثبت کنید",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "موجودی فعلی صندوق",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        Fmt.money(fund, rial),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "(مبلغ اولیه صندوق از تنظیمات قابل تغییر است)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            if (rows.isEmpty()) {
                EmptyState(Icons.Filled.Savings, "تراکنشی ثبت نشده است.")
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(rows) { r ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(r.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        Fmt.toFa(Jalali.formatJ(r.epoch)) +
                                                (if (r.receiptNo.isNotBlank()) " | " + r.receiptNo else ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!r.income && r.amount < 0) {
                                    // expense row: no delete here (handled in Expenses screen)
                                } else if (r.income) {
                                    val inc = incomes.firstOrNull { it.title == r.title && it.epochDay == r.epoch && it.amount == r.amount }
                                    if (inc != null) {
                                        IconButton(onClick = { deleting = inc }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "حذف درآمد", tint = Danger)
                                        }
                                    }
                                }
                                Text(
                                    (if (r.income) "+" else "") + Fmt.money(r.amount, rial),
                                    color = if (r.income) Success else Danger,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showExpense = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Filled.Add, contentDescription = "ثبت هزینه یا قبض", tint = Color.White)
        }
        OutlinedButton(
            onClick = { showIncome = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 92.dp)
        ) {
            Icon(Icons.Filled.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text("درآمد دیگر", style = MaterialTheme.typography.labelLarge)
        }
    }

    if (showExpense) {
        ExpenseDialog(
            initial = null,
            presetCatId = null,
            cats = cats,
            onDismiss = { showExpense = false },
            onSave = { e, uri, bank -> vm.addExpense(e, uri, bank); showExpense = false }
        )
    }
    if (showIncome) {
        IncomeDialog(onDismiss = { showIncome = false }, onSave = { vm.saveIncome(it); showIncome = false })
    }
    if (deleting != null) {
        ConfirmDialog(
            title = "حذف درآمد",
            text = "درآمد «" + deleting!!.title + "» حذف شود؟",
            onConfirm = { vm.deleteIncome(deleting!!.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun IncomeDialog(onDismiss: () -> Unit, onSave: (OtherIncome) -> Unit) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(Jalali.todayEpoch()) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("درآمد دیگر صندوق") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("عنوان (مثلا سود سپرده، فروش ضایعات)") },
                    modifier = Modifier.fillMaxWidth()
                )
                MoneyField("مبلغ", amount) { amount = it }
                JDateField("تاریخ", date) { date = it }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("توضیح") }, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && Fmt.parse(amount) > 0,
                onClick = {
                    onSave(
                        OtherIncome(
                            title = title.trim(),
                            amount = Fmt.parse(amount),
                            epochDay = date,
                            jDate = Jalali.formatJ(date),
                            note = note.trim()
                        )
                    )
                }
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
