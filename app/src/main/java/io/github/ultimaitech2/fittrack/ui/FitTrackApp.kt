package io.github.ultimaitech2.fittrack.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.ultimaitech2.fittrack.data.Store
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.rest.RestTimer
import io.github.ultimaitech2.fittrack.ui.components.FitIcon
import io.github.ultimaitech2.fittrack.ui.components.Icon
import io.github.ultimaitech2.fittrack.ui.components.RestBar
import io.github.ultimaitech2.fittrack.ui.components.TapBroadcaster
import io.github.ultimaitech2.fittrack.ui.components.pressable
import io.github.ultimaitech2.fittrack.ui.screens.BodyWeightScreen
import io.github.ultimaitech2.fittrack.ui.screens.DashboardScreen
import io.github.ultimaitech2.fittrack.ui.screens.ExerciseScreen
import io.github.ultimaitech2.fittrack.ui.screens.LogDayScreen
import io.github.ultimaitech2.fittrack.ui.screens.LogScreen
import io.github.ultimaitech2.fittrack.ui.screens.PlanScreen
import io.github.ultimaitech2.fittrack.ui.screens.SettingsScreen
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitMotion
import io.github.ultimaitech2.fittrack.ui.theme.FitShapes
import io.github.ultimaitech2.fittrack.ui.theme.FitSpace
import io.github.ultimaitech2.fittrack.ui.theme.FitType

enum class PermissionState { GRANTED, PROMPT, DENIED }

class LockScreenStatus(val notifications: PermissionState, val exactAlarms: Boolean)

/** What the Settings screen needs from the activity to report and fix the lock-screen timer. */
interface LockScreenAccess {
    fun status(): LockScreenStatus
    fun allowNotifications(then: () -> Unit)
    fun allowExactAlarms()
}

/** The app-wide objects a screen works with. */
class AppEnv(val store: Store, val restTimer: RestTimer, val lockScreen: LockScreenAccess?) {
    fun dispatch(action: Action) = store.dispatch(action)
}

val LocalEnv = staticCompositionLocalOf<AppEnv> { error("No AppEnv") }

/** Current app state, recomposing on every change. */
@Composable
fun appState(): AppState {
    val state by LocalEnv.current.store.state.collectAsStateWithLifecycle()
    return state
}

object Routes {
    const val PROGRESS = "progress"
    const val BODY = "body"
    const val LOG = "log"
    const val PLAN = "plan"
    const val SETTINGS = "settings"
    fun exercise(key: String) = "exercise/${Uri.encode(key)}"
    fun log(week: String?) = if (week == null) LOG else "log/$week"
    fun logDay(week: String, dayId: String) = "log/$week/${Uri.encode(dayId)}"
}

/** Moves between screens; `replace` swaps the current screen instead of adding one. */
class Nav(private val controller: NavHostController) {
    fun go(route: String) = controller.navigate(route) { launchSingleTop = true }

