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
import androidx.compose.material.icons.filled.Edit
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
import ir.solosmarket.chargeyar.data.BankAccount
import ir.solosmarket.chargeyar.data.BankTx
import ir.solosmarket.chargeyar.data.BankTxKind
import ir.solosmarket.chargeyar.data.BankTxSource
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.JDateField
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.StatusChip
import ir.solosmarket.chargeyar.ui.Success
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

fun bankSourceLabel(s: BankTxSource): String = when (s) {
    BankTxSource.MANUAL -> "دستی"
    BankTxSource.PAYMENT -> "پرداخت واحد"
    BankTxSource.EXPENSE -> "هزینه/قبض"
    BankTxSource.INCOME -> "درآمد"
}

fun bankKindLabel(k: BankTxKind): String = when (k) {
    BankTxKind.DEPOSIT -> "واریز"
    BankTxKind.WITHDRAW -> "برداشت"
}

@Composable
fun BankScreen(vm: AppViewModel) {
    val account by vm.bankAccount.collectAsState()
    val txs by vm.bankTxs.collectAsState()
    val rial = LocalRial.current

    var editingAccount by remember { mutableStateOf(false) }
    var showTx by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<BankTx?>(null) }

    val acc = account ?: BankAccount(id = 1)
    val configured = acc.bankName.isNotBlank()
    val deposits = txs.filter { it.kind == BankTxKind.DEPOSIT }.sumOf { it.amount }
    val withdraws = txs.filter { it.kind == BankTxKind.WITHDRAW }.sumOf { it.amount }
    val balance = acc.startBalance + deposits - withdraws

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                "حساب بانکی ساختمان",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "مشخصات حساب و گردش کامل آن (واریز و برداشت)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            if (!configured || editingAccount) {
                AccountForm(
                    initial = acc,
                    onCancel = { editingAccount = false },
                    onSave = {
                        vm.saveBankAccount(it)
                        editingAccount = false
                    }
                )
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "بانک " + acc.bankName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            "موجودی حساب: " + Fmt.money(balance, rial),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        if (acc.accountNo.isNotBlank()) Text(
                            "شماره حساب: " + Fmt.toFa(acc.accountNo),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        if (acc.cardNo.isNotBlank()) Text(
                            "شماره کارت: " + Fmt.toFa(acc.cardNo),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        if (acc.sheba.isNotBlank()) Text(
                            "شبا: IR " + Fmt.toFa(acc.sheba),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        if (acc.holder.isNotBlank()) Text(
                            "صاحب حساب: " + acc.holder,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { editingAccount = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.width(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ویرایش مشخصات حساب")
                    }
                }
                Spacer(Modifier.height(4.dp))

                Text(
                    "گردش حساب",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                if (txs.isEmpty()) {
                    EmptyState(Icons.Filled.Add, "گردشی ثبت نشده است؛ با دکمهٔ + واریز/برداشت دستی ثبت کنید و در ثبت پرداخت‌ها و هزینه‌ها گزینهٔ حساب بانکی را فعال کنید.")
                } else {
                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(txs, key = { it.id }) { t ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            t.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            Fmt.toFa(t.jDate) + " | " + bankSourceLabel(t.source) +
                                                    (if (t.note.isNotBlank()) " | " + t.note else ""),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusChip(bankKindLabel(t.kind), if (t.kind == BankTxKind.DEPOSIT) Success else Danger)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        (if (t.kind == BankTxKind.DEPOSIT) "+" else "−") + Fmt.money(t.amount, rial),
                                        color = if (t.kind == BankTxKind.DEPOSIT) Success else Danger,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(onClick = { deleting = t }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = Danger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (configured && !editingAccount) {
            FloatingActionButton(
                onClick = { showTx = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "گردش جدید", tint = Color.White)
            }
        }
    }

    if (showTx) {
        BankTxDialog(onDismiss = { showTx = false }, onSave = { vm.saveBankTx(it); showTx = false })
    }
    if (deleting != null) {
        ConfirmDialog(
            title = "حذف گردش",
            text = "گردش «" + deleting!!.title + "» حذف شود؟ (اگر این گردش به‌صورت خودکار از پرداخت/هزینه ساخته شده، با حذف آن تراکنش اصلی باقی می‌ماند)",
            onConfirm = { vm.deleteBankTx(deleting!!.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun AccountForm(
    initial: BankAccount,
    onCancel: () -> Unit,
    onSave: (BankAccount) -> Unit
) {
    var bankName by remember { mutableStateOf(initial.bankName) }
    var branch by remember { mutableStateOf(initial.branch) }
    var accountNo by remember { mutableStateOf(initial.accountNo) }
    var cardNo by remember { mutableStateOf(initial.cardNo) }
    var sheba by remember { mutableStateOf(initial.sheba) }
    var holder by remember { mutableStateOf(initial.holder) }
    var startBalance by remember { mutableStateOf(if (initial.startBalance > 0) initial.startBalance.toString() else "") }
    var note by remember { mutableStateOf(initial.note) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "مشخصات حساب",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedTextField(
                value = bankName, onValueChange = { bankName = it },
                label = { Text("نام بانک *") }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = branch, onValueChange = { branch = it },
                label = { Text("شعبه") }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = accountNo, onValueChange = { accountNo = it },
                label = { Text("شماره حساب") }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = cardNo, onValueChange = { cardNo = it },
                label = { Text("شماره کارت") }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = sheba, onValueChange = { sheba = it },
                label = { Text("شماره شبا (بدون IR)") }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = holder, onValueChange = { holder = it },
                label = { Text("صاحب حساب") }, modifier = Modifier.fillMaxWidth()
            )
            MoneyField("موجودی اولیه حساب", startBalance) { startBalance = it }
            OutlinedTextField(
                value = note, onValueChange = { note = it },
                label = { Text("توضیح") }, modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = bankName.isNotBlank(),
                    onClick = {
                        onSave(
                            BankAccount(
                                id = 1,
                                bankName = bankName.trim(),
                                branch = branch.trim(),
                                accountNo = accountNo.trim(),
                                cardNo = cardNo.trim(),
                                sheba = sheba.trim(),
                                holder = holder.trim(),
                                startBalance = Fmt.parse(startBalance),
                                note = note.trim()
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("ذخیره حساب") }
                if (initial.bankName.isNotBlank()) {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                        Text("انصراف")
                    }
                }
            }
        }
    }
}

@Composable
private fun BankTxDialog(onDismiss: () -> Unit, onSave: (BankTx) -> Unit) {
    var kindIdx by remember { mutableStateOf(0) }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(Jalali.todayEpoch()) }
    var note by remember { mutableStateOf("") }
    val kinds = listOf(BankTxKind.DEPOSIT, BankTxKind.WITHDRAW)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("گردش دستی حساب بانکی") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LabeledDropdown(
                    "نوع گردش",
                    listOf("واریز به حساب", "برداشت از حساب"),
                    kindIdx,
                    modifier = Modifier.fillMaxWidth()
                ) { kindIdx = it }
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("عنوان *") }, modifier = Modifier.fillMaxWidth()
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
                        BankTx(
                            epochDay = date,
                            jDate = Jalali.formatJ(date),
                            kind = kinds[kindIdx],
                            source = BankTxSource.MANUAL,
                            refId = 0,
                            title = title.trim(),
                            amount = Fmt.parse(amount),
                            note = note.trim(),
                            createdAt = System.currentTimeMillis()
                        )
                    )
                }
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
