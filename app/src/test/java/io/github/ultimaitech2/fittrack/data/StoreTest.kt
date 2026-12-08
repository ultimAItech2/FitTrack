package io.github.ultimaitech2.fittrack.data

import io.github.ultimaitech2.fittrack.domain.Action
import io.github.ultimaitech2.fittrack.domain.parseBackup
import io.github.ultimaitech2.fittrack.model.AppState
import io.github.ultimaitech2.fittrack.model.Theme
import io.github.ultimaitech2.fittrack.model.WeightUnit
import io.github.ultimaitech2.fittrack.ui.SampleData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class StoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private fun store(file: File) = Store(file, scope, Dispatchers.Unconfined)

    @Test fun startsEmptyWithoutAFile() {
        val file = File(tmp.root, Store.FILE_NAME)
        val store = store(file)
        assertEquals(AppState(), store.state.value)
        assertFalse(store.hasData())
        assertFalse(file.exists())
    }

    @Test fun savesEveryChangeAndLoadsItAgain() {
        val file = File(tmp.root, Store.FILE_NAME)
        val state = SampleData.state(Theme.DARK, WeightUnit.LB)
        val first = store(file)
        first.dispatch(Action.Replace(state))
        assertTrue(file.exists())
        assertFalse(first.saveFailed.value)
        // The file holds the backup format.
        assertEquals(state, parseBackup(file.readText()))
        assertEquals(state, store(file).state.value)
    }

    @Test fun keepsAnUnreadableFileAside() {
        val file = File(tmp.root, Store.FILE_NAME)
        file.writeText("{ not json")
        val store = store(file)
        assertEquals(AppState(), store.state.value)
        assertEquals("{ not json", File(tmp.root, "${Store.FILE_NAME}.unreadable").readText())
    }

    @Test fun reportsAFailedWrite() = runBlocking {
        // The parent "directory" is a file, so nothing can be written.
        val blocker = tmp.newFile("blocked")
        val store = store(File(blocker, Store.FILE_NAME))
        store.dispatch(Action.Replace(SampleData.state(Theme.LIGHT)))
        assertTrue(store.saveFailed.value)
    }
}
