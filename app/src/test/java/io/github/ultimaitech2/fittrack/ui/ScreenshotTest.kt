package io.github.ultimaitech2.fittrack.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.ultimaitech2.fittrack.data.Store
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.Plan
import io.github.ultimaitech2.fittrack.model.Settings
import io.github.ultimaitech2.fittrack.model.Theme
import io.github.ultimaitech2.fittrack.model.WeightUnit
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
 * Every screen with realistic data (SampleData), in both themes, at 320dp and at 200 % text,
 * plus the Google Play phone screenshots (play/, 1080 × 1920 px).
 * Run `./gradlew recordRoborazziDebug`; the images land in app/build/outputs/roborazzi.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h2600dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    private val week = SampleData.week
    private fun dayId(i: Int) = SampleData.dayId(i)
    private fun seeded(theme: Theme, unit: WeightUnit = WeightUnit.KG) = SampleData.state(theme, unit)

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
            // Scroll the page so that this text sits near the top of the screen.
            // positionInRoot, not boundsInRoot: the bounds are clipped to the screen.
            val top = compose.onAllNodesWithText(scrollTo).onFirst().fetchSemanticsNode().positionInRoot.y
            val wanted = with(compose.density) { 56.dp.toPx() }
            compose.onAllNodes(hasScrollAction()).onFirst()
                .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, top - wanted) }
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
