package ir.solosmarket.chargeyar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.solosmarket.chargeyar.data.CalendarEvent
import ir.solosmarket.chargeyar.data.EventType
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.InfoBlue
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.Success
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali
import java.util.Calendar

object EventStyle {
    fun color(t: EventType): Color = when (t) {
        EventType.PAYMENT -> Success
        EventType.BILL -> InfoBlue
        EventType.EXPENSE -> Danger
        EventType.REPAIR -> Color(0xFFD35400)
        EventType.INSTALLMENT -> Color(0xFF8E44AD)
        EventType.NOTE -> Color(0xFF7F8C8D)
        EventType.OTHER -> Color(0xFF2C3E50)
    }

    fun label(t: EventType): String = when (t) {
        EventType.PAYMENT -> "پرداخت شارژ"
        EventType.BILL -> "قبض"
        EventType.EXPENSE -> "هزینه"
        EventType.REPAIR -> "تعمیر و حادثه"
        EventType.INSTALLMENT -> "قسط"
        EventType.NOTE -> "یادداشت"
        EventType.OTHER -> "سایر"
    }

    val all = listOf(
        EventType.PAYMENT, EventType.BILL, EventType.EXPENSE, EventType.REPAIR,
        EventType.INSTALLMENT, EventType.NOTE, EventType.OTHER
    )
}

