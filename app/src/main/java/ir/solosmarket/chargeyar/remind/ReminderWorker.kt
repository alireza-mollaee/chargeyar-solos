package ir.solosmarket.chargeyar.remind

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ir.solosmarket.chargeyar.R
import ir.solosmarket.chargeyar.data.AppDatabase
import ir.solosmarket.chargeyar.logic.Split
import ir.solosmarket.chargeyar.util.Fmt
import ir.solosmarket.chargeyar.util.Jalali

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        return try {
            val day = inputData.getInt("day", 1)
            val j = Jalali.fromEpoch(System.currentTimeMillis())
            if (j[2] != day) return Result.success()
            val db = AppDatabase.get(applicationContext)
            val units = db.unitDao().listOnce()
            if (units.isEmpty()) return Result.success()
            val st = db.settingsDao().getOnce()
            val debt = Split.overallDebt(
                db.periodDao().listOnce(),
                units,
                db.expenseDao().listAll(),
                db.catDao().listOnce(),
                db.payDao().listOnce(),
                st?.fixedChargeOn ?: false,
                db.fixedDao().listOnce()
            )
            val debtors = debt.values.count { it > 0 }
            if (debtors == 0) return Result.success()
            showNotification(debtors)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun showNotification(debtors: Int) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("remind", "یادآوری شارژ", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val n = NotificationCompat.Builder(applicationContext, "remind")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("یادآوری شارژ ساختمان")
            .setContentText(
                "شما " + Fmt.toFa(debtors.toString()) + " واحد بدهکار دارید؛ در «شارژیار سولوس» وضعیت بدهی‌ها را ببینید."
            )
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(2001, n)
        } catch (e: SecurityException) {
            // notification permission not granted
        }
    }
}
