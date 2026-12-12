package de.familyplanner.calendar.persistence

import org.jetbrains.exposed.v1.core.Table

object CalendarEntriesTable : Table("calendar_entries") {
    val id = varchar("id", ID_LENGTH)
    val title = varchar("title", TITLE_LENGTH)
    val emoji = varchar("emoji", EMOJI_LENGTH)
    val note = varchar("note", NOTE_LENGTH).nullable()
    val startDate = varchar("start_date", DATE_LENGTH)
    val startTime = varchar("start_time", TIME_LENGTH).nullable()
    val endDate = varchar("end_date", DATE_LENGTH).nullable()
    val endTime = varchar("end_time", TIME_LENGTH).nullable()
    val lastDate = varchar("last_date", DATE_LENGTH)
    val originSource = varchar("source", SOURCE_LENGTH).nullable()
    val originSourceId = varchar("source_id", ID_LENGTH).nullable()
    val originTargetType = varchar("target_type", SOURCE_LENGTH).nullable()
    val originTargetId = varchar("target_id", ID_LENGTH).nullable()
    val createdBy = varchar("created_by", ID_LENGTH).nullable()
    val createdAt = long("created_at")
    val updatedAt = long("updated_at")

    override val primaryKey = PrimaryKey(id)
}

object CalendarParticipantsTable : Table("calendar_entry_participants") {
    val entryId = varchar("entry_id", ID_LENGTH)
    val memberId = varchar("member_id", ID_LENGTH)
    val position = integer("position")

    override val primaryKey = PrimaryKey(entryId, memberId)
}

private const val ID_LENGTH = 36
private const val TITLE_LENGTH = 40
private const val EMOJI_LENGTH = 16
private const val NOTE_LENGTH = 500
private const val DATE_LENGTH = 10
private const val TIME_LENGTH = 5
private const val SOURCE_LENGTH = 40
