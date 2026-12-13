package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.ui.schedule.formatClock
import de.familyplanner.android.core.ui.schedule.parseSchedule
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivitySnapshot
import de.familyplanner.android.feature.leisure.domain.activity.notice.KnownActivity
import kotlinx.serialization.Serializable

internal const val ACTIVITY_NOTICE_STORE_VERSION = 1

/** Dateiformat des Abgleich-Stands der Termine (ADR-0013), getrennt von der Domäne. */
@Serializable
data class StoredActivityNotices(
    val version: Int = ACTIVITY_NOTICE_STORE_VERSION,
    val memberId: String? = null,
    val activities: Map<String, StoredKnownActivity> = emptyMap(),
)

@Serializable
data class StoredKnownActivity(
    val title: String,
    val emoji: String,
    val startDate: String,
    val startTime: String? = null,
    val endDate: String? = null,
    val endTime: String? = null,
    val isParticipant: Boolean,
    val isCompleted: Boolean = false,
)

internal fun ActivitySnapshot.toStored(memberId: String) =
    StoredActivityNotices(
        memberId = memberId,
        activities =
            activities.mapValues { (_, known) ->
                StoredKnownActivity(
                    title = known.title,
                    emoji = known.emoji,
                    startDate = known.schedule.startDate.toString(),
                    startTime = known.schedule.startTime?.let(::formatClock),
                    endDate = known.schedule.endDate?.toString(),
                    endTime = known.schedule.endTime?.let(::formatClock),
                    isParticipant = known.isParticipant,
                    isCompleted = known.isCompleted,
                )
            },
    )

/** Besitzer und Stand; `null` ohne Besitzer. Unlesbare Termine werden übersprungen. */
internal fun StoredActivityNotices.toDomain(): Pair<String, ActivitySnapshot>? {
    val owner = memberId ?: return null
    val known =
        activities
            .mapNotNull { (id, stored) ->
                parseSchedule(stored.startDate, stored.startTime, stored.endDate, stored.endTime)
                    ?.let { id to KnownActivity(stored.title, stored.emoji, it, stored.isParticipant, stored.isCompleted) }
            }.toMap()
    return owner to ActivitySnapshot(known)
}
