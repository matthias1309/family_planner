package de.familyplanner.android.feature.leisure

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import de.familyplanner.android.feature.leisure.data.ActivityNoticeStoreSerializer
import de.familyplanner.android.feature.leisure.data.AndroidActivityNotifier
import de.familyplanner.android.feature.leisure.data.AndroidIdeaNotifier
import de.familyplanner.android.feature.leisure.data.DataStoreActivityNoticeStore
import de.familyplanner.android.feature.leisure.data.DataStoreIdeaNoticeStore
import de.familyplanner.android.feature.leisure.data.IdeaNoticeStoreSerializer
import de.familyplanner.android.feature.leisure.data.RemoteActivityRepository
import de.familyplanner.android.feature.leisure.data.RemoteDiaryRepository
import de.familyplanner.android.feature.leisure.data.RemoteIdeaRepository
import de.familyplanner.android.feature.leisure.data.RemoteMemberDirectory
import de.familyplanner.android.feature.leisure.data.WorkManagerLeisureSync
import de.familyplanner.android.feature.leisure.domain.DeleteIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.IdeaNoticeStore
import de.familyplanner.android.feature.leisure.domain.IdeaNotifier
import de.familyplanner.android.feature.leisure.domain.IdeaRepository
import de.familyplanner.android.feature.leisure.domain.LeisureSync
import de.familyplanner.android.feature.leisure.domain.LoadIdeaBoardUseCase
import de.familyplanner.android.feature.leisure.domain.LoadIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.MemberDirectory
import de.familyplanner.android.feature.leisure.domain.ReviewIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.SaveIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.VoteIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.activity.ActivityActions
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNoticeStore
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNotifier
import de.familyplanner.android.feature.leisure.domain.activity.ActivityRepository
import de.familyplanner.android.feature.leisure.domain.activity.CancelActivityUseCase
import de.familyplanner.android.feature.leisure.domain.activity.PlanActivityUseCase
import de.familyplanner.android.feature.leisure.domain.activity.RescheduleActivityUseCase
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.domain.diary.CompleteActivityUseCase
import de.familyplanner.android.feature.leisure.domain.diary.DeleteDiaryEntryUseCase
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRepository
import de.familyplanner.android.feature.leisure.domain.diary.LoadDiaryEntryUseCase
import de.familyplanner.android.feature.leisure.domain.diary.LoadDiaryUseCase
import de.familyplanner.android.feature.leisure.domain.diary.RateDiaryEntryUseCase
import de.familyplanner.android.feature.leisure.domain.notice.SyncIdeaNoticesUseCase
import de.familyplanner.android.feature.leisure.ui.PendingIdeasBadge
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditViewModel
import de.familyplanner.android.feature.leisure.ui.detail.IdeaActions
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailViewModel
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryViewModel
import de.familyplanner.android.feature.leisure.ui.diary.DiaryViewModel
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditViewModel
import de.familyplanner.android.feature.leisure.ui.list.IdeaListViewModel
import de.familyplanner.api.client.LeisureApi
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import retrofit2.Retrofit

private const val IDEA_NOTICE_STORE_FILE = "leisure_notices.json"
private const val ACTIVITY_NOTICE_STORE_FILE = "leisure_activity_notices.json"

val leisureModule =
    module {
        single { get<Retrofit>().create(LeisureApi::class.java) }
        single<IdeaRepository> { RemoteIdeaRepository(get(), get()) }
        // MembersApi stellt bereits das Netzwerk-Modul bereit.
        single<MemberDirectory> { RemoteMemberDirectory(get(), get()) }
        // Genau eine DataStore-Instanz je Datei und Prozess, sonst IllegalStateException.
        single<IdeaNoticeStore> {
            DataStoreIdeaNoticeStore(
                DataStoreFactory.create(
                    serializer = IdeaNoticeStoreSerializer(get()),
                    produceFile = { androidContext().dataStoreFile(IDEA_NOTICE_STORE_FILE) },
                ),
            )
        }
        single<IdeaNotifier> { AndroidIdeaNotifier(androidContext()) }
        single<ActivityRepository> { RemoteActivityRepository(get(), get()) }
        single<DiaryRepository> { RemoteDiaryRepository(get(), get()) }
        single<ActivityNoticeStore> {
            DataStoreActivityNoticeStore(
                DataStoreFactory.create(
                    serializer = ActivityNoticeStoreSerializer(get()),
                    produceFile = { androidContext().dataStoreFile(ACTIVITY_NOTICE_STORE_FILE) },
                ),
            )
        }
        single<ActivityNotifier> { AndroidActivityNotifier(androidContext()) }
        single { SyncActivityNoticesUseCase(get(), get(), get(), get(), get()) }
        single { LeisureSections() }
        single<LeisureSync> { WorkManagerLeisureSync(androidContext()) }
        // single wegen des Mutex gegen doppelte Meldungen
        single { SyncIdeaNoticesUseCase(get(), get(), get(), get(), get()) }
        single { LeisureOpenRequests() }
        single { PendingIdeasBadge(get(), get()) }

        factory { LoadIdeaBoardUseCase(get(), get(), get()) }
        factory { LoadIdeaUseCase(get(), get(), get()) }
        factory { LoadDiaryUseCase(get(), get(), get()) }
        factory { LoadDiaryEntryUseCase(get(), get()) }
        factory { CompleteActivityUseCase(get(), get()) }
        factory { RateDiaryEntryUseCase(get()) }
        factory { DeleteDiaryEntryUseCase(get()) }
        factory { PlanActivityUseCase(get(), get()) }
        factory { RescheduleActivityUseCase(get(), get()) }
        factory { CancelActivityUseCase(get(), get()) }
        factory { ActivityActions(get(), get()) }
        factory { SaveIdeaUseCase(get(), get()) }
        factory { DeleteIdeaUseCase(get(), get()) }
        factory { ReviewIdeaUseCase(get(), get()) }
        factory { VoteIdeaUseCase(get()) }
        factory { IdeaActions(get(), get(), get(), get()) }
        viewModel { IdeaListViewModel(get(), get(), get(), get()) }
        viewModel { DiaryViewModel(get(), get(), get()) }
        viewModel { params -> DiaryEntryViewModel(params.get(), get(), get(), get(), get()) }
        viewModel { params -> IdeaDetailViewModel(params.get(), get(), get(), get()) }
        viewModel { params -> IdeaEditViewModel(params.get(), get(), get(), get()) }
        viewModel { params -> ActivityEditViewModel(params.get(), get(), get(), get()) }
    }