@Composable
fun CalendarScreen(vm: AppViewModel) {
    val events by vm.events.collectAsState()
    val units by vm.units.collectAsState()
    val rial = LocalRial.current

    val tj = remember { Jalali.fromEpoch(Jalali.todayEpoch()) }
    var ym by remember { mutableIntStateOf(tj[0] * 100 + tj[1]) }
    var selDay by remember { mutableIntStateOf(tj[2]) }

    val y = ym / 100
    val m = ym % 100
    val todayEpoch = remember { Jalali.todayEpoch() }
    var selEpoch = Jalali.epochFromJalali(y, m, selDay)

    // نگه‌داشتن روز انتخاب‌شده در محدوده طول ماه پس از تغییر ماه
    if (selDay > Jalali.monthLen(y, m)) {
        selDay = Jalali.monthLen(y, m)
        selEpoch = Jalali.epochFromJalali(y, m, selDay)
    }

    /** جابه‌جایی بین روزها با گام مشخص (مثلا روز قبل یا بعد) */
    fun moveDay(delta: Long) {
        val target = selEpoch + delta * 86400000L
        val j = Jalali.fromEpoch(target)
        ym = j[0] * 100 + j[1]
        selDay = j[2]
    }
    fun goToday() {
        val j = Jalali.fromEpoch(todayEpoch)
        ym = j[0] * 100 + j[1]
        selDay = j[2]
    }

    val dayEvents = remember(events, ym) {
        events.groupBy { it.epochDay }
    }
    val selEvents = dayEvents[selEpoch] ?: emptyList()
    val unitMap = units.associate { it.id to it.number }
    val hasEventsOn = remember(dayEvents) { dayEvents.keys }

    var showAdd by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CalendarEvent?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(
                "تقویم وقایع ساختمان",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "پرداخت‌ها، قبض‌ها، هزینه‌ها، تعمیرات و یادداشت‌ها روی هر روز",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            // month navigation
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (m == 12) ym = (y + 1) * 100 + 1 else ym = y * 100 + m + 1
                }) { Icon(Icons.Filled.ChevronRight, contentDescription = "ماه بعد") }
                Spacer(Modifier.weight(1f))
                Text(
                    Jalali.monthNames[m - 1] + " " + Fmt.toFa(y.toString()),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {
                    if (m == 1) ym = (y - 1) * 100 + 12 else ym = y * 100 + m - 1
                }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "ماه قبل") }
            }
            Spacer(Modifier.height(8.dp))

            CalendarGrid(y, m, dayEvents, selDay, todayEpoch, hasEventsOn) { d -> selDay = d }
            Spacer(Modifier.height(8.dp))

            // legend
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    EventType.PAYMENT, EventType.BILL, EventType.EXPENSE, EventType.REPAIR
                ).forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(EventStyle.color(t), CircleShape))
                        Spacer(Modifier.width(3.dp))
                        Text(EventStyle.label(t), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // ناوبری بین روزها: روز بعد / روز قبل / عنوان روز / امروز
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { moveDay(1) }) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "روز بعد")
                }
                IconButton(onClick = { moveDay(-1) }) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "روز قبل")
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "وقایع روز " + Fmt.toFa(Jalali.formatJ(selEpoch)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { goToday() }) {
                    Icon(Icons.Filled.Today, contentDescription = "برو به امروز", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(8.dp))

            if (selEvents.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "برای این روز رویدادی ثبت نشده است. با دکمهٔ + رویداد اضافه کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(Modifier.height(420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(selEvents, key = { it.id }) { e ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(12.dp).background(EventStyle.color(e.type), RoundedCornerShape(4.dp))
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        e.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        EventStyle.label(e.type) +
                                                (if (e.unitId != null && unitMap[e.unitId] != null) " | واحد " + Fmt.toFa(unitMap[e.unitId]!!) else "") +
                                                (if (e.note.isNotBlank()) " | " + e.note else ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (e.amount > 0) {
                                    Text(
                                        Fmt.money(e.amount, rial),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (e.type == EventType.PAYMENT || e.type == EventType.INSTALLMENT) Success else Danger
                                    )
                                }
                                // only manual events (refId == 0) are deletable here
                                if (e.refId == 0L) {
                                    IconButton(onClick = { deleting = e }) {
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
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Icon(Icons.Filled.Add, contentDescription = "رویداد جدید") }
    }

    if (showAdd) {
        EventDialog(
            initialEpoch = selEpoch,
            onDismiss = { showAdd = false },
            onSave = { vm.saveEvent(it); showAdd = false }
        )
    }
    if (deleting != null) {
        ConfirmDialog(
            title = "حذف رویداد",
            text = "رویداد «" + deleting!!.title + "» از تقویم حذف شود؟",
            onConfirm = { vm.deleteEvent(deleting!!.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun CalendarGrid(
    y: Int,
    m: Int,
    dayEvents: Map<Long, List<CalendarEvent>>,
    selDay: Int,
    todayEpoch: Long,
    hasEventsOn: Set<Long>,
    onSelect: (Int) -> Unit
) {
    val weekHead = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    val len = Jalali.monthLen(y, m)
    val firstEpoch = Jalali.epochFromJalali(y, m, 1)
    val cal = remember(firstEpoch) {
        Calendar.getInstance().apply { timeInMillis = firstEpoch }
    }
    val firstCol = remember(firstEpoch) {
        // شنبه = 0 ; Calendar: SUN=1..SAT=7
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        dow % 7
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp)) {
            Row(Modifier.fillMaxWidth()) {
                weekHead.forEach { h ->
                    Text(
                        h,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            var cell = 0
            repeat(6) { row ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) {
                        val idx = cell
                        cell++
                        val day = idx - firstCol + 1
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day in 1..len) {
                                val epoch = Jalali.epochFromJalali(y, m, day)
                                val evts = dayEvents[epoch] ?: emptyList()
                                val isSel = day == selDay
                                val isToday = epoch == todayEpoch
                                val hasEvent = hasEventsOn.contains(epoch)
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .clickable { onSelect(day) }
                                        .background(
                                            when {
                                                isSel -> MaterialTheme.colorScheme.primary
                                                else -> Color.Transparent
                                            },
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            width = when {
                                                isToday && !isSel -> 1.5.dp
                                                hasEvent && !isSel -> 1.dp
                                                else -> 0.dp
                                            },
                                            color = if (hasEvent && !isToday && !isSel)
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                            else MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(8.dp)
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        Fmt.toFa(day.toString()),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (evts.isNotEmpty()) {
                                        Row(horizontalArrangement = Arrangement.Center) {
                                            evts.take(3).forEach { e ->
                                                Box(
                                                    Modifier
                                                        .padding(horizontal = 1.dp)
                                                        .size(5.dp)
                                                        .background(
                                                            if (isSel) Color.White else EventStyle.color(e.type),
                                                            CircleShape
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventDialog(
    initialEpoch: Long,
    onDismiss: () -> Unit,
    onSave: (CalendarEvent) -> Unit
) {
    var typeIdx by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(initialEpoch) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت رویداد در تقویم") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ir.solosmarket.chargeyar.ui.LabeledDropdown(
                    "نوع رویداد",
                    EventStyle.all.map { EventStyle.label(it) },
                    typeIdx,
                    modifier = Modifier.fillMaxWidth()
                ) { typeIdx = it }
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("عنوان * (مثلا ترکیدگی لوله، آمادن تعمیرکار، قسط اول برق)") },
                    modifier = Modifier.fillMaxWidth()
                )
                MoneyField("مبلغ (در صورت وجود)", amount) { amount = it }
                ir.solosmarket.chargeyar.ui.JDateField("تاریخ", date) { date = it }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("توضیح") }, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        CalendarEvent(
                            epochDay = date,
                            jDate = Jalali.formatJ(date),
                            type = EventStyle.all[typeIdx],
                            refId = 0,
                            unitId = null,
                            title = title.trim(),
                            amount = Fmt.parse(amount),
                            note = note.trim(),
                            createdAt = System.currentTimeMillis()
                        )
                    )
                }
            ) { Text("ذخیره رویداد") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
