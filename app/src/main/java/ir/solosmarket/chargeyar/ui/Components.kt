package ir.solosmarket.chargeyar.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import ir.solosmarket.chargeyar.data.PayMethod
import ir.solosmarket.chargeyar.data.PayPurpose
import ir.solosmarket.chargeyar.data.SplitMethod
import ir.solosmarket.chargeyar.util.Contacts
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CatColors {
    val list = listOf(
        Color(0xFF0E7C6B), Color(0xFFC0392B), Color(0xFF2980B9), Color(0xFF8E44AD),
        Color(0xFFD35400), Color(0xFF16A085), Color(0xFF7F8C8D), Color(0xFFF39C12),
        Color(0xFF27AE60), Color(0xFF2C3E50), Color(0xFFE74C3C), Color(0xFF3498DB)
    )

    fun of(i: Int): Color = list[i % list.size]
}

val splitMethods = listOf(SplitMethod.PERSON, SplitMethod.UNIT, SplitMethod.AREA, SplitMethod.MIXED)

fun methodIndex(m: SplitMethod): Int = splitMethods.indexOf(m).coerceAtLeast(0)

fun methodLabel(m: SplitMethod): String = when (m) {
    SplitMethod.PERSON -> "نفراتی"
    SplitMethod.UNIT -> "واحدی"
    SplitMethod.AREA -> "متراژی"
    SplitMethod.MIXED -> "ترکیبی"
}

val payMethods = listOf(PayMethod.CASH, PayMethod.CARD, PayMethod.CHEQUE, PayMethod.OTHER)

val payPurposes = listOf(
    PayPurpose.CHARGE, PayPurpose.BILLS, PayPurpose.BASIC, PayPurpose.CATEGORY
)

/** خلاصه هدف پرداخت برای نمایش: "شارژ، قبض‌ها" */
fun purposeSummary(list: List<PayPurpose>): String =
    list.joinToString("، ") { ir.solosmarket.chargeyar.data.payPurposeLabel(it) }

fun payMethodLabel(m: PayMethod): String = when (m) {
    PayMethod.CASH -> "نقدی"
    PayMethod.CARD -> "کارت به کارت"
    PayMethod.CHEQUE -> "چک"
    PayMethod.OTHER -> "سایر"
}

val recurrences = listOf(ir.solosmarket.chargeyar.data.Recurrence.ONCE, ir.solosmarket.chargeyar.data.Recurrence.PERMANENT)

fun recurrenceLabel(r: ir.solosmarket.chargeyar.data.Recurrence): String = when (r) {
    ir.solosmarket.chargeyar.data.Recurrence.ONCE -> "یک‌بار"
    ir.solosmarket.chargeyar.data.Recurrence.PERMANENT -> "دائمی"
}

@Composable
fun MoneyText(
    v: Long,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    bold: Boolean = false
) {
    Text(
        Fmt.money(v, LocalRial.current),
        style = style,
        color = color,
        fontWeight = if (bold) FontWeight.Bold else null
    )
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (!subtitle.isNullOrBlank()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun MoneyField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun LabeledDropdown(
    label: String,
    options: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (selected in options.indices) options[selected] else "—",
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEachIndexed { i, o ->
                    DropdownMenuItem(text = { Text(o) }, onClick = { onSelect(i); open = false })
                }
            }
        }
    }
}

