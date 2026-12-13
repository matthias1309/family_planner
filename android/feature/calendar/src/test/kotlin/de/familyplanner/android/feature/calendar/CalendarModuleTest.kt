package de.familyplanner.android.feature.calendar

import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.data.network.createRetrofit
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.calendar.domain.CalendarCache
import de.familyplanner.android.feature.calendar.fakes.InMemoryCalendarCache
import de.familyplanner.android.feature.calendar.fakes.parentSession
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditArgs
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditViewModel
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailArgs
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailViewModel
import de.familyplanner.android.feature.calendar.ui.list.CalendarViewModel
import de.familyplanner.android.feature.calendar.ui.today.TodayNextViewModel
import de.familyplanner.api.client.MembersApi
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.Test
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import retrofit2.Retrofit
import kotlin.test.assertNotNull

class CalendarModuleTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val platform =
        module {
            single { createJson() }
            single<Retrofit> { createRetrofit(ServerConfig("http://localhost:1/"), OkHttpClient(), get()) }
            single { get<Retrofit>().create(MembersApi::class.java) }
            single<SessionStore> { InMemorySessionStore(parentSession) }
        }

    /** Ersetzt, was einen Android-`Context` braucht; muss nach `calendarModule` geladen werden. */
    private val testOverrides = module { single<CalendarCache> { InMemoryCalendarCache() } }

    @Test
    fun `every view model can be built from the koin graph`() {
        val koin = koinApplication { modules(platform, calendarModule, testOverrides) }.koin

        assertNotNull(koin.get<CalendarViewModel>())
        assertNotNull(koin.get<TodayNextViewModel>())
        assertNotNull(koin.get<EntryDetailViewModel> { parametersOf(EntryDetailArgs("e-1")) })
        assertNotNull(koin.get<EntryEditViewModel> { parametersOf(EntryEditArgs()) })
    }
}
