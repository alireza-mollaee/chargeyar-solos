package ir.solosmarket.chargeyar.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.solosmarket.chargeyar.data.BasicExpense
import ir.solosmarket.chargeyar.data.Recurrence
import ir.solosmarket.chargeyar.logic.Calc
import ir.solosmarket.chargeyar.print.Receipts
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.JDateField
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.ReceiptAttachRow
import ir.solosmarket.chargeyar.ui.ReceiptPick
import ir.solosmarket.chargeyar.ui.Success
import ir.solosmarket.chargeyar.ui.recurrenceLabel
import ir.solosmarket.chargeyar.ui.recurrences
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

/**
 * «هزینه‌های اساسی» — هزینه‌هایی خارج از شارژ و قبض واحدها (خواسته ۶).
 * این هزینه‌ها فقط موجودی صندوق را کم می‌کنند و به بدهی واحدها ربطی ندارند.
 */
@Composable
fun BasicExpensesScreen(vm: AppViewModel) {
    val basics by vm.basics.collectAsState()
    val pays by vm.payments.collectAsState()
    val incomes by vm.incomes.collectAsState()
    val exps by vm.expenses.collectAsState()
    val settings by vm.settings.collectAsState()
    val rial = LocalRial.current
    val ctx = LocalContext.current

    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BasicExpense?>(null) }
    var deleting by remember { mutableStateOf<BasicExpense?>(null) }
    var paying by remember { mutableStateOf<BasicExpense?>(null) }

    val total = basics.sumOf { it.amount }
    val expList = exps.map { it.e }
    val fund = Calc.fundBalance(settings?.startBalance ?: 0, pays, incomes, expList, basics)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                "هزینه‌های اساسی",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "هزینه‌های پایه ساختمان که خارج از شارژ و قبض واحدهاست؛ از صندوق پرداخت می‌شود",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "جمع هزینه‌های اساسی ثبت‌شده",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        Fmt.money(total, rial),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "موجودی صندوق پس از همه هزینه‌ها: " + Fmt.money(fund, rial),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            if (basics.isEmpty()) {
                EmptyState(
                    Icons.Filled.Handyman,
                    "هزینه اساسی ثبت نشده است. مثلا حق‌الزحمه مدیریت ثابت، قرارداد نگهبانی یا هر هزینه پایه دیگر را با دکمه + ثبت کنید."
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(basics, key = { it.id }) { b ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            b.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            Fmt.toFa(b.jDate) +
                                                    (if (b.recurrence == Recurrence.PERMANENT) " | دائمی" else "") +
                                                    (if (b.receiptNo.isNotBlank()) " | سند: " + Fmt.toFa(b.receiptNo) else "") +
                                                    (if (b.note.isNotBlank()) " | " + b.note else ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            if (b.paid) "پرداخت‌شده" +
                                                    (if (b.fishNo.isNotBlank()) " | فیش: " + Fmt.toFa(b.fishNo) else "") +
                                                    (if (b.paidJ.isNotBlank()) " | " + Fmt.toFa(b.paidJ) else "")
                                            else "در انتظار پرداخت",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (b.paid) Success else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        Fmt.money(b.amount, rial),
                                        color = Color(0xFFC0392B),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { paying = b }) {
                                        Text(if (b.paid) "وضعیت پرداخت" else "پرداخت شد")
                                    }
                                    val rel = b.receiptPath
                                    if (rel != null) {
                                        IconButton(onClick = { Receipts.open(ctx, rel) }) {
                                            Icon(Icons.Filled.Visibility, contentDescription = "مشاهده رسید")
                                        }
                                        IconButton(onClick = { Receipts.share(ctx, rel) }) {
                                            Icon(Icons.Filled.Share, contentDescription = "اشتراک رسید")
                                        }
                                    }
                                    TextButton(onClick = { editing = b }) { Text("ویرایش") }
                                    IconButton(onClick = { deleting = b }) {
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
            Icon(Icons.Filled.Add, contentDescription = "هزینه اساسی جدید", tint = Color.White)
        }
    }

    if (showAdd) {
        BasicExpenseDialog(
            initial = null,
            onDismiss = { showAdd = false },
            onSave = { b, uri -> vm.saveBasic(b, uri); showAdd = false }
        )
    }
    if (editing != null) {
        BasicExpenseDialog(
            initial = editing,
            onDismiss = { editing = null },
            onSave = { b, uri -> vm.updateBasic(b, uri); editing = null }
        )
    }
    if (paying != null) {
        BasicPaidDialog(
            b = paying!!,
            onDismiss = { paying = null },
            onSave = { x, uri -> vm.markBasicPaid(x, uri); paying = null },
            onUnpay = { vm.unmarkBasicPaid(paying!!); paying = null }
        )
    }
    if (deleting != null) {
        ConfirmDialog(
            title = "حذف هزینه اساسی",
            text = "هزینه «" + deleting!!.title + "» حذف شود؟",
            onConfirm = { vm.deleteBasic(deleting!!) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun BasicExpenseDialog(
    initial: BasicExpense?,
    onDismiss: () -> Unit,
    onSave: (BasicExpense, Uri?) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var amount by remember { mutableStateOf(if (initial != null && initial.amount > 0) initial.amount.toString() else "") }
    var date by remember { mutableStateOf(initial?.epochDay ?: Jalali.todayEpoch()) }
    var receiptNo by remember { mutableStateOf(initial?.receiptNo ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var recIdx by remember {
        mutableStateOf(recurrences.indexOf(initial?.recurrence ?: Recurrence.ONCE).coerceAtLeast(0))
    }
    var pick by remember { mutableStateOf(ReceiptPick()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "ثبت هزینه اساسی" else "ویرایش هزینه اساسی") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("عنوان *") },
                    modifier = Modifier.fillMaxWidth()
                )
                MoneyField("مبلغ", amount) { amount = it }
                JDateField("تاریخ", date) { date = it }
                OutlinedTextField(
                    value = receiptNo, onValueChange = { receiptNo = it },
                    label = { Text("شماره سند / قرارداد (در صورت وجود)") },
                    modifier = Modifier.fillMaxWidth()
                )
                LabeledDropdown(
                    "تکرار هزینه",
                    recurrences.map { recurrenceLabel(it) },
                    recIdx,
                    modifier = Modifier.fillMaxWidth()
                ) { recIdx = it }
                if (recurrences[recIdx] == Recurrence.PERMANENT) {
                    Text(
                        "هزینه دائمی هر ماه به‌صورت خودکار ساخته می‌شود تا وقتی آن را تغییر دهید.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("توضیح") }, modifier = Modifier.fillMaxWidth()
                )
                ReceiptAttachRow(initialPath = initial?.receiptPath, pick = pick) { pick = it }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && Fmt.parse(amount) > 0,
                onClick = {
                    onSave(
                        BasicExpense(
                            id = initial?.id ?: 0,
                            title = title.trim(),
                            amount = Fmt.parse(amount),
                            epochDay = date,
                            jDate = Jalali.formatJ(date),
                            note = note.trim(),
                            receiptPath = if (pick.remove) null
                                else pick.cameraRel ?: initial?.receiptPath,
                            receiptNo = receiptNo.trim(),
                            recurrence = recurrences[recIdx],
                            refTemplateId = initial?.refTemplateId ?: 0L,
                            createdAt = initial?.createdAt ?: System.currentTimeMillis()
                        ),
                        pick.uri
                    )
                }
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** ثبت پرداخت هزینه اساسی به دریافت‌کننده با فیش و تصویر */
@Composable
private fun BasicPaidDialog(
    b: BasicExpense,
    onDismiss: () -> Unit,
    onSave: (BasicExpense, Uri?) -> Unit,
    onUnpay: () -> Unit
) {
    var date by remember { mutableStateOf(if (b.paidEpoch > 0) b.paidEpoch else Jalali.todayEpoch()) }
    var fishNo by remember { mutableStateOf(b.fishNo) }
    var pick by remember { mutableStateOf(ReceiptPick()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت پرداخت «" + b.title + "»") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "مبلغ: " + Fmt.money(b.amount, LocalRial.current),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                JDateField("تاریخ پرداخت", date) { date = it }
                OutlinedTextField(
                    value = fishNo, onValueChange = { fishNo = it },
                    label = { Text("شماره فیش پرداخت") },
                    modifier = Modifier.fillMaxWidth()
                )
                ReceiptAttachRow(initialPath = b.receiptPath, pick = pick) { pick = it }
            }
        },
        confirmButton = {
            Button(onClick = {
                val newRel = if (pick.remove) null
                else pick.cameraRel ?: b.receiptPath
                onSave(
                    b.copy(
                        paid = true,
                        paidEpoch = date,
                        paidJ = Jalali.formatJ(date),
                        fishNo = fishNo.trim(),
                        receiptPath = newRel
                    ),
                    pick.uri
                )
            }) { Text("ثبت پرداخت") }
        },
        dismissButton = {
            Row {
                if (b.paid) {
                    TextButton(onClick = onUnpay) { Text("لغو وضعیت پرداخت", color = Color(0xFFC0392B)) }
                }
                TextButton(onClick = onDismiss) { Text("انصراف") }
            }
        }
    )
}
