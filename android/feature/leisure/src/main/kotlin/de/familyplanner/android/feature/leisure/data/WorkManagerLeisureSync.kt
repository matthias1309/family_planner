package de.familyplanner.android.feature.leisure.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.familyplanner.android.feature.leisure.domain.LeisureLimits
import de.familyplanner.android.feature.leisure.domain.LeisureSync
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.domain.notice.SyncIdeaNoticesUseCase
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

private const val PERIODIC_WORK = "leisure-sync-periodic"
private const val NOW_WORK = "leisure-sync-now"

/** Abgleich im Hintergrund (ADR-0013): periodisch und auf Zuruf, jeweils nur mit Netzwerk. */
class WorkManagerLeisureSync(
    context: Context,
) : LeisureSync {
    private val workManager = WorkManager.getInstance(context)
    private val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override fun requestNow() {
        workManager.enqueueUniqueWork(
            NOW_WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<LeisureSyncWorker>().setConstraints(connected).build(),
        )
    }

    override fun schedulePeriodic() {
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<LeisureSyncWorker>(LeisureLimits.SYNC_INTERVAL_MINUTES, TimeUnit.MINUTES)
                .setConstraints(connected)
                .build(),
        )
    }
}

class LeisureSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params),
    KoinComponent {
    private val ideas: SyncIdeaNoticesUseCase by inject()
    private val activities: SyncActivityNoticesUseCase by inject()

    // Nicht erreichbar ist kein Fehler: Der nächste Lauf versucht es erneut.
    override suspend fun doWork(): Result {
        ideas()
        activities()
        return Result.success()
    }
}
