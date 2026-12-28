package ir.solosmarket.chargeyar.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import ir.solosmarket.chargeyar.backup.Backup
import ir.solosmarket.chargeyar.data.AppDatabase
import ir.solosmarket.chargeyar.data.BankAccount
import ir.solosmarket.chargeyar.data.BankTx
import ir.solosmarket.chargeyar.data.BankTxKind
import ir.solosmarket.chargeyar.data.BankTxSource
import ir.solosmarket.chargeyar.data.BasicExpense
import ir.solosmarket.chargeyar.data.BuiltinCats
import ir.solosmarket.chargeyar.data.CalendarEvent
import ir.solosmarket.chargeyar.data.ChargePeriod
import ir.solosmarket.chargeyar.data.EventType
import ir.solosmarket.chargeyar.data.Expense
import ir.solosmarket.chargeyar.data.ExpenseCategory
import ir.solosmarket.chargeyar.data.FixedCharge
import ir.solosmarket.chargeyar.data.InsurancePolicy
import ir.solosmarket.chargeyar.data.OtherIncome
import ir.solosmarket.chargeyar.data.Payment
import ir.solosmarket.chargeyar.data.Settings
import ir.solosmarket.chargeyar.data.UnitEntity
import ir.solosmarket.chargeyar.logic.Automation
import ir.solosmarket.chargeyar.remind.AutomationWorker
import ir.solosmarket.chargeyar.remind.ReminderWorker
import ir.solosmarket.chargeyar.util.Jalali
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import ir.solosmarket.chargeyar.ui.ReceiptPick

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
    val bankAccount = db.bankDao().get().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val bankTxs = db.bankDao().allTxs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val events = db.eventDao().all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val fixedList = db.fixedDao().all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val basics = db.basicDao().all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            if (db.catDao().count() == 0) db.catDao().insertAll(BuiltinCats.create())
            if (db.settingsDao().getOnce() == null) db.settingsDao().upsert(Settings(id = 1))
            if (db.insDao().getOnce() == null) db.insDao().upsert(InsurancePolicy(id = 1))
            if (db.bankDao().getOnce() == null) db.bankDao().upsert(BankAccount(id = 1))
            // خودکارسازی: دوره‌های جاافتاده و رخداد ماهانه هزینه‌های دائمی
            runCatching { Automation.run(db) }
            scheduleReminder()
            scheduleAutomation()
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
    /** Add expense; optionally register an outflow in the bank account and log a calendar event */
    fun addExpense(e: Expense, receiptUri: Uri?, toBank: Boolean = false) = viewModelScope.launch {
        val id = db.expenseDao().upsert(e)
        var saved = if (receiptUri != null) {
            val rel = saveReceipt(receiptUri)
            if (rel != null) {
                val x = e.copy(id = id, receiptPath = rel)
                db.expenseDao().upsert(x)
                x
            } else e.copy(id = id)
        } else e.copy(id = id)
        logExpenseEvent(saved)
        if (toBank) {
            db.bankDao().insertTx(
                BankTx(
                    epochDay = saved.epochDay, jDate = saved.jDate,
                    kind = BankTxKind.WITHDRAW, source = BankTxSource.EXPENSE, refId = id,
                    title = saved.title, amount = saved.amount, note = saved.description,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun updateExpense(e: Expense, receiptUri: Uri?) = viewModelScope.launch {
        val old = db.expenseDao().byId(e.id)
        var x = e
        if (receiptUri != null) {
            val rel = saveReceipt(receiptUri)
            if (rel != null) x = e.copy(receiptPath = rel)
        }
        // پاک‌سازی فایل رسید قدیمی در صورت حذف یا تعویض تصویر
        val oldRel = old?.receiptPath
        if (oldRel != null && oldRel != x.receiptPath) deleteReceiptFile(oldRel)
        db.expenseDao().upsert(x)
        db.eventDao().deleteRef(EventType.BILL, x.id)
        db.eventDao().deleteRef(EventType.EXPENSE, x.id)
        logExpenseEvent(x)
    }

    fun deleteExpense(e: Expense) = viewModelScope.launch {
        db.expenseDao().delete(e.id)
        db.eventDao().deleteRef(EventType.BILL, e.id)
        db.eventDao().deleteRef(EventType.EXPENSE, e.id)
        db.bankDao().deleteTxRef(BankTxSource.EXPENSE, e.id)
        val rel = e.receiptPath
        if (rel != null) {
            try { File(getApplication<Application>().filesDir, rel).delete() } catch (ex: Exception) { }
        }
    }

    /** آب/برق/گاز/تلفن دسته‌ها به‌عنوان «قبض» در تقویم ثبت می‌شوند، بقیه «هزینه» */
    private suspend fun logExpenseEvent(e: Expense) {
        val cat = db.catDao().listOnce().firstOrNull { it.id == e.categoryId }
        val isBill = cat?.name?.let { n ->
            listOf("آب", "برق", "گاز", "تلفن", "قبض").any { n.contains(it) }
        } ?: false
        db.eventDao().upsert(
            CalendarEvent(
                epochDay = e.epochDay, jDate = e.jDate,
                type = if (isBill) EventType.BILL else EventType.EXPENSE,
                refId = e.id, title = e.title, amount = e.amount,
                note = e.description, createdAt = e.createdAt.ifZeroNow()
            )
        )
    }

    // ---------- payments ----------
    /** Save payment; optionally register an inflow in the bank account; always logs a calendar event.
     *  [receipt] carries the picked receipt image (gallery uri / camera file / remove flag). */
    fun savePayment(p: Payment, toBank: Boolean = false, receipt: ReceiptPick = ReceiptPick()) = viewModelScope.launch {
        var x = p
        if (receipt.remove) {
            deleteReceiptFile(x.receiptPath)
            x = x.copy(receiptPath = null)
        }
        if (receipt.cameraRel != null) {
            if (x.receiptPath != null && x.receiptPath != receipt.cameraRel) deleteReceiptFile(x.receiptPath)
            x = x.copy(receiptPath = receipt.cameraRel)
        } else if (receipt.uri != null) {
            val rel = saveReceipt(receipt.uri)
            if (rel != null) {
                if (x.receiptPath != null && x.receiptPath != rel) deleteReceiptFile(x.receiptPath)
                x = x.copy(receiptPath = rel)
            }
        }
        val id = db.payDao().upsert(x)
        x = x.copy(id = id)
        val unit = db.unitDao().listOnce().firstOrNull { it.id == x.unitId }
        val title = "پرداخت واحد " + (unit?.number ?: "؟")
        db.eventDao().deleteRef(EventType.PAYMENT, id)
        db.eventDao().upsert(
            CalendarEvent(
                epochDay = x.epochDay, jDate = x.jDate,
                type = EventType.PAYMENT, refId = id, unitId = x.unitId,
                title = title, amount = x.amount, note = x.note,
                createdAt = x.createdAt.ifZeroNow()
            )
        )
        if (toBank) {
            db.bankDao().deleteTxRef(BankTxSource.PAYMENT, id)
            db.bankDao().insertTx(
                BankTx(
                    epochDay = x.epochDay, jDate = x.jDate,
                    kind = BankTxKind.DEPOSIT, source = BankTxSource.PAYMENT, refId = id,
                    title = title, amount = x.amount, note = x.note,
                    createdAt = System.currentTimeMillis()
                )
            )
        } else {
            db.bankDao().deleteTxRef(BankTxSource.PAYMENT, id)
        }
    }

    fun deletePayment(p: Payment) = viewModelScope.launch {
        db.payDao().delete(p.id)
        db.eventDao().deleteRef(EventType.PAYMENT, p.id)
        db.bankDao().deleteTxRef(BankTxSource.PAYMENT, p.id)
        deleteReceiptFile(p.receiptPath)
    }

    // ---------- other income ----------
    fun saveIncome(i: OtherIncome) = viewModelScope.launch { db.incomeDao().upsert(i) }

    fun deleteIncome(id: Long) = viewModelScope.launch { db.incomeDao().delete(id) }

    // ---------- bank ----------
    fun saveBankAccount(a: BankAccount) = viewModelScope.launch { db.bankDao().upsert(a) }

    fun saveBankTx(t: BankTx) = viewModelScope.launch { db.bankDao().insertTx(t) }

    fun deleteBankTx(id: Long) = viewModelScope.launch { db.bankDao().deleteTx(id) }

    // ---------- calendar events (manual) ----------
    fun saveEvent(e: CalendarEvent) = viewModelScope.launch { db.eventDao().upsert(e) }

    fun deleteEvent(id: Long) = viewModelScope.launch { db.eventDao().delete(id) }

    // ---------- charge periods ----------
    fun savePeriod(p: ChargePeriod) = viewModelScope.launch { db.periodDao().upsert(p) }

    fun deletePeriod(id: Long) = viewModelScope.launch { db.periodDao().delete(id) }

    // ---------- fixed charge ----------
    fun saveFixedCharge(f: FixedCharge) = viewModelScope.launch { db.fixedDao().upsert(f) }

    fun deleteFixedCharge(id: Long) = viewModelScope.launch { db.fixedDao().delete(id) }

    // ---------- basic expenses ----------
    fun saveBasic(b: BasicExpense, receiptUri: Uri?) = viewModelScope.launch {
        val id = db.basicDao().upsert(b)
        if (receiptUri != null) {
            val rel = saveReceipt(receiptUri)
            if (rel != null) db.basicDao().upsert(b.copy(id = id, receiptPath = rel))
        }
    }

    fun updateBasic(b: BasicExpense, receiptUri: Uri?) = viewModelScope.launch {
        val old = db.basicDao().listAll().firstOrNull { it.id == b.id }
        var x = b
        if (receiptUri != null) {
            val rel = saveReceipt(receiptUri)
            if (rel != null) x = b.copy(receiptPath = rel)
        }
        val oldRel = old?.receiptPath
        if (oldRel != null && oldRel != x.receiptPath) deleteReceiptFile(oldRel)
        db.basicDao().upsert(x)
    }

    fun markBasicPaid(b: BasicExpense, receiptUri: Uri?) = viewModelScope.launch {
        var x = b
        if (receiptUri != null) {
            val rel = saveReceipt(receiptUri)
            if (rel != null) {
                if (x.receiptPath != null && x.receiptPath != rel) deleteReceiptFile(x.receiptPath)
                x = x.copy(receiptPath = rel)
            }
        }
        db.basicDao().upsert(x)
    }

    fun unmarkBasicPaid(b: BasicExpense) = viewModelScope.launch {
        db.basicDao().upsert(b.copy(paid = false, paidEpoch = 0, paidJ = ""))
    }

    fun deleteBasic(b: BasicExpense) = viewModelScope.launch {
        db.basicDao().delete(b.id)
        deleteReceiptFile(b.receiptPath)
    }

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
        db.eventDao().deleteAll()
        db.bankDao().deleteAllTxs()
        db.fixedDao().deleteAll()
        db.basicDao().deleteAll()
        db.bankDao().upsert(BankAccount(id = 1))
        db.settingsDao().upsert(Settings(id = 1))
        db.insDao().upsert(InsurancePolicy(id = 1))
    }

    // ---------- receipts ----------
    /**
     * ذخیره تصویر رسید انتخاب‌شده از گالری در حافظه برنامه.
     * تصاویر بزرگ برای جلوگیری از کرش کمبود حافظه (هنگام مشاهده/چاپ) به حداکثر ۱۶۰۰ پیکسل کاهش داده می‌شوند.
     */
    suspend fun saveReceipt(uri: Uri): String? = withContext(Dispatchers.IO) {
        val ctx = getApplication<Application>()
        val dir = File(ctx.filesDir, "receipts")
        if (!dir.exists()) dir.mkdirs()
        val f = File(dir, System.currentTimeMillis().toString() + "_r.jpg")
        try {
            val saved = saveDownscaled(ctx, uri, f)
            if (saved && f.exists() && f.length() > 0L) "receipts/" + f.name
            else {
                f.delete()
                null
            }
        } catch (t: Throwable) {
            try { f.delete() } catch (e: Exception) { }
            null
        }
    }

    /** کاهش اندازه تصویر و ذخیره به‌صورت JPEG؛ در صورت عدم پشتیبانی، کپی خام فایل */
    private fun saveDownscaled(ctx: Context, uri: Uri, f: File): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val okBounds = try {
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            true
        } catch (t: Throwable) {
            false
        }
        if (okBounds && bounds.outWidth > 0 && bounds.outHeight > 0) {
            val maxDim = 1600
            var sample = 1
            var w = bounds.outWidth
            var h = bounds.outHeight
            while (w / 2 >= maxDim || h / 2 >= maxDim) {
                sample *= 2
                w /= 2
                h /= 2
            }
            try {
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                if (bmp != null) {
                    val rotated = applyExifRotation(ctx, uri, bmp)
                    f.outputStream().use { out -> rotated.compress(Bitmap.CompressFormat.JPEG, 85, out) }
                    if (rotated !== bmp) bmp.recycle()
                    return true
                }
            } catch (t: Throwable) {
                // در ادامه کپی خام انجام می‌شود
            }
        }
        // کپی خام: برای فایل‌های غیرتصویری یا شکست رمزگشایی
        return try {
            ctx.contentResolver.openInputStream(uri)?.use { ins ->
                f.outputStream().use { outs -> ins.copyTo(outs) }
            } != null
        } catch (t: Throwable) {
            false
        }
    }

    /** اصلاح جهت تصویر بر اساس اطلاعات EXIF گالری */
    private fun applyExifRotation(ctx: Context, uri: Uri, bmp: Bitmap): Bitmap {
        return try {
            val orientation = ctx.contentResolver.openInputStream(uri)?.use { ins ->
                ExifInterface(ins).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) bmp
            else {
                val m = Matrix()
                m.postRotate(degrees)
                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }
        } catch (t: Throwable) {
            bmp
        }
    }

    /** Delete a receipt file stored under filesDir ("receipts/...") */
    fun deleteReceiptFile(rel: String?) {
        if (rel.isNullOrBlank()) return
        try {
            val f = File(getApplication<Application>().filesDir, rel)
            if (f.exists()) f.delete()
        } catch (e: Exception) {
        }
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

    /** اجرای روزانه موتور خودکارسازی (ساخت دوره شارژ ماه جاری و رخداد هزینه‌های دائمی) */
    private fun scheduleAutomation() {
        try {
            val ctx = getApplication<Application>()
            val wm = WorkManager.getInstance(ctx)
            val req = PeriodicWorkRequestBuilder<AutomationWorker>(24, TimeUnit.HOURS).build()
            wm.enqueueUniquePeriodicWork("charge_automation", ExistingPeriodicWorkPolicy.KEEP, req)
        } catch (e: Exception) {
        }
    }

    private fun Long.ifZeroNow(): Long = if (this <= 0L) System.currentTimeMillis() else this
}
