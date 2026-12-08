package io.github.ultimaitech2.fittrack.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.ultimaitech2.fittrack.domain.currentWeekKey
import io.github.ultimaitech2.fittrack.domain.todayDateKey

/** A value of the calendar, read again whenever the app comes back to the foreground. */
@Composable
private fun rememberCalendar(read: () -> String): String {
    var value by remember { mutableStateOf(read()) }
    LifecycleResumeEffect(Unit) {
        value = read()
        onPauseOrDispose {}
    }
    return value
}

/** The current ISO week key ("2026-W49"). */
@Composable
fun rememberCurrentWeek(): String = rememberCalendar(::currentWeekKey)

/** Today's date key ("2026-12-08"). */
@Composable
fun rememberToday(): String = rememberCalendar(::todayDateKey)
