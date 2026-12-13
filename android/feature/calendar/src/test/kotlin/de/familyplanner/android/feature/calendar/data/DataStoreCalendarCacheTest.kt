package de.familyplanner.android.feature.calendar.data

import androidx.datastore.core.DataStoreFactory
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.feature.calendar.fakes.entry
import de.familyplanner.android.feature.calendar.fakes.leisureOrigin
import de.familyplanner.android.feature.calendar.fakes.snapshot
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
class DataStoreCalendarCacheTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val json = createJson()
    private val scopes = mutableListOf<CoroutineScope>()
    private val file: File get() = folder.root.resolve("calendar.json")
    private val stored =
        snapshot(entry("e-1", time = LocalTime.of(14, 0), note = "Kuchen"), entry("e-2", origin = leisureOrigin))

    private fun newCache(): DataStoreCalendarCache {
        val scope = CoroutineScope(Job()).also { scopes += it }
        return DataStoreCalendarCache(DataStoreFactory.create(CalendarCacheSerializer(json), scope = scope) { file })
    }

    private suspend fun closeCaches() = scopes.forEach { it.coroutineContext[Job]?.cancelAndJoin() }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    @Test
    fun `REQ-CAL-004 the calendar survives a restart`() =
        runBlocking {
            newCache().write("p-1", stored)
            closeCaches()

            assertEquals(stored, newCache().read("p-1"))
        }

    @Test
    fun `REQ-CAL-004 only the owner reads and changes the calendar`() =
        runBlocking {
            val cache = newCache()
            cache.write("p-1", stored)

            cache.update("c-1") { it.copy(entries = emptyList()) }
            assertNull(cache.read("c-1"))
            assertEquals(stored, cache.read("p-1"))

            cache.update("p-1") { it.copy(entries = emptyList()) }
            assertEquals(emptyList(), cache.read("p-1")?.entries)

            cache.clear()
            assertNull(cache.read("p-1"))
        }

    @Test
    fun `REQ-CAL-004 malformed files, foreign versions and bad dates count as empty`() =
        runBlocking {
            file.writeText("{kaputt")
            assertNull(newCache().read("p-1"))
            closeCaches()

            file.writeText("""{"version":99,"memberId":"p-1"}""")
            assertNull(newCache().read("p-1"))
            closeCaches()

            file.writeText("""{"version":1,"memberId":"p-1","fromDate":"heute","toDate":"2027-11-30"}""")
            assertNull(newCache().read("p-1"))
        }
}
