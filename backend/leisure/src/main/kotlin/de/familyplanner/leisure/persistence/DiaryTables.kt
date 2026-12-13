package de.familyplanner.leisure.persistence

import de.familyplanner.leisure.diary.COMMENT_MAX
import org.jetbrains.exposed.v1.core.Table

object LeisureDiaryEntriesTable : Table("leisure_diary_entries") {
    val id = varchar("id", ID_LENGTH)
    val activityId = varchar("activity_id", ID_LENGTH).nullable()
    val ideaId = varchar("idea_id", ID_LENGTH).nullable()
    val title = varchar("title", TITLE_LENGTH)
    val emoji = varchar("emoji", EMOJI_LENGTH)
    val startDate = varchar("start_date", DATE_LENGTH)
    val startTime = varchar("start_time", TIME_LENGTH).nullable()
    val endDate = varchar("end_date", DATE_LENGTH).nullable()
    val endTime = varchar("end_time", TIME_LENGTH).nullable()
    val completedBy = varchar("completed_by", ID_LENGTH).nullable()
    val completedAt = long("completed_at")

    override val primaryKey = PrimaryKey(id)
}

object LeisureDiaryParticipantsTable : Table("leisure_diary_participants") {
    val entryId = varchar("entry_id", ID_LENGTH)
    val memberId = varchar("member_id", ID_LENGTH)
    val position = integer("position")

    override val primaryKey = PrimaryKey(entryId, memberId)
}

object LeisureDiaryRatingsTable : Table("leisure_diary_ratings") {
    val entryId = varchar("entry_id", ID_LENGTH)
    val memberId = varchar("member_id", ID_LENGTH)
    val mood = varchar("mood", ENUM_LENGTH)
    val comment = varchar("comment", COMMENT_MAX).nullable()
    val ratedAt = long("rated_at")

    override val primaryKey = PrimaryKey(entryId, memberId)
}
