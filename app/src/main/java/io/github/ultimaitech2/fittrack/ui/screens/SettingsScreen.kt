package io.github.ultimaitech2.fittrack.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.ultimaitech2.fittrack.BuildConfig
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.domain.BackupException
import io.github.ultimaitech2.fittrack.domain.parseBackup
import io.github.ultimaitech2.fittrack.domain.serialize
import io.github.ultimaitech2.fittrack.domain.sessionTrained
import io.github.ultimaitech2.fittrack.domain.todayDateKey
import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.Theme
import io.github.ultimaitech2.fittrack.model.WeightUnit
import io.github.ultimaitech2.fittrack.ui.LocalEnv
import io.github.ultimaitech2.fittrack.ui.LockScreenAccess
import io.github.ultimaitech2.fittrack.ui.LockScreenStatus
import io.github.ultimaitech2.fittrack.ui.Nav
import io.github.ultimaitech2.fittrack.ui.Page
import io.github.ultimaitech2.fittrack.ui.PermissionState
import io.github.ultimaitech2.fittrack.ui.appState
import io.github.ultimaitech2.fittrack.ui.components.ButtonKind
import io.github.ultimaitech2.fittrack.ui.components.Card
import io.github.ultimaitech2.fittrack.ui.components.CardNote
import io.github.ultimaitech2.fittrack.ui.components.CardTitle
import io.github.ultimaitech2.fittrack.ui.components.CheckRow
import io.github.ultimaitech2.fittrack.ui.components.ConfirmSheet
import io.github.ultimaitech2.fittrack.ui.components.FitButton
import io.github.ultimaitech2.fittrack.ui.components.FitIcon
import io.github.ultimaitech2.fittrack.ui.components.Icon
import io.github.ultimaitech2.fittrack.ui.components.Notice
import io.github.ultimaitech2.fittrack.ui.components.PageHead
import io.github.ultimaitech2.fittrack.ui.components.RestSelect
import io.github.ultimaitech2.fittrack.ui.components.Segmented
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val UNITS = listOf(WeightUnit.KG to "Kilograms", WeightUnit.LB to "Pounds")
private val THEMES = listOf(Theme.SYSTEM to "Automatic", Theme.LIGHT to "Light", Theme.DARK to "Dark")

private fun countWorkouts(s: AppState) = s.sessions.values.count(::sessionTrained)
private fun countExercises(s: AppState) = s.plan.days.sumOf { it.exercises.size }

/** Writes the backup into the app's cache, where the share sheet can hand it on. */
private fun backupUri(context: Context, json: String): Uri {
    val dir = File(context.cacheDir, "backups").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, "fittrack-backup-${todayDateKey()}.json")
    file.writeText(json)
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/** Whether the lock-screen countdown and the on-time vibration can work. */
@Composable
private fun LockScreenStatusBlock(access: LockScreenAccess) {
    var status by remember { mutableStateOf<LockScreenStatus?>(null) }
    // Read again when coming back from Android's settings screens.
    LifecycleResumeEffect(access) {
        status = access.status()
        onPauseOrDispose {}
    }
    val s = status ?: return
    val c = Fit.colors
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        @Composable
        fun line(ok: Boolean, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (ok) FitIcon.Check else FitIcon.Info, c.text2, size = 16.dp, modifier = Modifier.padding(top = 3.dp))
            Text(text, style = FitType.note, color = c.text2)
        }
        val granted = s.notifications == PermissionState.GRANTED
        line(granted, if (granted) "The countdown shows on the lock screen." else "Notifications are off, so the countdown can’t show on the lock screen.")
        if (!granted) FitButton("Allow notifications", { access.allowNotifications { status = access.status() } })
        line(
            s.exactAlarms,
            if (s.exactAlarms) "The vibration comes on time, also when the phone is locked."
            else "Without “Alarms & reminders”, Android may vibrate a little late when the phone is locked.",
        )
        if (!s.exactAlarms) FitButton("Allow alarms & reminders", access::allowExactAlarms)
    }
}

