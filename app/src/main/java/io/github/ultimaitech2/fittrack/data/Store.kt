package io.github.ultimaitech2.fittrack.data

import androidx.core.util.AtomicFile
import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.domain.parseBackup
import io.github.ultimaitech2.fittrack.domain.reduce
import io.github.ultimaitech2.fittrack.domain.serializeCompact
import io.github.ultimaitech2.fittrack.model.AppState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * The app's data: one JSON document in the app's private files (the same
 * format as a backup). Every change goes through [dispatch]; the result is
 * written in the background, the latest state winning.
 */
class Store(
    private val file: File,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val atomic = AtomicFile(file)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private val _saveFailed = MutableStateFlow(false)
    /** True when the last write to storage failed. */
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    private val writeLock = Mutex()
    @Volatile private var written: AppState? = _state.value.takeIf { hasData() }

    /** Whether data has ever been saved on this device. */
    fun hasData(): Boolean = file.exists()

    fun dispatch(action: Action) {
        _state.update { reduce(it, action) }
        scope.launch(io) { save() }
    }

    /** Writes the current state now, if it has not been written yet. */
    suspend fun save() {
        writeLock.withLock {
            val current = _state.value
            if (current === written) return
            _saveFailed.value = !write(current)
            written = current
        }
    }

    private fun write(state: AppState): Boolean {
        val stream = try {
            atomic.startWrite()
        } catch (e: Exception) {
            return false
        }
        return try {
            stream.write(serializeCompact(state).toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
            true
        } catch (e: Exception) {
            atomic.failWrite(stream)
            false
        }
    }

    private fun load(): AppState {
        if (!file.exists()) return AppState()
        val text = try {
            atomic.readFully().toString(Charsets.UTF_8)
        } catch (e: Exception) {
            return AppState()
        }
        return try {
            parseBackup(text)
        } catch (e: Exception) {
            // Keep whatever was there so it is not overwritten by the next save.
            runCatching { File(file.parentFile, "${file.name}.unreadable").writeText(text) }
            AppState()
        }
    }

    companion object {
        const val FILE_NAME = "fittrack-v1.json"
    }
}
