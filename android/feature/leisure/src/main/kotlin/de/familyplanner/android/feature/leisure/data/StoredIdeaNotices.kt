package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSnapshot
import kotlinx.serialization.Serializable
import java.time.Instant

internal const val IDEA_NOTICE_STORE_VERSION = 1

/** Dateiformat des Abgleich-Stands der Ideen (ADR-0013), getrennt von der Domäne. */
@Serializable
data class StoredIdeaNotices(
    val version: Int = IDEA_NOTICE_STORE_VERSION,
    val memberId: String? = null,
    val syncedAtMillis: Long = 0,
    val statuses: Map<String, String> = emptyMap(),
)

internal fun IdeaSnapshot.toStored(memberId: String) =
    StoredIdeaNotices(
        memberId = memberId,
        syncedAtMillis = syncedAt.toEpochMilli(),
        statuses = statuses.mapValues { it.value.name },
    )

/** Besitzer und Stand; `null` ohne Besitzer. Unbekannte Status-Namen werden übersprungen. */
internal fun StoredIdeaNotices.toDomain(): Pair<String, IdeaSnapshot>? {
    val owner = memberId ?: return null
    val known = statuses.mapNotNull { (id, name) -> IdeaStatus.entries.firstOrNull { it.name == name }?.let { id to it } }.toMap()
    return owner to IdeaSnapshot(known, Instant.ofEpochMilli(syncedAtMillis))
}
