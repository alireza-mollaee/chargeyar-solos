package ir.solosmarket.chargeyar.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.solosmarket.chargeyar.data.FixedCharge
import ir.solosmarket.chargeyar.data.Settings
import ir.solosmarket.chargeyar.logic.Fixed
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.LockStore
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.PinSetupDialog
import ir.solosmarket.chargeyar.ui.SectionCard
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    val rial = LocalRial.current
    val ctx = LocalContext.current

    val s = settings ?: Settings(id = 1)
    var buildingName by remember(s.id) { mutableStateOf(s.buildingName) }
    var address by remember(s.id) { mutableStateOf(s.address) }
    var managerName by remember(s.id) { mutableStateOf(s.managerName) }
    var phone by remember(s.id) { mutableStateOf(s.phone) }
    var ownerName by remember(s.id) { mutableStateOf(s.ownerName) }
    var rialMode by remember(s.id) { mutableStateOf(s.rialMode) }
    var startBalance by remember(s.id) { mutableStateOf(if (s.startBalance > 0) s.startBalance.toString() else "") }
    var remindOn by remember(s.id) { mutableStateOf(s.remindOn) }
    var remindDay by remember(s.id) { mutableStateOf(s.remindDay) }

    // ---- charge mode (fixed / variable) ----
    val fixedHist by vm.fixedList.collectAsState()
    var modeIdx by remember(s.id) { mutableStateOf(if (s.fixedChargeOn) 1 else 0) }
    var autoCharge by remember(s.id) { mutableStateOf(s.autoChargeOn) }
    var fixedAmount by remember(s.id) { mutableStateOf("") }
    var fixedY by remember(s.id) { mutableStateOf(Fixed.todayYm() / 100) }
    var fixedM by remember(s.id) { mutableStateOf(Fixed.todayYm() % 100) }
    var delFixed by remember { mutableStateOf<FixedCharge?>(null) }

    // ---- app lock ----
    var lockOn by remember { mutableStateOf(LockStore.enabled(ctx)) }
    var bioOn by remember { mutableStateOf(LockStore.bioOn(ctx)) }
    var pinDialog by remember { mutableStateOf(false) }
    var changePin by remember { mutableStateOf(false) }

    var showClear by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            vm.exportBackup(uri) { ok ->
                Toast.makeText(
                    ctx,
                    if (ok) "پشتیبان‌گیری انجام شد" else "پشتیبان‌گیری ناموفق بود",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importBackup(uri) { ok ->
                Toast.makeText(
                    ctx,
                    if (ok) "بازیابی با موفقیت انجام شد" else "فایل پشتیبان معتبر نیست",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(
            "تنظیمات",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))

        SectionCard("اطلاعات ساختمان") {
            OutlinedTextField(
                value = buildingName, onValueChange = { buildingName = it },
                label = { Text("نام ساختمان") }, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = managerName, onValueChange = { managerName = it },
                label = { Text("نام مدیر ساختمان") }, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = phone, onValueChange = { phone = it },
                label = { Text("تلفن مدیر") }, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = address, onValueChange = { address = it },
                label = { Text("آدرس") }, modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))

        SectionCard("نمایش و واحد پول") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("نمایش مبالغ به ریال", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "خاموش = تومان",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = rialMode, onCheckedChange = { rialMode = it })
            }
            Spacer(Modifier.height(8.dp))
            MoneyField("مبلغ اولیه صندوق", startBalance) { startBalance = it }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard("کپی‌رایت") {
            OutlinedTextField(
                value = ownerName, onValueChange = { ownerName = it },
                label = { Text("نام دارنده برنامه (خریدار)") },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "این نام در صفحه «درباره» و پانوشت گزارش‌های چاپی درج می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))

        SectionCard("روش محاسبه شارژ") {
            Text(
                "اگر ساختمان شما شارژ ثابت ماهانه دارد گزینهٔ «ثابت» را انتخاب کنید؛ اگر طبق قوانین ساختمان شارژ بر اساس هزینه‌های واقعی هر دوره محاسبه می‌شود، «متغیر» (پیش‌فرض) بماند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            LabeledDropdown(
                "روش شارژ",
                listOf("متغیر — بر اساس هزینه‌های دوره", "ثابت — مبلغ ماهانه هر واحد"),
                modeIdx,
                modifier = Modifier.fillMaxWidth()
            ) { modeIdx = it }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = autoCharge, onCheckedChange = { autoCharge = it })
                Column(Modifier.weight(1f)) {
                    Text("ساخت خودکار دوره ماهانه شارژ", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "اگر روشن باشد، دوره شارژ ماه جاری به‌صورت خودکار ساخته می‌شود تا هیچ ماهی از قلم نیفتد.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (modeIdx == 1) {
                Spacer(Modifier.height(8.dp))
                MoneyField("مبلغ شارژ ثابت ماهانه هر واحد", fixedAmount) { fixedAmount = it }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledDropdown(
                        "سال اعمال",
                        (1380..1420).map { Fmt.toFa(it.toString()) },
                        (fixedY - 1380).coerceIn(0, 40),
                        modifier = Modifier.weight(1f)
                    ) { fixedY = 1380 + it }
                    LabeledDropdown(
                        "ماه اعمال",
                        Jalali.monthNames,
                        fixedM - 1,
                        modifier = Modifier.weight(1f)
                    ) { fixedM = it + 1 }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = Fmt.parse(fixedAmount) > 0,
                    onClick = {
                        vm.saveFixedCharge(
                            FixedCharge(
                                fromYm = fixedY * 100 + fixedM,
                                amount = Fmt.parse(fixedAmount),
                                note = "",
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        fixedAmount = ""
                        Toast.makeText(ctx, "مبلغ شارژ از این ماه اعمال شد", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("اعمال مبلغ از این ماه") }
                if (fixedHist.isNotEmpty()) {
                    val fromYm = fixedHist.minOf { it.fromYm }
                    val accrued = Fixed.accruedPerUnit(fixedHist, fromYm, Fixed.todayYm())
                    Text(
                        "مبلغ فعلی: " + Fmt.money(Fixed.amountFor(fixedHist, Fixed.todayYm()), rial) +
                                " ماهانه | بدهی هر واحد از " + Fixed.monthLabel(fromYm) + " تا امروز: " +
                                Fmt.money(accrued, rial),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(6.dp))
                    fixedHist.forEach { f ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "از " + Fixed.monthLabel(f.fromYm) + ": " + Fmt.money(f.amount, rial) + " ماهانه",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { delFixed = f }) { Text("حذف", color = Danger) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard("قفل برنامه") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("قفل با گذرواژه", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "برای ورود به برنامه گذرواژه لازم می‌شود",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = lockOn,
                    onCheckedChange = { want ->
                        if (want) {
                            changePin = false
                            pinDialog = true
                        } else {
                            LockStore.setEnabled(ctx, false)
                            LockStore.setBio(ctx, false)
                            lockOn = false
                            bioOn = false
                        }
                    }
                )
            }
            if (lockOn) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("ورود با اثر انگشت / چهره", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (LockStore.bioAvailable(ctx)) "سریع‌ترین روش ورود"
                            else "روی این گوشی در دسترس نیست",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = bioOn,
                        enabled = LockStore.bioAvailable(ctx),
                        onCheckedChange = { LockStore.setBio(ctx, it); bioOn = it }
                    )
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { changePin = true; pinDialog = true }) {
                    Text("تغییر گذرواژه")
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        SectionCard("یادآوری پرداخت") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("یادآوری ماهانه بدهی واحدها", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "اعلان در روز انتخابی هر ماه (اگر واحدی بدهکار باشد)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = remindOn, onCheckedChange = { remindOn = it })
            }
            if (remindOn) {
                Spacer(Modifier.height(8.dp))
                LabeledDropdown(
                    "روز ماه",
                    (1..28).map { Fmt.toFa(it.toString()) },
                    (remindDay - 1).coerceIn(0, 27),
                    modifier = Modifier.fillMaxWidth()
                ) { remindDay = it + 1 }
            }
        }
        Spacer(Modifier.height(14.dp))

        Button(
            onClick = {
                vm.saveSettings(
                    Settings(
                        id = 1,
                        buildingName = buildingName.trim(),
                        address = address.trim(),
                        managerName = managerName.trim(),
                        phone = phone.trim(),
                        ownerName = ownerName.trim(),
                        rialMode = rialMode,
                        startBalance = Fmt.parse(startBalance),
                        remindOn = remindOn,
                        remindDay = remindDay,
                        fixedChargeOn = modeIdx == 1,
                        autoChargeOn = autoCharge
                    )
                )
                Toast.makeText(ctx, "تنظیمات ذخیره شد", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("ذخیره تنظیمات") }
        Spacer(Modifier.height(14.dp))

        SectionCard("پشتیبان‌گیری و بازیابی") {
            Text(
                "از اطلاعات ساختمان نسخه پشتیبان فایل JSON بسازید و در صورت تعویض گوشی بازیابی کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { exportLauncher.launch("chargeyar-backup.json") }, modifier = Modifier.fillMaxWidth()) {
                Text("خروجی پشتیبان")
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.fillMaxWidth()) {
                Text("بازیابی از فایل پشتیبان")
            }
        }
        Spacer(Modifier.height(12.dp))

        TextButton(onClick = { showClear = true }, modifier = Modifier.fillMaxWidth()) {
            Text("پاک‌کردن همه داده‌ها", color = Danger)
        }
        Spacer(Modifier.height(20.dp))
    }

    if (showClear) {
        ConfirmDialog(
            title = "پاک‌کردن همه داده‌ها",
            text = "همه واحدها، هزینه‌ها، پرداخت‌ها و دوره‌ها حذف و تنظیمات به حالت اولیه برمی‌گردد. این کار غیرقابل بازگشت است؛ اگر پشتیبان نگرفته‌اید ابتدا خروجی پشتیبان بگیرید. ادامه می‌دهید؟",
            confirmLabel = "بله، پاک کن",
            onConfirm = { vm.clearAllData() },
            onDismiss = { showClear = false }
        )
    }

    if (pinDialog) {
        PinSetupDialog(
            title = if (changePin) "تغییر گذرواژه" else "تعیین گذرواژه ورود",
            onDismiss = { pinDialog = false; changePin = false },
            onSave = { pin ->
                LockStore.savePin(ctx, pin)
                lockOn = true
                pinDialog = false
                changePin = false
                Toast.makeText(ctx, "گذرواژه ذخیره شد؛ از این پس هنگام ورود از شما پرسیده می‌شود", Toast.LENGTH_LONG).show()
            }
        )
    }

    if (delFixed != null) {
        ConfirmDialog(
            title = "حذف تغییر شارژ",
            text = "تغییر مبلغ شارژ از " + Fixed.monthLabel(delFixed!!.fromYm) + " حذف شود؟",
            onConfirm = { vm.deleteFixedCharge(delFixed!!.id) },
            onDismiss = { delFixed = null }
        )
    }
}
