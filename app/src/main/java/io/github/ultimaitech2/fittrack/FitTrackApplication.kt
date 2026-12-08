package io.github.ultimaitech2.fittrack

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.ultimaitech2.fittrack.data.Store
import io.github.ultimaitech2.fittrack.rest.AndroidRestPlatform
import io.github.ultimaitech2.fittrack.rest.RestTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.io.File

/** Holds what lives as long as the process: the data store and the rest timer. */
class FitTrackApplication : Application() {
    val scope: CoroutineScope = MainScope()
    lateinit var store: Store
        private set
    lateinit var restTimer: RestTimer
        private set

    override fun onCreate() {
        super.onCreate()
        store = Store(File(filesDir, Store.FILE_NAME), scope)
        restTimer = RestTimer(AndroidRestPlatform(this), scope) { store.state.value.settings.restSound }
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            // A sleeping app may have missed the end of a rest.
            override fun onStart(owner: LifecycleOwner) = restTimer.check()

            // Make sure the last change is on disk before the app may be killed.
            override fun onStop(owner: LifecycleOwner) {
                scope.launch { store.save() }
            }
        })
    }
}
