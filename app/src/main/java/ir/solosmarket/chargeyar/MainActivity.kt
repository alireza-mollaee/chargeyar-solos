package ir.solosmarket.chargeyar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import ir.solosmarket.chargeyar.ui.AppRoot
import ir.solosmarket.chargeyar.ui.LockGate
import ir.solosmarket.chargeyar.ui.SolosTheme

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 11)
        }
        setContent {
            SolosTheme {
                LockGate {
                    AppRoot()
                }
            }
        }
    }
}
