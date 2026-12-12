package de.familyplanner.core.events

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Maps events to their versioned type name and JSON payload (ADR-0016). */
internal object DomainEventCodec {
    const val TASK_ACCEPTED = "task.accepted.v1"
    const val COOKING_CONFIRMED = "cooking.confirmed.v1"
    const val SCHEDULE_ENTRY_PUBLISHED = "schedule.entry.published.v1"
    const val SCHEDULE_ENTRY_WITHDRAWN = "schedule.entry.withdrawn.v1"

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(event: DomainEvent): Pair<String, String> =
        when (event) {
            is TaskAccepted -> TASK_ACCEPTED to json.encodeToString(event)
            is CookingConfirmed -> COOKING_CONFIRMED to json.encodeToString(event)
            is ScheduledEntryPublished -> SCHEDULE_ENTRY_PUBLISHED to json.encodeToString(event)
            is ScheduledEntryWithdrawn -> SCHEDULE_ENTRY_WITHDRAWN to json.encodeToString(event)
        }

    /** Returns `null` for a type this build does not know. */
    fun decode(
        type: String,
        payload: String,
    ): DomainEvent? =
        when (type) {
            TASK_ACCEPTED -> json.decodeFromString<TaskAccepted>(payload)
            COOKING_CONFIRMED -> json.decodeFromString<CookingConfirmed>(payload)
            SCHEDULE_ENTRY_PUBLISHED -> json.decodeFromString<ScheduledEntryPublished>(payload)
            SCHEDULE_ENTRY_WITHDRAWN -> json.decodeFromString<ScheduledEntryWithdrawn>(payload)
            else -> null
        }
}
