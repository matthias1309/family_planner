package de.familyplanner.android.feature.leisure

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import de.familyplanner.android.feature.leisure.data.AndroidIdeaNotifier
import de.familyplanner.android.feature.leisure.data.DataStoreIdeaNoticeStore
import de.familyplanner.android.feature.leisure.data.IdeaNoticeStoreSerializer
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
import de.familyplanner.android.feature.leisure.domain.notice.SyncIdeaNoticesUseCase
import de.familyplanner.android.feature.leisure.ui.PendingIdeasBadge
import de.familyplanner.android.feature.leisure.ui.detail.IdeaActions
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailViewModel
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditViewModel
import de.familyplanner.android.feature.leisure.ui.list.IdeaListViewModel
import de.familyplanner.api.client.LeisureApi
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import retrofit2.Retrofit

private const val IDEA_NOTICE_STORE_FILE = "leisure_notices.json"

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
        single<LeisureSync> { WorkManagerLeisureSync(androidContext()) }
        // single wegen des Mutex gegen doppelte Meldungen
        single { SyncIdeaNoticesUseCase(get(), get(), get(), get(), get()) }
        single { LeisureOpenRequests() }
        single { PendingIdeasBadge(get(), get()) }

        factory { LoadIdeaBoardUseCase(get(), get()) }
        factory { LoadIdeaUseCase(get(), get()) }
        factory { SaveIdeaUseCase(get(), get()) }
        factory { DeleteIdeaUseCase(get(), get()) }
        factory { ReviewIdeaUseCase(get(), get()) }
        factory { VoteIdeaUseCase(get()) }
        factory { IdeaActions(get(), get(), get()) }
        viewModel { IdeaListViewModel(get(), get(), get(), get()) }
        viewModel { params -> IdeaDetailViewModel(params.get(), get(), get(), get()) }
        viewModel { params -> IdeaEditViewModel(params.get(), get(), get(), get()) }
    }
