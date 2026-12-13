package de.familyplanner.android.feature.leisure.data

import androidx.datastore.core.DataStoreFactory
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.ui.schedule.Schedule
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivitySnapshot
import de.familyplanner.android.feature.leisure.domain.activity.notice.KnownActivity
import de.familyplanner.android.feature.leisure.fakes.nextWeek
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class DataStoreActivityNoticeStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val json = createJson()
    private val scopes = mutableListOf<CoroutineScope>()
    private val file: File get() = folder.root.resolve("activities.json")
    private val schedule = Schedule(nextWeek, LocalTime.of(14, 0), nextWeek.plusDays(1), LocalTime.of(10, 0))
    private val snapshot = ActivitySnapshot(mapOf("x" to KnownActivity("Zoo", "🦁", schedule, isParticipant = true)))

    private fun newStore(): DataStoreActivityNoticeStore {
        val scope = CoroutineScope(Job()).also { scopes += it }
        return DataStoreActivityNoticeStore(DataStoreFactory.create(ActivityNoticeStoreSerializer(json), scope = scope) { file })
    }

    private suspend fun closeStores() = scopes.forEach { it.coroutineContext[Job]?.cancelAndJoin() }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    @Test
    fun `REQ-LEIS-011 the state survives a restart and belongs to one member`() =
        runBlocking {
            newStore().write("p-1", snapshot)
            closeStores()
            val store = newStore()

            assertEquals(snapshot, store.read("p-1"))
            assertNull(store.read("c-1"))
            store.clear()
            assertNull(store.read("p-1"))
        }

    @Test
    fun `malformed files and foreign versions count as empty`() =
        runBlocking {
            file.writeText("{kaputt")
            assertNull(newStore().read("p-1"))
            closeStores()

            file.writeText("""{"version":99,"memberId":"p-1"}""")
            assertNull(newStore().read("p-1"))
        }

    @Test
    fun `REQ-LEIS-011 a store file without isCompleted is still read`() =
        runBlocking {
            val old = """{"title":"Zoo","emoji":"🦁","startDate":"$nextWeek","isParticipant":true}"""
            file.writeText("""{"version":1,"memberId":"p-1","activities":{"x":$old}}""")

            assertEquals(
                false,
                newStore()
                    .read("p-1")
                    ?.activities
                    ?.get("x")
                    ?.isCompleted,
            )
        }

    @Test
    fun `REQ-LEIS-020 the completed flag survives a restart`() =
        runBlocking {
            val completed = ActivitySnapshot(snapshot.activities.mapValues { it.value.copy(isCompleted = true) })
            newStore().write("p-1", completed)
            closeStores()

            assertEquals(completed, newStore().read("p-1"))
        }
}
