package io.github.ultimaitech2.fittrack.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.ultimaitech2.fittrack.data.Store
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.domain.FIVE_DAY_SPLIT
import io.github.ultimaitech2.fittrack.domain.addWeeks
import io.github.ultimaitech2.fittrack.domain.currentWeekKey
import io.github.ultimaitech2.fittrack.domain.dateKeyFromIndex
import io.github.ultimaitech2.fittrack.domain.dayIndex
import io.github.ultimaitech2.fittrack.domain.isoTimestamp
import io.github.ultimaitech2.fittrack.domain.templateDays
import io.github.ultimaitech2.fittrack.domain.todayDateKey
import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.BodyWeightEntry
import io.github.ultimaitech2.fittrack.model.Plan
import io.github.ultimaitech2.fittrack.model.Session
import io.github.ultimaitech2.fittrack.model.SetEntry
import io.github.ultimaitech2.fittrack.model.Settings
import io.github.ultimaitech2.fittrack.model.Theme
import io.github.ultimaitech2.fittrack.model.WeightUnit
import io.github.ultimaitech2.fittrack.model.sessionKey
import io.github.ultimaitech2.fittrack.rest.Rest
import io.github.ultimaitech2.fittrack.rest.RestPlatform
import io.github.ultimaitech2.fittrack.rest.RestTimer
import io.github.ultimaitech2.fittrack.ui.theme.FitTrackTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Every screen with realistic data, in both themes, at 320dp and at 200 % text.
 * Run `./gradlew recordRoborazziDebug`; the images land in app/build/outputs/roborazzi.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h2600dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    private val week = currentWeekKey()

    private fun plan() = run {
        var n = 0
        templateDays(FIVE_DAY_SPLIT) { "id${++n}" }
    }

    private fun dayId(i: Int) = plan()[i].id

    private fun seeded(theme: Theme, unit: WeightUnit = WeightUnit.KG): AppState {
        val days = plan()
        val sessions = LinkedHashMap<String, Session>()
        // Ten weeks of training, the weights slowly rising, this week half done.
        for (back in 9 downTo 0) {
            val weekKey = addWeeks(week, -back)
            val trainedDays = if (back == 0) days.take(2) else if (back == 4) days.take(3) else days
            for ((d, day) in trainedDays.withIndex()) {
                val entries = LinkedHashMap<String, List<SetEntry>>()
                for ((e, ex) in day.exercises.withIndex()) {
                    if (back == 0 && d == 1 && e > 2) continue
                    val base = 20.0 + e * 7.5 + d * 5
                    val kg = base + (9 - back) * 2.5
                    val reps = 8.0 + ((back + e) % 4)
                    entries[ex.id] = List(ex.targetSets) { s -> SetEntry(if (ex.bodyweight) null else kg, reps - s.coerceAtMost(1)) }
                }
                sessions[sessionKey(weekKey, day.id)] = Session(weekKey, day.id, isoTimestamp(1_700_000_000_000L + back), entries)
            }
        }
        val today = dayIndex(todayDateKey())
        val weights = (0 until 14).map { i -> BodyWeightEntry(dateKeyFromIndex(today - 60 + i * 4.toLong() + 8), 82.4 - i * 0.3) }
            .filter { dayIndex(it.date) <= today }
        return AppState(
            plan = Plan(days),
            sessions = sessions,
            archived = emptyList(),
            bodyWeights = weights,
            settings = Settings(unit = unit, theme = theme),
        )
    }

    private object Platform : RestPlatform {
        override fun now() = System.currentTimeMillis()
        override fun mirror(rest: Rest) {}
        override fun cancelMirror() {}
        override fun playSound() {}
    }

    private fun shot(
        name: String,
        state: AppState,
        route: String? = null,
        fontScale: Float = 1f,
        resting: Boolean = false,
        scrollTo: String? = null,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val store = Store(File(tmp.root, "$name.json"), scope, Dispatchers.Unconfined)
        store.dispatch(Action.Replace(state))
        val timer = RestTimer(Platform, scope) { false }
        if (resting) timer.start(90, "Bench press")
        val env = AppEnv(store, timer, lockScreen = null)
        compose.setContent {
            FitTrackTheme(state.settings.theme) { FitTrackApp(env, ready = true, initialRoute = route) }
        }
        compose.waitForIdle()
        if (scrollTo != null) {
            compose.onAllNodesWithText(scrollTo).onFirst().performScrollTo()
            compose.waitForIdle()
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val firstDay get() = dayId(0)

    @Test fun progressLight() = shot("progress-light", seeded(Theme.LIGHT))
    @Test fun progressDark() = shot("progress-dark", seeded(Theme.DARK))
    @Test fun progressEmpty() = shot("progress-empty", AppState(Plan(emptyList()), emptyMap(), emptyList(), emptyList(), Settings(theme = Theme.LIGHT)))
    @Test fun logLight() = shot("log-light", seeded(Theme.LIGHT), Routes.LOG)
    @Test fun logDayLight() = shot("logday-light", seeded(Theme.LIGHT), Routes.logDay(week, firstDay), resting = true)
    @Test fun logDayDark() = shot("logday-dark", seeded(Theme.DARK, WeightUnit.LB), Routes.logDay(week, dayId(1)))
    @Test fun planLight() = shot("plan-light", seeded(Theme.LIGHT), Routes.PLAN)
    @Test fun exerciseLight() = shot("exercise-light", seeded(Theme.LIGHT), Routes.exercise("barbell bench press"))
    @Test fun exerciseDark() = shot("exercise-dark", seeded(Theme.DARK), Routes.exercise("barbell bench press"))
    @Test fun bodyLight() = shot("body-light", seeded(Theme.LIGHT), Routes.BODY)
    @Test fun settingsDark() = shot("settings-dark", seeded(Theme.DARK), Routes.SETTINGS)

    @Config(qualifiers = "w320dp-h2600dp-xhdpi")
    @Test fun narrowLogDay() = shot("narrow-logday", seeded(Theme.LIGHT), Routes.logDay(week, firstDay), resting = true)

    @Config(qualifiers = "w320dp-h2600dp-xhdpi")
    @Test fun narrowProgress() = shot("narrow-progress", seeded(Theme.LIGHT))

    @Config(qualifiers = "w360dp-h4000dp-xhdpi")
    @Test fun largeTextLogDay() = shot("large-logday", seeded(Theme.LIGHT), Routes.logDay(week, firstDay), fontScale = 2f, resting = true)

    @Config(qualifiers = "w360dp-h4000dp-xhdpi")
    @Test fun largeTextProgress() = shot("large-progress", seeded(Theme.DARK), fontScale = 2f)

    @Config(qualifiers = "w360dp-h4000dp-xhdpi")
    @Test fun largeTextPlan() = shot("large-plan", seeded(Theme.LIGHT), Routes.PLAN, fontScale = 2f)

    // Google Play phone screenshots: 1080 × 1920 px.
    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play1Progress() = shot("play/1-progress", seeded(Theme.LIGHT))

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play1ProgressDark() = shot("play/1-progress-dark", seeded(Theme.DARK))

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play2Log() = shot("play/2-log", seeded(Theme.LIGHT), Routes.logDay(week, firstDay), resting = true)

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play2LogDark() = shot("play/2-log-dark", seeded(Theme.DARK), Routes.logDay(week, firstDay), resting = true)

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play3Wow() = shot("play/3-week-over-week", seeded(Theme.LIGHT), Routes.exercise("barbell bench press"), scrollTo = "Heaviest set, week over week")

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play3WowDark() = shot("play/3-week-over-week-dark", seeded(Theme.DARK), Routes.exercise("barbell bench press"), scrollTo = "Heaviest set, week over week")

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play4Volume() = shot("play/4-volume", seeded(Theme.LIGHT), scrollTo = "Weekly volume")

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play4VolumeDark() = shot("play/4-volume-dark", seeded(Theme.DARK), scrollTo = "Weekly volume")

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play5Plan() = shot("play/5-plan", seeded(Theme.LIGHT), Routes.PLAN)

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun play5PlanDark() = shot("play/5-plan-dark", seeded(Theme.DARK), Routes.PLAN)
}
