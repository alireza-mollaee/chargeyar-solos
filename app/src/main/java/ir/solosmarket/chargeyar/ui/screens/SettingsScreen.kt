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
import androidx.compose.material3.Button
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
import ir.solosmarket.chargeyar.data.Settings
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.SectionCard
import ir.solosmarket.chargeyar.util.Fmt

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
                        remindDay = remindDay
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
}
