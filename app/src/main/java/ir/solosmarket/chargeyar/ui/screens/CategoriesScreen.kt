package ir.solosmarket.chargeyar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.solosmarket.chargeyar.data.ExpenseCategory
import ir.solosmarket.chargeyar.ui.AppViewModel
import ir.solosmarket.chargeyar.ui.CatColors
import ir.solosmarket.chargeyar.ui.CatDot
import ir.solosmarket.chargeyar.ui.ConfirmDialog
import ir.solosmarket.chargeyar.ui.EmptyState
import ir.solosmarket.chargeyar.ui.LabeledDropdown
import ir.solosmarket.chargeyar.ui.methodIndex
import ir.solosmarket.chargeyar.ui.methodLabel
import ir.solosmarket.chargeyar.ui.splitMethods
import ir.solosmarket.chargeyar.util.Fmt

@Composable
fun CategoriesScreen(vm: AppViewModel) {
    val cats by vm.cats.collectAsState()
    val exps by vm.expenses.collectAsState()

    var editing by remember { mutableStateOf<ExpenseCategory?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ExpenseCategory?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                "دسته‌بندی هزینه‌ها",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "دسته‌های پیش‌فرض: تعمیرات، نظافت، فضاسازی و باغچه، آب، برق، گاز و... — دسته دلخواه خود را هم اضافه کنید",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            if (cats.isEmpty()) {
                EmptyState(Icons.Filled.Category, "دسته‌ای وجود ندارد.")
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(cats, key = { it.id }) { c ->
                        val usage = exps.count { it.e.categoryId == c.id }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                CatDot(CatColors.of(c.colorIndex), 14)
                                Spacer(Modifier.height(0.dp).padding(0.dp))
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (c.builtin) {
                                            Spacer(Modifier.height(0.dp))
                                            Text(
                                                "  سیستمی",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        "روش پیش‌فرض: " + methodLabel(c.method) + " | استفاده: " + Fmt.toFa(usage.toString()) + " بار",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { editing = c }) { Text("ویرایش") }
                                if (!c.builtin) {
                                    IconButton(onClick = { deleting = c }) {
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
            Icon(Icons.Filled.Add, contentDescription = "دسته جدید", tint = Color.White)
        }
    }

    if (showAdd) {
        CategoryDialog(null, onDismiss = { showAdd = false }, onSave = { vm.saveCategory(it); showAdd = false })
    }
    if (editing != null) {
        CategoryDialog(editing, onDismiss = { editing = null }, onSave = { vm.saveCategory(it); editing = null })
    }
    if (deleting != null) {
        ConfirmDialog(
            title = "حذف دسته",
            text = "دسته «" + deleting!!.name + "» حذف می‌شود؛ هزینه‌های قبلی آن باقی می‌مانند. مطمئن هستید؟",
            onConfirm = { vm.deleteCategory(deleting!!.id) },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun CategoryDialog(initial: ExpenseCategory?, onDismiss: () -> Unit, onSave: (ExpenseCategory) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var colorIdx by remember { mutableStateOf(initial?.colorIndex ?: 0) }
    var methodIdx by remember { mutableStateOf(methodIndex(initial?.method ?: ir.solosmarket.chargeyar.data.SplitMethod.UNIT)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "دسته هزینه جدید" else "ویرایش دسته") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("نام دسته *") }, modifier = Modifier.fillMaxWidth()
                )
                Text("رنگ:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CatColors.list.forEachIndexed { i, color ->
                        Box(
                            Modifier
                                .size(28.dp)
                                .background(color, CircleShape)
                                .border(
                                    width = if (colorIdx == i) 3.dp else 1.dp,
                                    color = if (colorIdx == i) Color(0xFF1A2B27) else Color.LightGray,
                                    shape = CircleShape
                                )
                                .clickable { colorIdx = i }
                        )
                    }
                }
                LabeledDropdown(
                    "روش پیش‌فرض تقسیم",
                    splitMethods.map { methodLabel(it) },
                    methodIdx,
                    modifier = Modifier.fillMaxWidth()
                ) { methodIdx = it }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        ExpenseCategory(
                            id = initial?.id ?: 0,
                            name = name.trim(),
                            colorIndex = colorIdx,
                            method = splitMethods[methodIdx],
                            builtin = initial?.builtin ?: false
                        )
                    )
                }
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