@Composable
fun SettingsScreen(@Suppress("UNUSED_PARAMETER") nav: Nav) {
    val env = LocalEnv.current
    val state = appState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<AppState?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Message?>(null) }

    val share = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        message = Message(true, "Backup handed over. Check that it arrived where you sent it.")
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                } ?: throw java.io.IOException("No content")
                pending = parseBackup(text)
                null
            } catch (e: BackupException) {
                Message(false, e.message ?: "This file could not be read.")
            } catch (e: Exception) {
                Message(false, "This file could not be read.")
            }
        }
    }

    fun exportBackup() {
        scope.launch {
            try {
                val uri = withContext(Dispatchers.IO) { backupUri(context, serialize(state)) }
                val send = Intent(Intent.ACTION_SEND)
                    .setType("application/json")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .putExtra(Intent.EXTRA_TITLE, uri.lastPathSegment)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                send.clipData = ClipData.newRawUri(null, uri)
                share.launch(Intent.createChooser(send, "Save backup"))
            } catch (e: Exception) {
                message = Message(false, "The backup could not be shared.")
            }
        }
    }

    Page {
        PageHead("Settings")

        Card {
            CardTitle("Weight unit")
            Segmented(UNITS, state.settings.unit, { u -> env.dispatch(Action.SetSettings { it.copy(unit = u) }) }, modifier = Modifier.padding(top = 10.dp))
            CardNote("Changes how weights are shown and entered. Your logged numbers are converted, not lost.", Modifier.padding(top = 6.dp))
        }

        Card {
            CardTitle("Appearance")
            Segmented(THEMES, state.settings.theme, { t -> env.dispatch(Action.SetSettings { it.copy(theme = t) }) }, modifier = Modifier.padding(top = 10.dp))
        }

        Card {
            CardTitle("Rest timer")
            CardNote("Starts when you enter the reps of a set in this week's log, and counts down above the tab bar. An exercise can have its own time in the plan.")
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RestSelect(state.settings.restSeconds, { s -> env.dispatch(Action.SetSettings { it.copy(restSeconds = s ?: 0) }) }, label = "Rest between sets")
                CheckRow(
                    state.settings.restSound,
                    { on -> env.dispatch(Action.SetSettings { it.copy(restSound = on) }) },
                    "Play a short tone when the rest is over. The phone also vibrates where it can.",
                )
            }
            env.lockScreen?.let { LockScreenStatusBlock(it) }
        }

        Card {
            CardTitle("Backup")
            val days = state.plan.days.size
            CardNote(
                "Your data lives only in this app on this device: $days ${plural(days, "day", "days")}, ${countExercises(state)} exercises, " +
                    "${countWorkouts(state)} logged workouts. Export a backup now and then, and use it to move to a new phone.",
            )
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FitButton("Export backup", ::exportBackup, icon = FitIcon.Download)
                FitButton("Import backup", { pick.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }, icon = FitIcon.Upload)
            }
            message?.let { Notice(it.text, it.ok, Modifier.padding(top = 12.dp)) }
        }

        Card {
            CardTitle("App version")
            CardNote("Version ${BuildConfig.VERSION_NAME}. Updates come from the Google Play Store.")
        }

        Card {
            CardTitle("Delete everything")
            CardNote("Removes your plan, every logged workout and your body weight entries from this device.")
            FitButton("Delete all data", { confirmReset = true }, kind = ButtonKind.DANGER_QUIET, icon = FitIcon.Trash, modifier = Modifier.padding(top = 8.dp))
        }
    }

    pending?.let { p ->
        val days = p.plan.days.size
        ConfirmSheet(
            title = "Replace your data?",
            message = "The backup contains $days ${plural(days, "day", "days")}, ${countExercises(p)} exercises and ${countWorkouts(p)} logged workouts. It replaces everything currently on this device.",
            confirmLabel = "Replace with backup",
            onConfirm = {
                env.dispatch(Action.Replace(p))
                message = Message(true, "Backup imported.")
            },
            onClose = { pending = null },
        )
    }

    if (confirmReset) {
        ConfirmSheet(
            title = "Delete all data?",
            message = "Your plan, all logged workouts and your body weight entries will be removed from this device. This cannot be undone. Export a backup first if you might want them back.",
            confirmLabel = "Delete everything",
            onConfirm = {
                env.dispatch(Action.Reset)
                message = Message(true, "All data deleted.")
            },
            onClose = { confirmReset = false },
        )
    }
}
