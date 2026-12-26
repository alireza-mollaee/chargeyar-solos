package ir.solosmarket.chargeyar.ui

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.core.content.ContextCompat

/** PIN + biometric lock preferences (kept outside the database on purpose) */
object LockStore {

    private const val PREFS = "chargeyar_lock"
    private const val KEY_ON = "lock_on"
    private const val KEY_PIN = "pin_hash"
    private const val KEY_BIO = "bio_on"

    private fun p(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(ctx: Context): Boolean = p(ctx).getBoolean(KEY_ON, false)

    fun setEnabled(ctx: Context, v: Boolean) {
        p(ctx).edit().putBoolean(KEY_ON, v).apply()
        if (!v) setBio(ctx, false)
    }

    fun pinSet(ctx: Context): Boolean = p(ctx).contains(KEY_PIN)

    fun checkPin(ctx: Context, pin: String): Boolean =
        p(ctx).getString(KEY_PIN, "") == sha(pin)

    fun savePin(ctx: Context, pin: String) {
        p(ctx).edit().putString(KEY_PIN, sha(pin)).apply()
        setEnabled(ctx, true)
    }

    fun bioOn(ctx: Context): Boolean = p(ctx).getBoolean(KEY_BIO, false)

    fun setBio(ctx: Context, v: Boolean) {
        p(ctx).edit().putBoolean(KEY_BIO, v).apply()
    }

    fun bioAvailable(ctx: Context): Boolean =
        BiometricManager.from(ctx)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS

    private fun sha(s: String): String = try {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.digest((s + "|solos-market-ir").toByteArray())
            .joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        s
    }
}

/** Gate around the whole app: shows LockScreen when the lock is enabled */
@Composable
fun LockGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    var unlocked by remember {
        mutableStateOf(!LockStore.enabled(ctx) || !LockStore.pinSet(ctx))
    }
    if (unlocked) content() else LockScreen(onUnlock = { unlocked = true })
}

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val bioReady = remember { LockStore.bioOn(ctx) && LockStore.bioAvailable(ctx) }

    fun tryUnlock() {
        if (LockStore.checkPin(ctx, pin)) {
            error = false
            onUnlock()
        } else {
            error = true
        }
    }

    LaunchedEffect(bioReady) {
        if (bioReady) {
            val act = ctx as? FragmentActivity
            if (act != null) {
                showBiometric(act, onOk = onUnlock)
            }
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "شارژیار سولوس",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "برای ورود، گذرواژه برنامه را وارد کنید",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = {
                    pin = it.filter { c -> c in '0'..'9' }.take(8)
                    error = false
                },
                label = { Text("گذرواژه") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                isError = error,
                supportingText = if (error) {
                    { Text("گذرواژه نادرست است", color = MaterialTheme.colorScheme.error) }
                } else null,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { tryUnlock() },
                enabled = pin.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("ورود") }
            if (bioReady) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val act = ctx as? FragmentActivity
                        if (act != null) showBiometric(act, onOk = onUnlock)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("ورود با اثر انگشت / چهره")
                }
            }
        }
    }
}

private fun showBiometric(activity: FragmentActivity, onOk: () -> Unit) {
    val pm = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onOk()
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("ورود به شارژیار سولوس")
        .setSubtitle("اثر انگشت یا چهره خود را بررسی کنید")
        .setNegativeButtonText("ورود با گذرواژه")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        .build()
    pm.authenticate(info)
}

/** Dialog to set (or change) the app password from Settings */
@Composable
fun PinSetupDialog(
    title: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    val ok = p1.length in 4..8 && p1 == p2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "گذرواژه باید ۴ تا ۸ رقم باشد (فقط عدد). آن را جایی یادداشت کنید؛ در صورت فراموشی باید همهٔ داده‌های برنامه پاک شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = p1,
                    onValueChange = { p1 = it.filter { c -> c in '0'..'9' }.take(8) },
                    label = { Text("گذرواژه جدید") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = p2,
                    onValueChange = { p2 = it.filter { c -> c in '0'..'9' }.take(8) },
                    label = { Text("تکرار گذرواژه") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = p2.length >= p1.length && p1 != p2,
                    supportingText = if (p2.length >= p1.length && p1 != p2) {
                        { Text("دو گذرواژه یکسان نیستند", color = MaterialTheme.colorScheme.error) }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(enabled = ok, onClick = { onSave(p1) }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
