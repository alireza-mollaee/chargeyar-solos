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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import ir.solosmarket.chargeyar.data.BaseType
import ir.solosmarket.chargeyar.data.CatCfg
import ir.solosmarket.chargeyar.data.ChargePeriod
import ir.solosmarket.chargeyar.data.PeriodCfg
import ir.solosmarket.chargeyar.data.SplitMethod
import ir.solosmarket.chargeyar.data.UnitEntity
import ir.solosmarket.chargeyar.logic.PeriodLine
import ir.solosmarket.chargeyar.logic.Split
import ir.solosmarket.chargeyar.print.Printer
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.Danger
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.LocalRial
import ir.solosmarket.chargeyar.ui.MoneyField
import ir.solosmarket.chargeyar.ui.Success
import ir.solosmarket.chargeyar.ui.methodIndex
import ir.solosmarket.chargeyar.ui.methodLabel
import ir.solosmarket.chargeyar.ui.splitMethods
import ir.solosmarket.chargeyar.util.Fmt

@Composable
fun PeriodDetailScreen(vm: AppViewModel, periodId: Long, nav: NavController) {
    val periods by vm.periods.collectAsState()
    val units by vm.units.collectAsState()
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()
    val pays by vm.payments.collectAsState()
    val rial = LocalRial.current
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsState()

    val p = periods.firstOrNull { it.id == periodId }
    var showCfg by remember { mutableStateOf(false) }
    var adjUnit by remember { mutableStateOf<UnitEntity?>(null) }

    if (p == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("دوره یافت نشد")
            TextButton(onClick = { nav.popBackStack() }) { Text("بازگشت") }
        }
        return
    }

    val expList = exps.map { it.e }
    val cfg = PeriodCfg.fromJson(p.configJson)
    val lines = Split.computePeriod(p, cfg, units, expList, cats)
    val payByUnit = HashMap<Long, Long>()
    pays.forEach { pm ->
        if (pm.epochDay >= p.fromEpoch && pm.epochDay <= p.toEpoch) {
            payByUnit[pm.unitId] = (payByUnit[pm.unitId] ?: 0L) + pm.amount
        }
    }
    val due = lines.sumOf { it.total }
    val paid = payByUnit.values.sum()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
            }
            Column(Modifier.weight(1f)) {
                Text(p.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "از " + Fmt.toFa(p.fromJ) + " تا " + Fmt.toFa(p.toJ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { showCfg = true }) {
                Icon(Icons.Filled.Settings, contentDescription = "تنظیمات دوره")
            }
            IconButton(onClick = {
                Printer.printHtml(
                    ctx,
                    "گزارش دوره " + p.title,
                    Printer.periodHtml(settings, p, lines, cats, expList, pays, units)
                )
            }) {
                Icon(Icons.Filled.Print, contentDescription = "چاپ گزارش")
            }
            IconButton(onClick = {
                Printer.shareText(ctx, Printer.sharePeriodText(settings, p, lines, pays))
            }) {
                Icon(Icons.Filled.Share, contentDescription = "اشتراک")
            }
        }
        Spacer(Modifier.height(10.dp))

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("جمع شارژ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Fmt.money(due, rial), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                }
                Column(Modifier.weight(1f)) {
                    Text("وصول‌شده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Fmt.money(paid, rial), color = Success, style = MaterialTheme.typography.bodyMedium)
                }
                Column(Modifier.weight(1f)) {
                    Text("مانده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Fmt.money((due - paid).coerceAtLeast(0), rial),
                        color = Danger,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        Text(
            "روی هر واحد بزنید تا جزئیات سهم و تعدیل دستی آن را ببینید.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(lines, key = { it.unitId }) { l ->
                val paidU = payByUnit[l.unitId] ?: 0L
                val bal = l.total - paidU
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "واحد " + Fmt.toFa(l.unitNo),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "سهم: " + Fmt.money(l.total, rial) + " | پرداخت: " + Fmt.money(paidU, rial),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            if (bal > 0) "بدهی: " + Fmt.money(bal, rial)
                            else if (bal < 0) "بستانکار: " + Fmt.money(-bal, rial)
                            else "تسویه",
                            color = if (bal > 0) Danger else Success,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    val unitForAdj = adjUnit
    if (unitForAdj != null) {
        val line = lines.firstOrNull { it.unitId == unitForAdj.id }
        AdjustmentDialog(
            unit = unitForAdj,
            line = line,
            cfg = cfg,
            cats = cats,
            rial = rial,
            onDismiss = { adjUnit = null },
            onSave = { newAdj ->
                val newCfg = cfg.copy(adj = cfg.adj + (unitForAdj.id to newAdj))
                vm.savePeriod(p.copy(configJson = newCfg.toJson()))
                adjUnit = null
            }
        )
    }

    if (showCfg) {
        PeriodConfigDialog(
            p = p,
            cfg = cfg,
            cats = cats,
            onDismiss = { showCfg = false },
            onSave = { newCfg ->
                vm.savePeriod(p.copy(configJson = newCfg.toJson()))
                showCfg = false
            }
        )
    }
}

@Composable
private fun AdjustmentDialog(
    unit: UnitEntity,
    line: PeriodLine?,
    cfg: PeriodCfg,
    cats: List<ir.solosmarket.chargeyar.data.ExpenseCategory>,
    rial: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var adjText by remember { mutableStateOf(if (cfg.adjFor(unit.id) != 0L) cfg.adjFor(unit.id).toString() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعدیل دستی واحد " + Fmt.toFa(unit.number)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (line != null) {
                    line.perCat.forEach { (catId, amount) ->
                        val name = cats.firstOrNull { it.id == catId }?.name ?: "دسته"
                        Text(
                            name + ": " + Fmt.money(amount, rial),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (line.base > 0) {
                        Text(
                            "شارژ پایه: " + Fmt.money(line.base, rial),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "جمع سهم محاسبه‌شده: " + Fmt.money(line.total, rial),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                }
                MoneyField("تعدیل دستی (مثلا 50000 برای اضافه یا -30000 برای کسر)", adjText) { adjText = it }
            }
        },
        confirmButton = {
            Button(onClick = {
                val t = adjText.replace(" ", "")
                val negative = t.startsWith("-")
                onSave((if (negative) -1L else 1L) * Fmt.parse(t))
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
private fun PeriodConfigDialog(
    p: ChargePeriod,
    cfg: PeriodCfg,
    cats: List<ir.solosmarket.chargeyar.data.ExpenseCategory>,
    onDismiss: () -> Unit,
    onSave: (PeriodCfg) -> Unit
) {
    var includeMap by remember { mutableStateOf(cfg.cats.associate { it.catId to it.include }) }
    var methodMap by remember { mutableStateOf(cfg.cats.associate { it.catId to it.method }) }
    var varMethodMap by remember { mutableStateOf(cfg.cats.associate { it.catId to it.varMethod }) }
    var fixedPctMap by remember { mutableStateOf(cfg.cats.associate { it.catId to it.fixedPct }) }
    var baseType by remember { mutableStateOf(cfg.baseType) }
    var baseAmount by remember { mutableStateOf(if (cfg.baseAmount > 0) cfg.baseAmount.toString() else "") }

    val baseOptions = listOf("هیچ", "واحدی (مساوی)", "متراژی", "نفراتی")
    val baseValues = listOf(BaseType.NONE, BaseType.PER_UNIT, BaseType.PER_AREA, BaseType.PER_PERSON)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تنظیمات محاسبه دوره «" + p.title + "»") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                cats.forEach { c ->
                    val included = includeMap[c.id] ?: true
                    val m = methodMap[c.id] ?: c.method
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = included, onCheckedChange = { includeMap = includeMap + (c.id to it) })
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        LabeledDropdown(
                            "روش تقسیم",
                            splitMethods.map { methodLabel(it) },
                            methodIndex(m)
                        ) { i -> methodMap = methodMap + (c.id to splitMethods[i]) }
                        if (m == SplitMethod.MIXED) {
                            Text(
                                "بخش متغیر ترکیبی:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LabeledDropdown(
                                "روش بخش متغیر",
                                listOf(methodLabel(SplitMethod.PERSON), methodLabel(SplitMethod.UNIT), methodLabel(SplitMethod.AREA)),
                                when (varMethodMap[c.id]) {
                                    SplitMethod.PERSON -> 0
                                    SplitMethod.AREA -> 2
                                    else -> 1
                                }
                            ) { i ->
                                val v = when (i) {
                                    0 -> SplitMethod.PERSON
                                    2 -> SplitMethod.AREA
                                    else -> SplitMethod.UNIT
                                }
                                varMethodMap = varMethodMap + (c.id to v)
                            }
                            val fp = (fixedPctMap[c.id] ?: 50).toFloat()
                            Text(
                                "سهم بخش ثابت: " + Fmt.toFa(((fixedPctMap[c.id] ?: 50)).toString()) + "٪",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = fp,
                                onValueChange = { fixedPctMap = fixedPctMap + (c.id to it.toInt()) },
                                valueRange = 0f..100f
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "شارژ پایه دوره (اختیاری)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                LabeledDropdown(
                    "نوع شارژ پایه",
                    baseOptions,
                    baseValues.indexOf(baseType).coerceAtLeast(0)
                ) { i -> baseType = baseValues[i] }
                if (baseType != BaseType.NONE) {
                    MoneyField("مبلغ شارژ پایه", baseAmount) { baseAmount = it }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    PeriodCfg(
                        cats = cats.map { c ->
                            CatCfg(
                                catId = c.id,
                                include = includeMap[c.id] ?: true,
                                method = methodMap[c.id] ?: c.method,
                                varMethod = varMethodMap[c.id] ?: SplitMethod.UNIT,
                                fixedPct = fixedPctMap[c.id] ?: 50
                            )
                        },
                        baseType = baseType,
                        baseAmount = Fmt.parse(baseAmount),
                        adj = cfg.adj
                    )
                )
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