@Composable
fun JDatePickerDialog(initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val j = Jalali.fromEpoch(initial)
    var y by remember { mutableStateOf(j[0]) }
    var m by remember { mutableStateOf(j[1]) }
    var d by remember { mutableStateOf(j[2]) }
    val years = remember { (1380..1420).toList() }
    val days = remember(y, m) { (1..Jalali.monthLen(y, m)).toList() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("انتخاب تاریخ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LabeledDropdown(
                    "سال", years.map { Fmt.toFa(it.toString()) },
                    years.indexOf(y).coerceAtLeast(0),
                    modifier = Modifier.fillMaxWidth()
                ) { i -> y = years[i] }
                LabeledDropdown(
                    "ماه", Jalali.monthNames, m - 1,
                    modifier = Modifier.fillMaxWidth()
                ) { i -> m = i + 1 }
                LabeledDropdown(
                    "روز", days.map { Fmt.toFa(it.toString()) },
                    days.indexOf(d).coerceAtLeast(0),
                    modifier = Modifier.fillMaxWidth()
                ) { i -> d = days[i] }
            }
        },
        confirmButton = {
            Button(onClick = {
                val dd = d.coerceIn(1, Jalali.monthLen(y, m))
                onPick(Jalali.epochFromJalali(y, m, dd))
                onDismiss()
            }) { Text("تأیید") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun JDateField(label: String, epoch: Long, modifier: Modifier = Modifier, onChange: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(Fmt.toFa(Jalali.formatJ(epoch)), color = MaterialTheme.colorScheme.onSurface)
        }
    }
    if (open) {
        JDatePickerDialog(initial = epoch, onDismiss = { open = false }, onPick = onChange)
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String = "حذف",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            Button(onClick = { onConfirm(); onDismiss() }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun EmptyState(icon: ImageVector, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(10.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun StatusChip(text: String, color: Color) {
    Box(
        Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CatDot(color: Color, dotSize: Int = 10) {
    Box(Modifier.size(dotSize.dp).background(color, CircleShape))
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    valueColor: Color = Color.Unspecified,
    bold: Boolean = false
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else null,
            color = valueColor
        )
    }
}

data class MonthBar(val label: String, val income: Long, val expense: Long)

@Composable
fun MiniBars(data: List<MonthBar>, modifier: Modifier = Modifier) {
    val max = (data.flatMap { listOf(it.income, it.expense) }.maxOrNull() ?: 1L).coerceAtLeast(1L)
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
            val n = data.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = slot * 0.30f
            data.forEachIndexed { i, b ->
                val cx = slot * i + slot / 2f
                if (b.income > 0) {
                    val hIn = size.height * (b.income.toFloat() / max)
                    drawRoundRect(
                        color = Success,
                        topLeft = Offset(cx - barW - 2.dp.toPx(), size.height - hIn),
                        size = Size(barW, hIn),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
                if (b.expense > 0) {
                    val hEx = size.height * (b.expense.toFloat() / max)
                    drawRoundRect(
                        color = Danger,
                        topLeft = Offset(cx + 2.dp.toPx(), size.height - hEx),
                        size = Size(barW, hEx),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            data.forEach { b ->
                Text(
                    b.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun CollectProgress(paid: Long, total: Long) {
    val pct = if (total <= 0) 0f else (paid.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier.fillMaxWidth().height(8.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "وصول‌شده: " + Fmt.toFa(((pct * 100).toInt()).toString()) + "٪",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------- پیوست تصویر رسید (دوربین / گالری) ----------------

/** انتخاب فعلی کاربر برای تصویر رسید */
data class ReceiptPick(
    val uri: Uri? = null,
    val cameraRel: String? = null,
    val remove: Boolean = false
) {
    val hasNew: Boolean get() = uri != null || cameraRel != null
}

/** ردیف انتخاب تصویر رسید: عکس‌برداری با دوربین یا انتخاب از گالری */
@Composable
fun ReceiptAttachRow(
    initialPath: String?,
    pick: ReceiptPick,
    modifier: Modifier = Modifier,
    onChange: (ReceiptPick) -> Unit
) {
    val ctx = LocalContext.current
    // مسیر فایل عکس در انتظار؛ با rememberSaveable تا هنگام باز بودن دوربین و چرخش صفحه از بین نرود
    var pendingRel by rememberSaveable { mutableStateOf("") }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val rel = pendingRel
        pendingRel = ""
        if (rel.isNotBlank()) {
            // پایان دادن دسترسی موقت برنامه‌های دوربین به فایل خروجی
            try {
                val outUri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", File(ctx.filesDir, rel))
                ctx.revokeUriPermission(
                    outUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (e: Exception) {
            }
            if (ok) onChange(ReceiptPick(cameraRel = rel))
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onChange(ReceiptPick(uri = uri))
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    try {
                        val dir = File(ctx.filesDir, "receipts")
                        if (!dir.exists()) dir.mkdirs()
                        val f = File(dir, "cam_" + System.currentTimeMillis() + ".jpg")
                        val outUri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
                        // دادن دسترسی خواندن/نوشتن به همه برنامه‌های دوربین؛ بدون این کار روی برخی دستگاه‌ها
                        // دوربین باز نمی‌شود یا عکس ذخیره نمی‌شود و دکمه بی‌واکنش به نظر می‌رسد
                        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        try {
                            ctx.packageManager.queryIntentActivities(Intent(MediaStore.ACTION_IMAGE_CAPTURE), 0)
                                .forEach { ai ->
                                    try { ctx.grantUriPermission(ai.activityInfo.packageName, outUri, flags) } catch (e: Exception) { }
                                }
                        } catch (e: Exception) {
                        }
                        pendingRel = "receipts/" + f.name
                        camera.launch(outUri)
                    } catch (e: ActivityNotFoundException) {
                        pendingRel = ""
                        Toast.makeText(ctx, "برنامه دوربین روی این دستگاه یافت نشد", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        pendingRel = ""
                        Toast.makeText(ctx, "شروع دوربین ناموفق بود", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.PhotoCamera, contentDescription = null)
                Spacer(Modifier.size(6.dp))
                Text("عکس با دوربین")
            }
            OutlinedButton(
                onClick = {
                    try {
                        gallery.launch("image/*")
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(ctx, "برنامه گالری روی این دستگاه یافت نشد", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(ctx, "باز کردن گالری ناموفق بود", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.size(6.dp))
                Text("انتخاب از گالری")
            }
        }
        when {
            pick.hasNew -> Text(
                if (pick.cameraRel != null) "عکس گرفته شد و در زمان ذخیره پیوست می‌شود"
                else "تصویر انتخاب شد و در زمان ذخیره پیوست می‌شود",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            initialPath != null && pick.remove -> Text(
                "تصویر قبلی حذف خواهد شد.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            initialPath != null -> TextButton(onClick = { onChange(ReceiptPick(remove = true)) }) {
                Text("حذف تصویر پیوست‌شده", color = Danger)
            }
        }
    }
}

// ---------------- انتخاب شماره تلفن از دفترچه گوشی (خواسته ①) ----------------

/** دکمه «دفترچه تلفن»: مدیریت دسترسی READ_CONTACTS و بازکردن انتخابگر مخاطبین؛
 *  در حالت compact فقط آیکون نمایش داده می‌شود تا کنار فیلد تلفن در دیالوگ جا شود */
@Composable
fun ContactsPickerButton(modifier: Modifier = Modifier, compact: Boolean = false, onSelect: (String) -> Unit) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) open = true
        else Toast.makeText(
            ctx,
            "برای انتخاب شماره از دفترچه تلفن، مجوز دسترسی به مخاطبین را به برنامه بدهید",
            Toast.LENGTH_LONG
        ).show()
    }

    OutlinedButton(
        onClick = {
            val granted = ContextCompat.checkSelfPermission(
                ctx, Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) open = true
            else permission.launch(Manifest.permission.READ_CONTACTS)
        },
        contentPadding = if (compact)
            androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        else androidx.compose.foundation.layout.PaddingValues(),
        modifier = modifier
    ) {
        Icon(Icons.Filled.People, contentDescription = "انتخاب از دفترچه تلفن")
        if (!compact) {
            Spacer(Modifier.size(6.dp))
            Text("دفترچه تلفن", maxLines = 1)
        }
    }

    if (open) {
        ContactsPickerDialog(
            onDismiss = { open = false },
            onPick = {
                open = false
                onSelect(it)
            }
        )
    }
}

/** انتخابگر مخاطبین با جستجو؛ روی هر مخاطب که زده شود شماره‌اش برگردانده می‌شود */
@Composable
private fun ContactsPickerDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf<List<Contacts.Contact>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        contacts = withContext(Dispatchers.IO) { Contacts.load(ctx) }
        loading = false
    }

    val filtered = if (query.isBlank()) contacts else contacts.filter {
        it.name.contains(query, ignoreCase = true) || it.phone.contains(query)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("انتخاب از دفترچه تلفن") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("جستجوی نام یا شماره") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (loading) {
                    Text(
                        "در حال خواندن مخاطبین...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (filtered.isEmpty()) {
                    Text(
                        if (contacts.isEmpty()) "مخاطبی با شماره تلفن در گوشی یافت نشد"
                        else "موردی مطابق جستجو پیدا نشد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(filtered, key = { it.phone + "|" + it.name }) { c ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(c.phone) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                Text(c.name.ifBlank { "بدون نام" }, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    Fmt.toFa(c.phone),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}

// ---------------- انتخاب هدف پرداخت (خواسته ⑦) ----------------

/** تیک‌های هدف پرداخت: شارژ ساختمان / قبض‌ها / هزینه‌های اساسی / هزینه‌های دسته‌بندی */
@Composable
fun PayPurposeSelector(
    selected: Set<PayPurpose>,
    modifier: Modifier = Modifier,
    onChange: (Set<PayPurpose>) -> Unit
) {
    Column(modifier.fillMaxWidth()) {
        Text(
            "این پرداخت برای جمع کردن چه چیزی بوده؟ (می‌توان چند مورد را زد)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        payPurposes.chunked(2).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { p ->
                    val checked = p in selected
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { on ->
                                onChange(
                                    if (on) selected + p else (selected - p).let { s ->
                                        if (s.isEmpty()) setOf(PayPurpose.CHARGE) else s
                                    }
                                )
                            }
                        )
                        Text(ir.solosmarket.chargeyar.data.payPurposeLabel(p), style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
