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
import androidx.compose.material.icons.filled.Paid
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
import ir.solosmarket.chargeyar.data.Expense
import ir.solosmarket.chargeyar.data.ExpenseCategory
import ir.solosmarket.chargeyar.data.ExpenseWithCategory
import ir.solosmarket.chargeyar.data.Recurrence
import ir.solosmarket.chargeyar.data.SplitMethod
import ir.solosmarket.chargeyar.print.Receipts
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.CatColors
import ir.solosmarket.chargeyar.ui.CatDot
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.JDateField
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.ReceiptAttachRow
import ir.solosmarket.chargeyar.ui.ReceiptPick
import ir.solosmarket.chargeyar.ui.recurrenceLabel
import ir.solosmarket.chargeyar.ui.recurrences
import ir.solosmarket.chargeyar.ui.methodLabel
import ir.solosmarket.chargeyar.ui.splitMethods
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

@Composable
fun ExpensesScreen(vm: AppViewModel) {
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()
    val rial = LocalRial.current
    val ctx = LocalContext.current

    var filterIdx by remember { mutableStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ExpenseWithCategory?>(null) }
    var deleting by remember { mutableStateOf<ExpenseWithCategory?>(null) }

    val filterOptions = listOf("همه دسته‌ها") + cats.map { it.name }
    val filtered = if (filterIdx == 0) exps else exps.filter { it.e.categoryId == cats[filterIdx - 1].id }
    val filteredTotal = filtered.sumOf { it.e.amount }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                "هزینه‌های ساختمان",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "تعمیرات، نظافت، آب و برق، فضاسازی، بیمه و هر هزینه دیگر با رسید پیوست",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            LabeledDropdown(
                "فیلتر دسته",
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
                EmptyState(Icons.Filled.Paid, "هزینه‌ای ثبت نشده است. با دکمه + هزینه را با دسته مناسب ثبت کنید.")
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.e.id }) { wc ->
                        val e = wc.e
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CatDot(CatColors.of(wc.c?.colorIndex ?: 0))
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            e.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            (wc.c?.name ?: "دسته حذف‌شده") + " | " + Fmt.toFa(e.jDate) +
                                                    (if (e.recurrence == Recurrence.PERMANENT) " | دائمی" else "") +
                                                    (if (e.receiptNo.isNotBlank()) " | قبض/رسید: " + Fmt.toFa(e.receiptNo) else "") +
                                                    (if (e.description.isNotBlank()) " | " + e.description else ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        Fmt.money(e.amount, rial),
                                        color = Color(0xFFC0392B),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    val rel = e.receiptPath
                                    if (rel != null) {
                                        IconButton(onClick = { Receipts.open(ctx, rel) }) {
                                            Icon(Icons.Filled.Visibility, contentDescription = "مشاهده رسید")
                                        }
                                        IconButton(onClick = { Receipts.print(ctx, rel) }) {
                                            Icon(Icons.Filled.Print, contentDescription = "چاپ رسید")
                                        }
                                        IconButton(onClick = { Receipts.share(ctx, rel) }) {
                                            Icon(Icons.Filled.Share, contentDescription = "اشتراک رسید")
                                        }
                                    }
                                    TextButton(onClick = { editing = wc }) { Text("ویرایش") }
                                    IconButton(onClick = { deleting = wc }) {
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
            Icon(Icons.Filled.Add, contentDescription = "هزینه جدید", tint = Color.White)
        }
    }

    if (showAdd) {
        ExpenseDialog(
            initial = null,
            presetCatId = null,
            cats = cats,
            onDismiss = { showAdd = false },
            onSave = { e, uri, bank -> vm.addExpense(e, uri, bank); showAdd = false }
        )
    }
    if (editing != null) {
        ExpenseDialog(
            initial = editing,
            presetCatId = null,
            cats = cats,
            onDismiss = { editing = null },
            onSave = { e, uri, _ -> vm.updateExpense(e, uri); editing = null }
        )
    }
    if (deleting != null) {
        ConfirmDialog(
            title = "حذف هزینه",
            text = "هزینه «" + deleting!!.e.title + "» و رسید پیوست آن حذف می‌شود. مطمئن هستید؟",
            onConfirm = { vm.deleteExpense(deleting!!.e) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
fun ExpenseDialog(
    initial: ExpenseWithCategory?,
    presetCatId: Long?,
    cats: List<ExpenseCategory>,
    onDismiss: () -> Unit,
    onSave: (Expense, Uri?, Boolean) -> Unit
) {
    var pick by remember { mutableStateOf(ReceiptPick()) }
    val initCatId = initial?.c?.id ?: presetCatId ?: cats.firstOrNull()?.id ?: 0L
    var catIdx by remember { mutableStateOf(cats.indexOfFirst { it.id == initCatId }.coerceAtLeast(0)) }
    var title by remember { mutableStateOf(initial?.e?.title ?: "") }
    var amount by remember { mutableStateOf(if (initial != null && initial.e.amount > 0) initial.e.amount.toString() else "") }
    var date by remember { mutableStateOf(initial?.e?.epochDay ?: Jalali.todayEpoch()) }
    val mo = initial?.e?.methodOverride
    var methodIdx by remember { mutableStateOf(if (mo == null) 0 else splitMethods.indexOf(mo) + 1) }
    var receiptNo by remember { mutableStateOf(initial?.e?.receiptNo ?: "") }
    var recIdx by remember {
        mutableStateOf(recurrences.indexOf(initial?.e?.recurrence ?: Recurrence.ONCE).coerceAtLeast(0))
    }
    var bank by remember { mutableStateOf(false) }
    var desc by remember { mutableStateOf(initial?.e?.description ?: "") }

    val methodOptions = listOf("پیش‌فرض دسته") + splitMethods.take(3).map { methodLabel(it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "ثبت هزینه جدید" else "ویرایش هزینه") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LabeledDropdown(
                    "دسته هزینه *",
                    cats.map { it.name },
                    catIdx,
                    modifier = Modifier.fillMaxWidth()
                ) { catIdx = it }
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("عنوان هزینه *") }, modifier = Modifier.fillMaxWidth()
                )
                MoneyField("مبلغ", amount) { amount = it }
                JDateField("تاریخ", date) { date = it }
                OutlinedTextField(
                    value = receiptNo, onValueChange = { receiptNo = it },
                    label = { Text("شماره قبض / رسید (در صورت وجود)") },
                    modifier = Modifier.fillMaxWidth()
                )
                LabeledDropdown(
                    "روش تقسیم این هزینه (در دوره‌های شارژ)",
                    methodOptions,
                    methodIdx,
                    modifier = Modifier.fillMaxWidth()
                ) { methodIdx = it }
                LabeledDropdown(
                    "تکرار هزینه",
                    recurrences.map { recurrenceLabel(it) },
                    recIdx,
                    modifier = Modifier.fillMaxWidth()
                ) { recIdx = it }
                if (recurrences[recIdx] == Recurrence.PERMANENT) {
                    Text(
                        "هزینه دائمی هر ماه به‌صورت خودکار در تقویم و دوره‌ها ثبت می‌شود تا وقتی آن را تغییر دهید.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = desc, onValueChange = { desc = it },
                    label = { Text("توضیحات") }, modifier = Modifier.fillMaxWidth()
                )
                if (initial == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = bank, onCheckedChange = { bank = it })
                        Text(
                            "ثبت به‌عنوان برداشت از حساب بانکی ساختمان",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                ReceiptAttachRow(initialPath = initial?.e?.receiptPath, pick = pick) { pick = it }
            }
        },
        confirmButton = {
            Button(
                enabled = cats.isNotEmpty() && title.isNotBlank() && Fmt.parse(amount) > 0,
                onClick = {
                    onSave(
                        Expense(
                            id = initial?.e?.id ?: 0,
                            categoryId = cats[catIdx].id,
                            title = title.trim(),
                            amount = Fmt.parse(amount),
                            epochDay = date,
                            jDate = Jalali.formatJ(date),
                            description = desc.trim(),
                            methodOverride = if (methodIdx == 0) null else splitMethods[methodIdx - 1],
                            receiptPath = if (pick.remove) null
                                else pick.cameraRel ?: initial?.e?.receiptPath,
                            receiptNo = receiptNo.trim(),
                            createdAt = initial?.e?.createdAt ?: System.currentTimeMillis(),
                            recurrence = recurrences[recIdx],
                            refTemplateId = initial?.e?.refTemplateId ?: 0L
                        ),
                        pick.uri,
                        bank
                    )
                }
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
