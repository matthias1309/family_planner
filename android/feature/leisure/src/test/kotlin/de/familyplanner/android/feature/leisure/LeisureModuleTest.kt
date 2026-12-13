package de.familyplanner.android.feature.leisure

import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.data.network.createRetrofit
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.leisure.domain.IdeaNoticeStore
import de.familyplanner.android.feature.leisure.domain.IdeaNotifier
import de.familyplanner.android.feature.leisure.domain.LeisureSync
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNoticeStore
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNotifier
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.domain.notice.SyncIdeaNoticesUseCase
import de.familyplanner.android.feature.leisure.fakes.FakeActivityNotifier
import de.familyplanner.android.feature.leisure.fakes.FakeIdeaNotifier
import de.familyplanner.android.feature.leisure.fakes.FakeLeisureSync
import de.familyplanner.android.feature.leisure.fakes.InMemoryActivityNoticeStore
import de.familyplanner.android.feature.leisure.fakes.InMemoryIdeaNoticeStore
import de.familyplanner.android.feature.leisure.fakes.parentSession
import de.familyplanner.android.feature.leisure.ui.PendingIdeasBadge
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditArgs
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditViewModel
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailArgs
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailViewModel
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryArgs
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryViewModel
import de.familyplanner.android.feature.leisure.ui.diary.DiaryViewModel
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditArgs
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditViewModel
import de.familyplanner.android.feature.leisure.ui.list.IdeaListViewModel
import de.familyplanner.api.client.MembersApi
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.Test
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import retrofit2.Retrofit
import kotlin.test.assertNotNull

class LeisureModuleTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val platform =
        module {
            single { createJson() }
            single<Retrofit> { createRetrofit(ServerConfig("http://localhost:1/"), OkHttpClient(), get()) }
            single { get<Retrofit>().create(MembersApi::class.java) }
            single<SessionStore> { InMemorySessionStore(parentSession) }
        }

    /** Ersetzt, was einen Android-`Context` braucht; muss nach `leisureModule` geladen werden. */
    private val testOverrides =
        module {
            single<IdeaNoticeStore> { InMemoryIdeaNoticeStore() }
            single<IdeaNotifier> { FakeIdeaNotifier() }
            single<LeisureSync> { FakeLeisureSync() }
            single<ActivityNoticeStore> { InMemoryActivityNoticeStore() }
            single<ActivityNotifier> { FakeActivityNotifier() }
        }

    @Test
    fun `every view model can be built from the koin graph`() {
        val koin = koinApplication { modules(platform, leisureModule, testOverrides) }.koin

        assertNotNull(koin.get<IdeaListViewModel>())
        assertNotNull(koin.get<IdeaDetailViewModel> { parametersOf(IdeaDetailArgs("i-1")) })
        assertNotNull(koin.get<IdeaEditViewModel> { parametersOf(IdeaEditArgs()) })
        assertNotNull(koin.get<SyncIdeaNoticesUseCase>())
        assertNotNull(koin.get<PendingIdeasBadge>())
        assertNotNull(koin.get<LeisureOpenRequests>())
        assertNotNull(koin.get<ActivityEditViewModel> { parametersOf(ActivityEditArgs("i-1")) })
        assertNotNull(koin.get<SyncActivityNoticesUseCase>())
        assertNotNull(koin.get<LeisureSections>())
        assertNotNull(koin.get<DiaryViewModel>())
        assertNotNull(koin.get<DiaryEntryViewModel> { parametersOf(DiaryEntryArgs("d")) })
    }
}