    fun replace(route: String) {
        val current = controller.currentBackStackEntry?.destination?.id ?: return go(route)
        controller.navigate(route) {
            popUpTo(current) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun back() {
        if (!controller.popBackStack()) go(Routes.PROGRESS)
    }

    fun tab(route: String) = controller.navigate(route) {
        popUpTo(controller.graph.findStartDestination().id)
        launchSingleTop = true
    }
}

private class Tab(val route: String, val label: String, val icon: FitIcon)

private val TABS = listOf(
    Tab(Routes.PROGRESS, "Progress", FitIcon.Dashboard),
    Tab(Routes.LOG, "Log", FitIcon.Log),
    Tab(Routes.PLAN, "Plan", FitIcon.Plan),
    Tab(Routes.SETTINGS, "Settings", FitIcon.Settings),
)

private fun section(route: String?): String = when {
    route == null -> Routes.PROGRESS
    route.startsWith("exercise") || route == Routes.BODY -> Routes.PROGRESS
    route.startsWith("log") -> Routes.LOG
    else -> route
}

/** How deep a screen sits below its tab: tab roots are 1, their sub-screens 2. */
private fun depth(route: String?): Int = when {
    route == null -> 1
    route.startsWith("exercise") || route == Routes.BODY || route == "log/{week}/{dayId}" -> 2
    else -> 1
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.direction(): Int =
    depth(targetState.destination.route).compareTo(depth(initialState.destination.route))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(): EnterTransition {
    val dir = direction()
    val fade = fadeIn(tween(FitMotion.ENTER, easing = FitMotion.easeOut))
    if (dir == 0) return fade
    return fade + slideInHorizontally(tween(FitMotion.ENTER, easing = FitMotion.easeOut)) { (it * 0.12f * dir).toInt() }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(): ExitTransition {
    val dir = direction()
    val fade = fadeOut(tween(FitMotion.EXIT, easing = FitMotion.easeIn))
    if (dir == 0) return fade
    return fade + slideOutHorizontally(tween(FitMotion.EXIT, easing = FitMotion.easeIn)) { -(it * 0.12f * dir).toInt() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FitTrackApp(env: AppEnv, ready: Boolean, initialRoute: String? = null) {
    val colors = Fit.colors
    CompositionLocalProvider(LocalEnv provides env) {
        TapBroadcaster(Modifier.fillMaxSize().background(colors.bg)) { root ->
            Column(root.imePadding()) {
                val saveFailed by env.store.saveFailed.collectAsStateWithLifecycle()
                if (saveFailed) {
                    Text(
                        "Your last change could not be saved. The phone's storage may be full or blocked.",
                        style = FitType.note.copy(fontWeight = FitType.strong.fontWeight),
                        color = colors.onBad,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.badSolid)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .semantics { liveRegion = LiveRegionMode.Assertive },
                    )
                }
                val controller = rememberNavController()
                val nav = Nav(controller)
                // Opens a screen below Progress, e.g. for the screenshot tests.
                if (ready && initialRoute != null) LaunchedEffect(initialRoute) { nav.go(initialRoute) }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .then(if (saveFailed) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier),
                ) {
                    if (!ready) {
                        Loading()
                    } else {
                        NavHost(
                            controller,
                            startDestination = Routes.PROGRESS,
                            enterTransition = { enter() },
                            exitTransition = { exit() },
                            popEnterTransition = { enter() },
                            popExitTransition = { exit() },
                        ) {
                            composable(Routes.PROGRESS) { DashboardScreen(nav) }
                            composable("exercise/{key}", listOf(navArgument("key") { type = NavType.StringType })) {
                                ExerciseScreen(nav, it.arguments?.getString("key").orEmpty())
                            }
                            composable(Routes.BODY) { BodyWeightScreen(nav) }
                            composable(Routes.LOG) { LogScreen(nav, null) }
                            composable("log/{week}") { LogScreen(nav, it.arguments?.getString("week")) }
                            composable("log/{week}/{dayId}") {
                                LogDayScreen(nav, it.arguments?.getString("week").orEmpty(), it.arguments?.getString("dayId").orEmpty())
                            }
                            composable(Routes.PLAN) { PlanScreen(nav) }
                            composable(Routes.SETTINGS) { SettingsScreen(nav) }
                        }
                    }
                }
                val rest by env.restTimer.rest.collectAsStateWithLifecycle()
                rest?.let { RestBar(it, now = System::currentTimeMillis, onAdd = env.restTimer::add, onStop = env.restTimer::stop) }
                // The keyboard covers the tab bar, as in most Android apps.
                if (!WindowInsets.isImeVisible) {
                    val entry by controller.currentBackStackEntryAsState()
                    TabBar(section(entry?.destination?.route)) { nav.tab(it) }
                }
            }
        }
    }
}

@Composable
private fun Loading() {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(FitSpace.md),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = Fit.colors.primary)
        Text("Loading your data…", style = FitType.body, color = Fit.colors.text2, modifier = Modifier.padding(top = FitSpace.md))
    }
}

@Composable
private fun TabBar(active: String, onSelect: (String) -> Unit) {
    val colors = Fit.colors
    Box(
        Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .drawBehind { drawLine(colors.border, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(Modifier.widthIn(max = FitSpace.maxWidth).fillMaxWidth().padding(horizontal = 4.dp)) {
            TABS.forEach { tab ->
                val on = tab.route == active
                val pill by animateColorAsState(if (on) colors.primary else colors.surface, tween(FitMotion.STATE), label = "tab")
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .pressable(onClick = { onSelect(tab.route) }, pressedScale = 0.94f, role = Role.Tab, label = null)
                        .semantics { selected = on },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.86f)
                            .widthIn(max = 56.dp)
                            .height(30.dp)
                            .clip(FitShapes.control)
                            .background(pill),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(tab.icon, tint = if (on) colors.onPrimary else colors.text2, size = 22.dp)
                    }
                    Text(
                        tab.label,
                        style = FitType.label.copy(fontSize = 12.sp, letterSpacing = FitType.label.letterSpacing / 3),
                        color = if (on) colors.text else colors.text2,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * A screen's scrolling column: page padding, 16dp between sections, no wider
 * than 560dp. The status bar is kept clear at the top.
 */
@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = FitSpace.maxWidth)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(FitSpace.md),
            content = content,
        )
    }
}
