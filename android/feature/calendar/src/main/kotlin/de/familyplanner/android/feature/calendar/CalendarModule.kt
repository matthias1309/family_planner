package de.familyplanner.android.feature.calendar

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import de.familyplanner.android.feature.calendar.data.CalendarCacheSerializer
import de.familyplanner.android.feature.calendar.data.DataStoreCalendarCache
import de.familyplanner.android.feature.calendar.data.RemoteCalendarRepository
import de.familyplanner.android.feature.calendar.data.RemoteMemberDirectory
import de.familyplanner.android.feature.calendar.domain.CalendarCache
import de.familyplanner.android.feature.calendar.domain.CalendarRepository
import de.familyplanner.android.feature.calendar.domain.DeleteEntryUseCase
import de.familyplanner.android.feature.calendar.domain.LoadCalendarUseCase
import de.familyplanner.android.feature.calendar.domain.LoadEntryUseCase
import de.familyplanner.android.feature.calendar.domain.MemberDirectory
import de.familyplanner.android.feature.calendar.domain.SaveEntryUseCase
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditViewModel
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailViewModel
import de.familyplanner.android.feature.calendar.ui.list.CalendarViewModel
import de.familyplanner.android.feature.calendar.ui.today.TodayNextViewModel
import de.familyplanner.api.client.CalendarApi
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import retrofit2.Retrofit

private const val CALENDAR_CACHE_FILE = "calendar_cache.json"

val calendarModule =
    module {
        single { get<Retrofit>().create(CalendarApi::class.java) }
        single<CalendarRepository> { RemoteCalendarRepository(get(), get()) }
        // MembersApi stellt bereits das Netzwerk-Modul bereit.
        single<MemberDirectory> { RemoteMemberDirectory(get(), get()) }
        // Genau eine DataStore-Instanz je Datei und Prozess, sonst IllegalStateException.
        single<CalendarCache> {
            DataStoreCalendarCache(
                DataStoreFactory.create(
                    serializer = CalendarCacheSerializer(get()),
                    produceFile = { androidContext().dataStoreFile(CALENDAR_CACHE_FILE) },
                ),
            )
        }
        factory { LoadCalendarUseCase(get(), get(), get(), get()) }
        factory { LoadEntryUseCase(get(), get(), get(), get()) }
        factory { SaveEntryUseCase(get()) }
        factory { DeleteEntryUseCase(get(), get(), get()) }
        viewModel { CalendarViewModel(get(), get()) }
        viewModel { TodayNextViewModel(get(), get()) }
        viewModel { params -> EntryDetailViewModel(params.get(), get(), get(), get()) }
        viewModel { params -> EntryEditViewModel(params.get(), get(), get(), get()) }
    }
