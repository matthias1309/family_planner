package de.familyplanner.core.events

import de.familyplanner.core.time.Schedule
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Fact that another module may react to (ADR-0016). Payloads are versioned via their type name. */
sealed interface DomainEvent

/** A parent accepted a task card (REQ-TASK-023); GAME credits [points] to [memberId] once per [cardId]. */
@Serializable
data class TaskAccepted(
    val cardId: String,
    val memberId: String,
    val title: String,
    val points: Int,
    val acceptedBy: String,
    val acceptedAt: Long,
) : DomainEvent

/** A parent confirmed that a child cooked its approved dish (REQ-MEAL-034); GAME credits cooking points once per [dishId]. */
@Serializable
data class CookingConfirmed(
    val dishId: String,
    val memberId: String,
    val dishName: String,
    val date: String,
    val confirmedBy: String,
    val confirmedAt: Long,
) : DomainEvent

/** A module publishes the full current state of one of its dated entries (ADR-0022); upsert by (source, sourceId). */
@Serializable
data class ScheduledEntryPublished(
    val source: String,
    val sourceId: String,
    val targetType: String,
    val targetId: String,
    val title: String,
    val emoji: String,
    val note: String? = null,
    val startDate: String,
    val startTime: String? = null,
    val endDate: String? = null,
    val endTime: String? = null,
    val participantIds: List<String>,
    val publishedAt: Long,
) : DomainEvent {
    /** The publisher validated these values, so parsing them again cannot fail for a logged event. */
    fun schedule(): Schedule =
        Schedule(
            LocalDate.parse(startDate),
            startTime?.let(LocalTime::parse),
            endDate?.let(LocalDate::parse),
            endTime?.let(LocalTime::parse),
        )
}

/** The entry no longer exists at its source (cancelled, or the source was deleted). */
@Serializable
data class ScheduledEntryWithdrawn(
    val source: String,
    val sourceId: String,
    val withdrawnAt: Long,
) : DomainEvent

/** An event as read back from the log; [event] is `null` for a type this build does not know. */
data class StoredEvent(
    val seq: Long,
    val type: String,
    val occurredAt: Instant,
    val event: DomainEvent?,
)
