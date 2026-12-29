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
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.solosmarket.chargeyar.data.Payment
import ir.solosmarket.chargeyar.data.PayMethod
import ir.solosmarket.chargeyar.data.PayPurpose
import ir.solosmarket.chargeyar.data.purposeList
import ir.solosmarket.chargeyar.print.Receipts
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.JDateField
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.PayPurposeSelector
import ir.solosmarket.chargeyar.ui.ReceiptAttachRow
import ir.solosmarket.chargeyar.ui.ReceiptPick
import ir.solosmarket.chargeyar.ui.StatusChip
import ir.solosmarket.chargeyar.ui.Success
import ir.solosmarket.chargeyar.ui.purposeSummary
import ir.solosmarket.chargeyar.ui.payMethodLabel
import ir.solosmarket.chargeyar.ui.payMethods
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

@Composable
fun PaymentsScreen(vm: AppViewModel) {
    val units by vm.units.collectAsState()
    val pays by vm.payments.collectAsState()
    val rial = LocalRial.current
    val ctx = LocalContext.current

    var filterIdx by remember { mutableStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Payment?>(null) }
    var deleting by remember { mutableStateOf<Payment?>(null) }

    val unitOptions = units.map { "واحد " + Fmt.toFa(it.number) }
    val filterOptions = listOf("همه واحدها") + unitOptions
    val filtered = if (filterIdx == 0) pays else pays.filter { it.unitId == units[filterIdx - 1].id }
    val filteredTotal = filtered.sumOf { it.amount }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                "پرداخت‌های واحدها",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "ثبت شارژ پرداختی هر واحد و مشاهده تاریخچه",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            LabeledDropdown(
                "فیلتر واحد",
                filterOptions,
                filterIdx,
                modifier = Modifier.fillMaxWidth()
            ) { filterIdx = it }
            Spacer(Modifier.height(8.dp))
            Text(
                "جمع نمایش‌داده‌شده: " + Fmt.money(filteredTotal, rial),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                EmptyState(Icons.Filled.Payments, "پرداختی ثبت نشده است. با دکمه + پرداخت یک واحد را ثبت کنید.")
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.id }) { p ->
                        val u = units.firstOrNull { it.id == p.unitId }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "پرداخت واحد " + Fmt.toFa(u?.number ?: "؟"),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            Fmt.toFa(p.jDate) + " | " + payMethodLabel(p.method) +
                                                    (if (p.receiptNo.isNotBlank()) " | رسید: " + Fmt.toFa(p.receiptNo) else "") +
                                                    (if (p.note.isNotBlank()) " | " + p.note else ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        // هدف پرداخت: مشخص می‌کند این پول برای جمع کردن چه چیزی بوده (خواسته ⑦)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            p.purposeList().forEach { pp ->
                                                StatusChip(
                                                    purposeSummary(listOf(pp)),
                                                    when (pp) {
                                                        PayPurpose.CHARGE -> MaterialTheme.colorScheme.primary
                                                        PayPurpose.BILLS -> Color(0xFF2980B9)
                                                        PayPurpose.BASIC -> Color(0xFF8E44AD)
                                                        PayPurpose.CATEGORY -> Color(0xFFD35400)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        Fmt.money(p.amount, rial),
                                        color = Success,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (p.receiptPath != null) {
                                        IconButton(onClick = { Receipts.open(ctx, p.receiptPath!!) }) {
                                            Icon(Icons.Filled.Visibility, contentDescription = "مشاهده تصویر رسید")
                                        }
                                        IconButton(onClick = { Receipts.print(ctx, p.receiptPath!!) }) {
                                            Icon(Icons.Filled.Print, contentDescription = "چاپ تصویر رسید")
                                        }
                                        IconButton(onClick = { Receipts.share(ctx, p.receiptPath!!) }) {
                                            Icon(Icons.Filled.Share, contentDescription = "اشتراک تصویر رسید")
                                        }
                                    }
                                    TextButton(onClick = { editing = p }) { Text("ویرایش") }
                                    IconButton(onClick = { deleting = p }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = Color(0xFFC0392B))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Filled.Add, contentDescription = "پرداخت جدید", tint = Color.White)
        }
    }

    if (showAdd) {
        PaymentDialog(
            initial = null,
            presetUnitId = if (filterIdx > 0) units[filterIdx - 1].id else null,
            units = units,
            onDismiss = { showAdd = false },
            onSave = { p, bank, pick -> vm.savePayment(p, bank, pick); showAdd = false }
        )
    }
    if (editing != null) {
        PaymentDialog(
            initial = editing,
            presetUnitId = null,
            units = units,
            onDismiss = { editing = null },
            onSave = { p, _, pick -> vm.savePayment(p, receipt = pick); editing = null }
        )
    }
    if (deleting != null) {
        ConfirmDialog(
            title = "حذف پرداخت",
            text = "این پرداخت و تصویر رسید پیوست آن حذف شود؟",
            onConfirm = { vm.deletePayment(deleting!!) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun PaymentDialog(
    initial: Payment?,
    presetUnitId: Long?,
    units: List<ir.solosmarket.chargeyar.data.UnitEntity>,
    onDismiss: () -> Unit,
    onSave: (Payment, Boolean, ReceiptPick) -> Unit
) {
    val initUnitId = initial?.unitId ?: presetUnitId ?: units.firstOrNull()?.id ?: 0L
    var unitIdx by remember { mutableStateOf(units.indexOfFirst { it.id == initUnitId }.coerceAtLeast(0)) }
    var amount by remember { mutableStateOf(if (initial != null && initial.amount > 0) initial.amount.toString() else "") }
    var date by remember { mutableStateOf(initial?.epochDay ?: Jalali.todayEpoch()) }
    val mo = initial?.method
    var methodIdx by remember {
        mutableStateOf(
            if (initial == null) 0 else payMethods.indexOf(mo).coerceAtLeast(0)
        )
    }
    var receiptNo by remember { mutableStateOf(initial?.receiptNo ?: "") }
    var purposes by remember {
        mutableStateOf(
            if (initial != null && initial.purpose.isNotBlank()) initial.purposeList().toSet()
            else setOf(PayPurpose.CHARGE)
        )
    }
    var bank by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var pick by remember { mutableStateOf(ReceiptPick()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "ثبت پرداخت" else "ویرایش پرداخت") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LabeledDropdown(
                    "واحد *",
                    units.map { "واحد " + Fmt.toFa(it.number) },
                    unitIdx,
                    modifier = Modifier.fillMaxWidth()
                ) { unitIdx = it }
                MoneyField("مبلغ پرداخت", amount) { amount = it }
                JDateField("تاریخ پرداخت", date) { date = it }
                Text(
                    "برای ثبت پرداخت ماه‌های گذشته، تاریخ را به روز مورد نظر تغییر دهید.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LabeledDropdown(
                    "روش پرداخت",
                    payMethods.map { payMethodLabel(it) },
                    methodIdx,
                    modifier = Modifier.fillMaxWidth()
                ) { methodIdx = it }
                PayPurposeSelector(selected = purposes) { purposes = it }
                OutlinedTextField(
                    value = receiptNo, onValueChange = { receiptNo = it },
                    label = { Text("شماره رسید پرداخت (در صورت وجود)") },
                    modifier = Modifier.fillMaxWidth()
                )
                ReceiptAttachRow(initialPath = initial?.receiptPath, pick = pick) { pick = it }
                if (initial == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = bank, onCheckedChange = { bank = it })
                        Text(
                            "ثبت به‌عنوان واریز در حساب بانکی ساختمان",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("توضیح") }, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = units.isNotEmpty() && Fmt.parse(amount) > 0,
                onClick = {
                    val p = Payment(
                        id = initial?.id ?: 0,
                        unitId = units[unitIdx].id,
                        amount = Fmt.parse(amount),
                        epochDay = date,
                        jDate = Jalali.formatJ(date),
                        method = payMethods[methodIdx],
                        receiptNo = receiptNo.trim(),
                        note = note.trim(),
                        createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                        receiptPath = initial?.receiptPath,
                        purpose = purposes.joinToString(",") { it.name }
                    )
                    onSave(p, if (initial == null) bank else false, pick)
                }
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
