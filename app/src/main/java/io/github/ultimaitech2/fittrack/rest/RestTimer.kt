package io.github.ultimaitech2.fittrack.rest

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class Rest(
    /** Clock time (ms) at which the rest is over. A clock time survives the app being in the background. */
    val endsAt: Long,
    /** Full length in seconds, including any time added. */
    val total: Int,
    /** What the rest follows, usually the exercise name. */
    val label: String,
)

/** A finished timer stays visible this long, counting up, before it goes away by itself. */
const val OVERTIME_MS = 5 * 60_000L
/** Coming back to the app later than this after the end does not sound the alert any more. */
private const val ALERT_WINDOW_MS = 3000L

/** How long the rest between sets of an exercise is. 0 means no timer. */
fun restFor(exerciseRest: Int?, defaultSeconds: Int): Int = exerciseRest ?: defaultSeconds

/** "1:30" */
fun formatClock(seconds: Double): String {
    val s = Math.max(0L, Math.round(seconds))
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/** What the rest timer needs from Android; replaced in tests. */
interface RestPlatform {
    fun now(): Long
    fun mirror(rest: Rest)
    fun cancelMirror()
    fun playSound()
}

class AndroidRestPlatform(private val context: Context) : RestPlatform {
    override fun now() = System.currentTimeMillis()
    override fun mirror(rest: Rest) = RestTimerNotifications.start(context, rest.endsAt, rest.label)
    override fun cancelMirror() = RestTimerNotifications.cancel(context)
    override fun playSound() = RestSound.play()
}

/**
 * The rest between sets. In the app it shows above the tab bar; on the lock
 * screen it is mirrored as a countdown notification with an alarm that
 * vibrates at the end (see RestTimerNotifications).
 */
class RestTimer(
    private val platform: RestPlatform,
    private val scope: CoroutineScope,
    private val soundOn: () -> Boolean,
) {
    private val _rest = MutableStateFlow<Rest?>(null)
    val rest: StateFlow<Rest?> = _rest.asStateFlow()

    private var alerted = false
    private var job: Job? = null

    /**
     * Only a rest started in this process is cancelled on the lock screen:
     * after the app restarts, a countdown still there is left alone until it ends.
     */
    private var mirrored = false

    /** Called once, at the first rest: the place to ask for the notification permission. */
    var onFirstStart: (() -> Unit)? = null
    private var started = false

    fun start(seconds: Int, label: String) {
        if (seconds <= 0) return
        if (!started) {
            started = true
            onFirstStart?.invoke()
        }
        alerted = false
        set(Rest(platform.now() + seconds * 1000L, seconds, label))
    }

    /** Lengthens (or with a negative number shortens) the running rest. */
    fun add(seconds: Int) {
        val current = _rest.value ?: return
        val now = platform.now()
        val endsAt = Math.max(now, current.endsAt) + seconds * 1000L
        if (endsAt <= now) return
        alerted = false
        set(current.copy(endsAt = endsAt, total = Math.max(1, current.total + seconds)))
    }

    fun stop() = set(null)

    private fun set(rest: Rest?) {
        _rest.value = rest
        if (rest != null) {
            mirrored = true
            platform.mirror(rest)
        } else if (mirrored) {
            mirrored = false
            platform.cancelMirror()
        }
        check()
    }

    /**
     * Sounds the end of the rest and removes the timer after the overtime.
     * Also called when the app comes back to the foreground, since a sleeping
     * app may have missed the moment.
     */
    fun check() {
        job?.cancel()
        val rest = _rest.value ?: return
        val over = platform.now() - rest.endsAt
        if (over < 0) {
            job = scope.launch {
                delay(-over)
                check()
            }
            return
        }
        if (!alerted) {
            alerted = true
            // The lock-screen alarm vibrates; the app only adds the tone.
            if (over <= ALERT_WINDOW_MS && soundOn()) platform.playSound()
        }
        if (over >= OVERTIME_MS) {
            set(null)
        } else {
            job = scope.launch {
                delay(OVERTIME_MS - over)
                check()
            }
        }
    }
}
