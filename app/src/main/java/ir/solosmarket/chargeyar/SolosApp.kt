package ir.solosmarket.chargeyar

import android.app.Application
import ir.solosmarket.chargeyar.data.AppDatabase

class SolosApp : Application() {

    override fun onCreate() {
        super.onCreate()
        AppDatabase.get(this)
    }
}
