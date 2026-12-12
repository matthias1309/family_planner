package de.familyplanner.android.feature.leisure.data

import androidx.datastore.core.DataStoreFactory
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSnapshot
import de.familyplanner.android.feature.leisure.fakes.noon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class DataStoreIdeaNoticeStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val json = createJson()
    private val scopes = mutableListOf<CoroutineScope>()
    private val file: File get() = folder.root.resolve("ideas.json")
    private val snapshot = IdeaSnapshot(mapOf("i-1" to IdeaStatus.PENDING, "i-2" to IdeaStatus.REJECTED), noon)

    private fun newStore(): DataStoreIdeaNoticeStore {
        val scope = CoroutineScope(Job()).also { scopes += it }
        return DataStoreIdeaNoticeStore(DataStoreFactory.create(IdeaNoticeStoreSerializer(json), scope = scope) { file })
    }

    private suspend fun closeStores() = scopes.forEach { it.coroutineContext[Job]?.cancelAndJoin() }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    @Test
    fun `REQ-LEIS-006 state survives a restart and is observable`() =
        runBlocking {
            newStore().write("p-1", snapshot)
            closeStores()
            val store = newStore()

            assertEquals(snapshot, store.read("p-1"))
            assertEquals("p-1" to snapshot, store.observe().first())
        }

    @Test
    fun `REQ-LEIS-006 state of another member is not returned and clear removes it`() =
        runBlocking {
            val store = newStore()
            store.write("p-1", snapshot)
            assertNull(store.read("p-2"))

            store.clear()

            assertNull(store.read("p-1"))
        }

    @Test
    fun `REQ-LEIS-006 unknown status names are skipped`() =
        runBlocking {
            file.writeText("""{"version":1,"memberId":"p-1","syncedAtMillis":1,"statuses":{"i-1":"PENDING","i-2":"UFO"}}""")

            assertEquals(mapOf("i-1" to IdeaStatus.PENDING), newStore().read("p-1")?.statuses)
        }

    @Test
    fun `REQ-LEIS-006 malformed or foreign versions count as empty`() =
        runBlocking {
            file.writeText("{kaputt")
            assertNull(newStore().read("p-1"))
            closeStores()

            file.writeText("""{"version":99,"memberId":"p-1"}""")
            assertNull(newStore().read("p-1"))
        }
}
