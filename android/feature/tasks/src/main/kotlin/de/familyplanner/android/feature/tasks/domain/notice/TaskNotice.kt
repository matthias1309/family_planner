package de.familyplanner.android.feature.tasks.domain.notice

sealed interface TaskNotice {
    val cardId: String

    data class Reported(
        override val cardId: String,
        val title: String,
        val childName: String,
    ) : TaskNotice

    data class Assigned(
        override val cardId: String,
        val title: String,
        val note: String? = null,
    ) : TaskNotice

    data class Accepted(
        override val cardId: String,
        val title: String,
        val points: Int,
    ) : TaskNotice

    data class Rejected(
        override val cardId: String,
        val title: String,
        val reason: String?,
        /** Nur gesetzt, wenn sich die Notiz zugleich geändert hat. */
        val note: String? = null,
    ) : TaskNotice

    /** Notiz an einer Karte in TODO ergänzt oder geändert (REQ-TASK-032). */
    data class NoteChanged(
        override val cardId: String,
        val title: String,
        val note: String,
    ) : TaskNotice
}
