package ir.solosmarket.chargeyar.remind

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ir.solosmarket.chargeyar.data.AppDatabase
import ir.solosmarket.chargeyar.logic.Automation

/** اجرای روزانه خودکارسازی: ساخت دوره شارژ ماه جاری و رخدادهای هزینه‌های دائمی */
class AutomationWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        return try {
            Automation.run(AppDatabase.get(applicationContext))
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
