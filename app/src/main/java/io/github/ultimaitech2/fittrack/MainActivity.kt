package io.github.ultimaitech2.fittrack

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ultimaitech2.fittrack.data.LegacyImport
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.rest.RestTimerNotifications
import io.github.ultimaitech2.fittrack.ui.AppEnv
import io.github.ultimaitech2.fittrack.ui.LockScreenAccess
import io.github.ultimaitech2.fittrack.ui.LockScreenStatus
import io.github.ultimaitech2.fittrack.ui.PermissionState
import io.github.ultimaitech2.fittrack.ui.FitTrackApp
import io.github.ultimaitech2.fittrack.ui.theme.FitTrackTheme
import io.github.ultimaitech2.fittrack.ui.theme.isDarkTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    /** False while data from the version before 2.0 is still being read. */
    private var ready by mutableStateOf(true)

    private var afterPermission: (() -> Unit)? = null
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        afterPermission?.invoke()
        afterPermission = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = application as FitTrackApplication

        if (savedInstanceState == null && LegacyImport.needed(this, app.store)) {
            ready = false
            LegacyImport.read(
                this,
                done = { state ->
                    if (state != null) app.store.dispatch(Action.Replace(state))
                    LegacyImport.markDone(this)
                    ready = true
                },
                // Start empty for now; the import is tried again at the next start.
                failed = { ready = true },
            )
        }
        // Keeps the splash screen up for the short moment the import usually takes.
        splash.setKeepOnScreenCondition { !ready }

        app.restTimer.onFirstStart = { askForNotificationsOnce() }

        val env = AppEnv(app.store, app.restTimer, lockScreen)
        setContent {
            val state by app.store.state.collectAsStateWithLifecycle()
            val rest by app.restTimer.rest.collectAsStateWithLifecycle()
            val dark = isDarkTheme(state.settings.theme)
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            // Keep the screen on while a rest counts down, so the phone does not
            // lock in the middle of it. Released when the rest ends.
            LaunchedEffect(rest?.endsAt) {
                val endsAt = rest?.endsAt
                if (endsAt != null && endsAt > System.currentTimeMillis()) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    delay(endsAt - System.currentTimeMillis())
                }
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            FitTrackTheme(state.settings.theme) {
                FitTrackApp(env, ready)
            }
        }
    }

    private val prefs get() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Whether Android still shows its own prompt for the notification permission. */
    private fun canPrompt(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            (!prefs.getBoolean(ASKED, false) || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))

    private fun requestNotifications(then: () -> Unit = {}) {
        prefs.edit().putBoolean(ASKED, true).apply()
        afterPermission = then
        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** Asks for the notification permission at the first rest, once per install. */
    private fun askForNotificationsOnce() {
        if (!prefs.getBoolean(ASKED, false) && canPrompt()) requestNotifications()
    }

    private val lockScreen = object : LockScreenAccess {
        override fun status() = LockScreenStatus(
            notifications = when {
                RestTimerNotifications.notificationsAllowed(this@MainActivity) -> PermissionState.GRANTED
                canPrompt() -> PermissionState.PROMPT
                else -> PermissionState.DENIED
            },
            exactAlarms = RestTimerNotifications.canScheduleExact(this@MainActivity),
        )

        override fun allowNotifications(then: () -> Unit) {
            if (canPrompt()) return requestNotifications(then)
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            }
            open(intent)
        }

        override fun allowExactAlarms() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
            open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
        }

        private fun open(intent: Intent) {
            try {
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }
    }

    override fun onDestroy() {
        val app = application as FitTrackApplication
        app.restTimer.onFirstStart = null
        super.onDestroy()
    }

    companion object {
        const val PREFS = "app"
        const val ASKED = "notifications_asked"
    }
}
