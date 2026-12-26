package ir.solosmarket.chargeyar.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.solosmarket.chargeyar.data.InsurancePolicy
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.JDateField
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.SectionCard
import ir.solosmarket.chargeyar.util.Fmt

@Composable
fun InsuranceScreen(vm: AppViewModel) {
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()
    val insurance by vm.insurance.collectAsState()
    val rial = LocalRial.current

    val insCat = cats.firstOrNull { it.builtin && it.name == "بیمه" }
    val insExps = if (insCat == null) emptyList() else exps.filter { it.e.categoryId == insCat.id }
    val insTotal = insExps.sumOf { it.e.amount }
    var showAdd by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(
            "بیمه ساختمان",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            "اطلاعات بیمه‌نامه و هزینه‌های مرتبط با بیمه",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        PolicyCard(insurance ?: InsurancePolicy(id = 1), onSave = { vm.saveInsurance(it) })

        Spacer(Modifier.height(14.dp))
        SectionCard("هزینه‌های بیمه — جمع: " + Fmt.money(insTotal, rial)) {
            if (insExps.isEmpty()) {
                Text(
                    "هنوز هزینه بیمه‌ای ثبت نشده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(insExps, key = { it.e.id }) { wc ->
                        Row(Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(wc.e.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    Fmt.toFa(wc.e.jDate) + (if (wc.e.description.isNotBlank()) " | " + wc.e.description else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                Fmt.money(wc.e.amount, rial),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("ثبت هزینه بیمه")
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showAdd) {
        ExpenseDialog(
            initial = null,
            presetCatId = insCat?.id,
            cats = cats,
            onDismiss = { showAdd = false },
            onSave = { e, uri, bank -> vm.addExpense(e, uri, bank); showAdd = false }
        )
    }
}

@Composable
private fun PolicyCard(p: InsurancePolicy, onSave: (InsurancePolicy) -> Unit) {
    var company by remember(p.id) { mutableStateOf(p.company) }
    var policyNo by remember(p.id) { mutableStateOf(p.policyNo) }
    var fromJ by remember(p.id) { mutableStateOf(p.fromJ) }
    var toJ by remember(p.id) { mutableStateOf(p.toJ) }
    var premium by remember(p.id) { mutableStateOf(if (p.premium > 0) p.premium.toString() else "") }
    var note by remember(p.id) { mutableStateOf(p.note) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(0.dp).padding(start = 8.dp))
                Text(
                    "مشخصات بیمه‌نامه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            OutlinedTextField(
                value = company, onValueChange = { company = it },
                label = { Text("شرکت بیمه") }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = policyNo, onValueChange = { policyNo = it },
                label = { Text("شماره بیمه‌نامه") }, modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                JDateField(
                    "از تاریخ", if (fromJ.isBlank()) ir.solosmarket.chargeyar.util.Jalali.todayEpoch()
                    else jToEpoch(fromJ), Modifier.weight(1f)
                ) {
                    fromJ = ir.solosmarket.chargeyar.util.Jalali.formatJ(it)
                }
                JDateField(
                    "تا تاریخ", if (toJ.isBlank()) ir.solosmarket.chargeyar.util.Jalali.todayEpoch()
                    else jToEpoch(toJ), Modifier.weight(1f)
                ) {
                    toJ = ir.solosmarket.chargeyar.util.Jalali.formatJ(it)
                }
            }
            MoneyField("مبلغ حق بیمه", premium) { premium = it }
            OutlinedTextField(
                value = note, onValueChange = { note = it },
                label = { Text("یادداشت") }, modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = {
                onSave(
                    InsurancePolicy(
                        id = 1,
                        company = company.trim(),
                        policyNo = policyNo.trim(),
                        fromJ = fromJ,
                        toJ = toJ,
                        premium = Fmt.parse(premium),
                        note = note.trim()
                    )
                )
            }, modifier = Modifier.fillMaxWidth()) { Text("ذخیره مشخصات بیمه‌نامه") }
        }
    }
}

private fun jToEpoch(j: String): Long {
    val parts = j.split("/")
    if (parts.size != 3) return ir.solosmarket.chargeyar.util.Jalali.todayEpoch()
    val y = parts[0].trim().toIntOrNull() ?: return ir.solosmarket.chargeyar.util.Jalali.todayEpoch()
    val m = parts[1].trim().toIntOrNull() ?: return ir.solosmarket.chargeyar.util.Jalali.todayEpoch()
    val d = parts[2].trim().toIntOrNull() ?: return ir.solosmarket.chargeyar.util.Jalali.todayEpoch()
    return ir.solosmarket.chargeyar.util.Jalali.epochFromJalali(y, m, d)
}
