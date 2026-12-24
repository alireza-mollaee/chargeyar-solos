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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import ir.solosmarket.chargeyar.data.CatCfg
import ir.solosmarket.chargeyar.data.ChargePeriod
import ir.solosmarket.chargeyar.data.PeriodCfg
import ir.solosmarket.chargeyar.logic.Split
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.CollectProgress
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.JDateField
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.ScreenHeader
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

@Composable
fun ChargesScreen(vm: AppViewModel, nav: NavController) {
    val periods by vm.periods.collectAsState()
    val units by vm.units.collectAsState()
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()
    val pays by vm.payments.collectAsState()
    val rial = LocalRial.current

    var showNew by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ChargePeriod?>(null) }
    val expList = exps.map { it.e }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            ScreenHeader("دوره‌های شارژ", "محاسبه شارژ هر ماه به روش نفراتی، واحدی، متراژی یا ترکیبی")
            if (periods.isEmpty()) {
                EmptyState(
                    Icons.Filled.ReceiptLong,
                    "دوره‌ای ساخته نشده است. با دکمه + یک دوره ماهانه بسازید؛ سهم هر واحد از هزینه‌های آن بازه به‌صورت خودکار محاسبه می‌شود."
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(periods, key = { it.id }) { p ->
                        val lines = Split.computePeriod(p, PeriodCfg.fromJson(p.configJson), units, expList, cats)
                        val due = lines.sumOf { it.total }
                        val paid = pays.filter { it.epochDay >= p.fromEpoch && it.epochDay <= p.toEpoch }.sumOf { it.amount }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            p.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "از " + Fmt.toFa(p.fromJ) + " تا " + Fmt.toFa(p.toJ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { deleting = p }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = Danger)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "جمع شارژ: " + Fmt.money(due, rial) + " | وصول‌شده: " + Fmt.money(paid, rial) +
                                            " | مانده: " + Fmt.money((due - paid).coerceAtLeast(0), rial),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(Modifier.height(8.dp))
                                CollectProgress(paid, due)
                                Spacer(Modifier.height(6.dp))
                                TextButton(onClick = { nav.navigate("charge/" + p.id) }) {
                                    Text("جزئیات و وضعیت واحدها")
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNew = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Filled.Add, contentDescription = "دوره جدید", tint = androidx.compose.ui.graphics.Color.White)
        }
    }

    if (showNew) {
        NewPeriodDialog(
            onDismiss = { showNew = false },
            onCreate = { title, from, to ->
                val cfg = PeriodCfg(cats.map { CatCfg(it.id, true, it.method, SplitMethodDefault, 50) })
                vm.savePeriod(
                    ChargePeriod(
                        title = title,
                        fromEpoch = from,
                        toEpoch = to,
                        fromJ = Jalali.formatJ(from),
                        toJ = Jalali.formatJ(to),
                        configJson = cfg.toJson(),
                        createdAt = System.currentTimeMillis()
                    )
                )
                showNew = false
            }
        )
    }
    if (deleting != null) {
        ConfirmDialog(
            title = "حذف دوره",
            text = "دوره «" + deleting!!.title + "» حذف می‌شود؛ هزینه‌ها و پرداخت‌ها حفظ می‌شوند. مطمئن هستید؟",
            onConfirm = { vm.deletePeriod(deleting!!.id) },
            onDismiss = { deleting = null }
        )
    }
}

private val SplitMethodDefault = ir.solosmarket.chargeyar.data.SplitMethod.UNIT

@Composable
private fun NewPeriodDialog(onDismiss: () -> Unit, onCreate: (String, Long, Long) -> Unit) {
    val tj = Jalali.fromEpoch(Jalali.todayEpoch())
    var title by remember { mutableStateOf("ماه " + Jalali.monthNames[tj[1] - 1] + " " + tj[0]) }
    var from by remember { mutableStateOf(Jalali.startOfMonthEpoch(tj[0], tj[1])) }
    var to by remember { mutableStateOf(Jalali.endOfMonthEpoch(tj[0], tj[1])) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("دوره شارژ جدید") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("عنوان دوره *") }, modifier = Modifier.fillMaxWidth()
                )
                JDateField("از تاریخ", from) { from = it }
                JDateField("تا تاریخ", to) { to = it }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && to >= from,
                onClick = { onCreate(title.trim(), from, to) }
            ) { Text("ایجاد") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
