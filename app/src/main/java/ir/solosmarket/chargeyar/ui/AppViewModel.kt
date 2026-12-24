package ir.solosmarket.chargeyar.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import ir.solosmarket.chargeyar.backup.Backup
import ir.solosmarket.chargeyar.data.AppDatabase
import ir.solosmarket.chargeyar.data.BuiltinCats
import ir.solosmarket.chargeyar.data.ChargePeriod
import ir.solosmarket.chargeyar.data.Expense
import ir.solosmarket.chargeyar.data.ExpenseCategory
import ir.solosmarket.chargeyar.data.InsurancePolicy
import ir.solosmarket.chargeyar.data.OtherIncome
import ir.solosmarket.chargeyar.data.Payment
import ir.solosmarket.chargeyar.data.Settings
import ir.solosmarket.chargeyar.data.UnitEntity
import ir.solosmarket.chargeyar.remind.ReminderWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)

    val units = db.unitDao().all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val cats = db.catDao().all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val expenses = db.expenseDao().allWithCat().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val payments = db.payDao().all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val incomes = db.incomeDao().all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val periods = db.periodDao().all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val insurance = db.insDao().get().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val settings = db.settingsDao().get().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            if (db.catDao().count() == 0) db.catDao().insertAll(BuiltinCats.create())
            if (db.settingsDao().getOnce() == null) db.settingsDao().upsert(Settings(id = 1))
            if (db.insDao().getOnce() == null) db.insDao().upsert(InsurancePolicy(id = 1))
            scheduleReminder()
        }
    }

    // ---------- units ----------
    fun saveUnit(u: UnitEntity) = viewModelScope.launch { db.unitDao().upsert(u) }

    fun deleteUnit(id: Long) = viewModelScope.launch {
        db.payDao().deleteForUnit(id)
        db.unitDao().delete(id)
    }

    // ---------- categories ----------
    fun saveCategory(c: ExpenseCategory) = viewModelScope.launch { db.catDao().upsert(c) }

    fun deleteCategory(id: Long) = viewModelScope.launch { db.catDao().delete(id) }

    // ---------- expenses ----------
    fun addExpense(e: Expense, receiptUri: Uri?) = viewModelScope.launch {
        val id = db.expenseDao().upsert(e)
        if (receiptUri != null) {
            val rel = saveReceipt(receiptUri)
            if (rel != null) db.expenseDao().upsert(e.copy(id = id, receiptPath = rel))
        }
    }

    fun updateExpense(e: Expense, receiptUri: Uri?) = viewModelScope.launch {
        var x = e
        if (receiptUri != null) {
            val rel = saveReceipt(receiptUri)
            if (rel != null) x = e.copy(receiptPath = rel)
        }
        db.expenseDao().upsert(x)
    }

    fun deleteExpense(e: Expense) = viewModelScope.launch {
        db.expenseDao().delete(e.id)
        val rel = e.receiptPath
        if (rel != null) {
            try { File(getApplication<Application>().filesDir, rel).delete() } catch (ex: Exception) { }
        }
    }

    // ---------- payments ----------
    fun savePayment(p: Payment) = viewModelScope.launch { db.payDao().upsert(p) }

    fun deletePayment(id: Long) = viewModelScope.launch { db.payDao().delete(id) }

    // ---------- other income ----------
    fun saveIncome(i: OtherIncome) = viewModelScope.launch { db.incomeDao().upsert(i) }

    fun deleteIncome(id: Long) = viewModelScope.launch { db.incomeDao().delete(id) }

    // ---------- charge periods ----------
    fun savePeriod(p: ChargePeriod) = viewModelScope.launch { db.periodDao().upsert(p) }

    fun deletePeriod(id: Long) = viewModelScope.launch { db.periodDao().delete(id) }

    // ---------- settings / insurance ----------
    fun saveSettings(s: Settings) = viewModelScope.launch {
        db.settingsDao().upsert(s)
        scheduleReminder()
    }

    fun saveInsurance(p: InsurancePolicy) = viewModelScope.launch { db.insDao().upsert(p) }

    fun clearAllData() = viewModelScope.launch {
        db.expenseDao().deleteAll()
        db.payDao().deleteAll()
        db.incomeDao().deleteAll()
        db.periodDao().deleteAll()
        db.unitDao().deleteAll()
        db.catDao().deleteAll()
        db.catDao().insertAll(BuiltinCats.create())
        db.settingsDao().upsert(Settings(id = 1))
        db.insDao().upsert(InsurancePolicy(id = 1))
    }

    // ---------- receipts ----------
    suspend fun saveReceipt(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val ctx = getApplication<Application>()
            val dir = File(ctx.filesDir, "receipts")
            if (!dir.exists()) dir.mkdirs()
            var name = queryName(ctx, uri) ?: "receipt"
            name = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").takeLast(60)
            val f = File(dir, System.currentTimeMillis().toString() + "_" + name)
            val input = ctx.contentResolver.openInputStream(uri)
            if (input == null) {
                null
            } else {
                input.use { ins ->
                    f.outputStream().use { outs -> ins.copyTo(outs) }
                }
                "receipts/" + f.name
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun queryName(ctx: Context, uri: Uri): String? =
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    // ---------- backup ----------
    fun exportBackup(uri: Uri, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = Backup.export(getApplication(), db, uri)
        onDone(ok)
    }

    fun importBackup(uri: Uri, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = Backup.import(getApplication(), db, uri)
        onDone(ok)
    }

    // ---------- monthly reminder ----------
    private fun scheduleReminder() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val s = db.settingsDao().getOnce()
            val wm = WorkManager.getInstance(ctx)
            if (s == null || !s.remindOn) {
                wm.cancelUniqueWork("charge_reminder")
                return@launch
            }
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
                .setInputData(workDataOf("day" to s.remindDay))
                .build()
            wm.enqueueUniquePeriodicWork("charge_reminder", ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
