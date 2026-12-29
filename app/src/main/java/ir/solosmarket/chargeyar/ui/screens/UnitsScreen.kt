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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Payments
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ir.solosmarket.chargeyar.data.OccupantType
import ir.solosmarket.chargeyar.data.occupantLabel
import ir.solosmarket.chargeyar.data.PayMethod
import ir.solosmarket.chargeyar.data.PayPurpose
import ir.solosmarket.chargeyar.data.Payment
import ir.solosmarket.chargeyar.data.UnitEntity
import ir.solosmarket.chargeyar.logic.Split
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.ContactsPickerButton
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.JDateField
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.PayPurposeSelector
import ir.solosmarket.chargeyar.ui.ReceiptAttachRow
import ir.solosmarket.chargeyar.ui.ReceiptPick
import ir.solosmarket.chargeyar.ui.ScreenHeader
import ir.solosmarket.chargeyar.ui.StatusChip
import ir.solosmarket.chargeyar.ui.Success
import ir.solosmarket.chargeyar.ui.payMethodLabel
import ir.solosmarket.chargeyar.ui.payMethods
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

@Composable
fun UnitsScreen(vm: AppViewModel) {
    val units by vm.units.collectAsState()
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()
    val pays by vm.payments.collectAsState()
    val periods by vm.periods.collectAsState()
    val settings by vm.settings.collectAsState()
    val fixedHist by vm.fixedList.collectAsState()
    val rial = LocalRial.current

    var editing by remember { mutableStateOf<UnitEntity?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<UnitEntity?>(null) }
    var paying by remember { mutableStateOf<UnitEntity?>(null) }

    val debtDetail = Split.overallDebtDetailed(
        periods, units, exps.map { it.e }, cats, pays,
        settings?.fixedChargeOn ?: false, fixedHist
    )
    val debt = debtDetail.mapValues { it.value.balance }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            ScreenHeader("واحدها", "اطلاعات واحدها: متراژ، نفرات، مالک و وضعیت بدهی")
            if (units.isEmpty()) {
                EmptyState(Icons.Filled.Home, "هنوز واحدی ثبت نشده است. با دکمه + اولین واحد را اضافه کنید.")
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(units, key = { it.id }) { u ->
                        val d = debt[u.id] ?: 0L
                        val dd = debtDetail[u.id]
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .size(40.dp)
                                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                    ) {
                                        Text(
                                            Fmt.toFa(u.number),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "واحد " + Fmt.toFa(u.number) +
                                                    (if (u.floor.isNotBlank()) " — طبقه " + Fmt.toFa(u.floor) else ""),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            (if (u.occupantType == OccupantType.TENANT) "ساکن: " + u.occupantLabel() + " | " else
                                                (if (u.ownerName.isNotBlank()) "مالک: " + u.ownerName + " | " else "")) +
                                                    "متراژ: " + Fmt.toFa(Fmt.num(u.area.toLong())) +
                                                    " | نفرات: " + Fmt.toFa(u.residents.toString()),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (u.occupantType == OccupantType.TENANT && u.ownerPhone.isNotBlank()) {
                                            Text(
                                                "تلفن مالک: " + Fmt.toFa(u.ownerPhone),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (d > 0) {
                                        StatusChip("بدهکار: " + Fmt.money(d, rial), Danger)
                                    } else if (d < 0) {
                                        StatusChip("بستانکار: " + Fmt.money(-d, rial), Success)
                                    } else {
                                        StatusChip("تسویه", MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                // تفکیک شفاف بدهی: مدیر دقیقاً می‌بیند سهم، بدهی قبلی و پرداخت‌ها چه بوده است
                                if (dd != null && (dd.due > 0 || dd.paid > 0 || dd.initial > 0)) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "سهم شارژ: " + Fmt.money(dd.due, rial) +
                                                (if (dd.initial != 0L) " | بدهی قبلی: " + Fmt.money(dd.initial, rial) else "") +
                                                " | پرداخت‌ها: " + Fmt.money(dd.paid, rial),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (settings?.fixedChargeOn == true && fixedHist.isNotEmpty()) {
                                        Text(
                                            "سهم شارژ از شروع شارژ ثابت تا امروز (شامل ماه جاری) محاسبه می‌شود.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (u.initialDebt > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "بدهی قبلی (مانده از قبل شروع ثبت در برنامه): " + Fmt.money(u.initialDebt, rial),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Danger
                                    )
                                }
                                if (u.phone.isNotBlank() || u.parking > 0 || u.storage > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        listOfNotNull(
                                            if (u.phone.isNotBlank()) "تلفن: " + Fmt.toFa(u.phone) else null,
                                            if (u.parking > 0) "پارکینگ: " + Fmt.toFa(u.parking.toString()) else null,
                                            if (u.storage > 0) "انباری: " + Fmt.toFa(u.storage.toString()) else null
                                        ).joinToString(" | "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (d > 0) {
                                        Button(
                                            onClick = { paying = u },
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Filled.Payments, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("ثبت پرداخت", style = MaterialTheme.typography.labelLarge)
                                        }
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    TextButton(onClick = { editing = u }) { Text("ویرایش") }
                                    IconButton(onClick = { deleting = u }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = Danger)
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
            Icon(Icons.Filled.Add, contentDescription = "افزودن واحد", tint = Color.White)
        }
    }

    if (showAdd) {
        UnitDialog(null, onDismiss = { showAdd = false }, onSave = { vm.saveUnit(it); showAdd = false })
    }
    if (editing != null) {
        UnitDialog(editing, onDismiss = { editing = null }, onSave = { vm.saveUnit(it); editing = null })
    }
    if (paying != null) {
        PayDebtDialog(
            unit = paying!!,
            debt = debt[paying!!.id] ?: 0L,
            onDismiss = { paying = null },
            onSave = { p, bank, pick -> vm.savePayment(p, bank, pick); paying = null }
        )
    }
    if (deleting != null) {
        ConfirmDialog(
            title = "حذف واحد",
            text = "واحد " + Fmt.toFa(deleting!!.number) + " و همه پرداخت‌های ثبت‌شده آن حذف می‌شود. مطمئن هستید؟",
            onConfirm = { vm.deleteUnit(deleting!!.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun PayDebtDialog(
    unit: UnitEntity,
    debt: Long,
    onDismiss: () -> Unit,
    onSave: (Payment, Boolean, ReceiptPick) -> Unit
) {
    var amount by remember { mutableStateOf(if (debt > 0) debt.toString() else "") }
    var date by remember { mutableStateOf(Jalali.todayEpoch()) }
    var methodIdx by remember { mutableStateOf(0) }
    var receiptNo by remember { mutableStateOf("") }
    var purposes by remember { mutableStateOf(setOf(PayPurpose.CHARGE)) }
    var bank by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var pick by remember { mutableStateOf(ReceiptPick()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت پرداخت واحد " + Fmt.toFa(unit.number)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (debt > 0) {
                    Text(
                        "بدهی فعلی این واحد: " + Fmt.money(debt, LocalRial.current),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Danger
                    )
                    OutlinedButton(
                        onClick = { amount = debt.toString() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("پرداخت کامل بدهی (تسویه خودکار)") }
                } else if (debt < 0) {
                    Text(
                        "این واحد بستانکار است (" + Fmt.money(-debt, LocalRial.current) + "). مبلغ دلخواه را ثبت کنید تا به بستانکاری آن اضافه شود.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                MoneyField("مبلغ پرداخت *", amount) { amount = it }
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
                ReceiptAttachRow(initialPath = null, pick = pick) { pick = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = bank, onCheckedChange = { bank = it })
                    Text(
                        "ثبت به‌عنوان واریز در حساب بانکی ساختمان",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("توضیح (مثلا قسط اول از سه قسط)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = Fmt.parse(amount) > 0,
                onClick = {
                    onSave(
                        Payment(
                            unitId = unit.id,
                            amount = Fmt.parse(amount),
                            epochDay = date,
                            jDate = Jalali.formatJ(date),
                            method = payMethods[methodIdx],
                            receiptNo = receiptNo.trim(),
                            note = note.trim(),
                            createdAt = System.currentTimeMillis(),
                            purpose = purposes.joinToString(",") { it.name }
                        ),
                        bank,
                        pick
                    )
                }
            ) { Text("ثبت پرداخت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
private fun UnitDialog(initial: UnitEntity?, onDismiss: () -> Unit, onSave: (UnitEntity) -> Unit) {
    var number by remember { mutableStateOf(initial?.number ?: "") }
    var floor by remember { mutableStateOf(initial?.floor ?: "") }
    var occType by remember { mutableStateOf(initial?.occupantType ?: OccupantType.OWNER) }
    var owner by remember { mutableStateOf(initial?.ownerName ?: "") }
    var ownerPhone by remember { mutableStateOf(initial?.ownerPhone ?: "") }
    var tenant by remember { mutableStateOf(initial?.tenantName ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var area by remember { mutableStateOf(if (initial != null && initial.area > 0) trimNum(initial.area) else "") }
    var residents by remember { mutableStateOf(initial?.residents?.toString() ?: "1") }
    var parking by remember { mutableStateOf(if (initial != null && initial.parking > 0) initial.parking.toString() else "") }
    var storage by remember { mutableStateOf(if (initial != null && initial.storage > 0) initial.storage.toString() else "") }
    var initDebt by remember { mutableStateOf(if (initial != null && initial.initialDebt > 0) initial.initialDebt.toString() else "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "افزودن واحد" else "ویرایش واحد") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = number, onValueChange = { number = it },
                    label = { Text("شماره واحد *") }, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = floor, onValueChange = { floor = it },
                    label = { Text("طبقه") }, modifier = Modifier.fillMaxWidth()
                )
                LabeledDropdown(
                    "ساکن این واحد",
                    listOf("مالک است", "مستأجر است"),
                    if (occType == OccupantType.OWNER) 0 else 1,
                    modifier = Modifier.fillMaxWidth()
                ) { occType = if (it == 0) OccupantType.OWNER else OccupantType.TENANT }
                if (occType == OccupantType.OWNER) {
                    OutlinedTextField(
                        value = owner, onValueChange = { owner = it },
                        label = { Text("نام مالک") }, modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = phone, onValueChange = { phone = it },
                            label = { Text("تلفن مالک") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(1f)
                        )
                        ContactsPickerButton(compact = true) { phone = it }
                    }
                } else {
                    OutlinedTextField(
                        value = tenant, onValueChange = { tenant = it },
                        label = { Text("نام مستأجر") }, modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = phone, onValueChange = { phone = it },
                            label = { Text("تلفن مستأجر") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(1f)
                        )
                        ContactsPickerButton(compact = true) { phone = it }
                    }
                    OutlinedTextField(
                        value = owner, onValueChange = { owner = it },
                        label = { Text("نام مالک ساختمان (واحد)") }, modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = ownerPhone, onValueChange = { ownerPhone = it },
                            label = { Text("تلفن مالک ساختمان") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(1f)
                        )
                        ContactsPickerButton(compact = true) { ownerPhone = it }
                    }
                }
                OutlinedTextField(
                    value = area, onValueChange = { area = it },
                    label = { Text("متراژ (متر مربع)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = residents, onValueChange = { residents = it },
                    label = { Text("تعداد نفرات ساکن") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = initDebt, onValueChange = { initDebt = it },
                    label = { Text("بدهی قبلی واحد (مانده شارژ از قبل)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "این مبلغ به بدهی کل واحد اضافه می‌شود؛ برای وارد کردن مانده شارژ ماه‌های قبل از شروع کار با برنامه است.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = parking, onValueChange = { parking = it },
                    label = { Text("تعداد پارکینگ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = storage, onValueChange = { storage = it },
                    label = { Text("تعداد انباری") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it },
                    label = { Text("یادداشت") }, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = number.isNotBlank(),
                onClick = {
                    onSave(
                        UnitEntity(
                            id = initial?.id ?: 0,
                            number = number.trim(),
                            floor = floor.trim(),
                            ownerName = owner.trim(),
                            phone = phone.trim(),
                            area = area.filter { it in '0'..'9' || it == '.' }.toDoubleOrNull() ?: 0.0,
                            residents = Fmt.parse(residents).toInt().coerceAtLeast(0),
                            parking = Fmt.parse(parking).toInt(),
                            storage = Fmt.parse(storage).toInt(),
                            notes = notes.trim(),
                            occupantType = occType,
                            tenantName = if (occType == OccupantType.TENANT) tenant.trim() else "",
                            ownerPhone = if (occType == OccupantType.TENANT) ownerPhone.trim() else "",
                            initialDebt = Fmt.parse(initDebt).coerceAtLeast(0)
                        )
                    )
                }
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

private fun trimNum(d: Double): String {
    val i = d.toLong()
    return if (d == i.toDouble()) i.toString() else d.toString()
}
