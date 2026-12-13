package de.familyplanner.leisure.persistence

import org.jetbrains.exposed.v1.core.Table

object LeisureIdeasTable : Table("leisure_ideas") {
    val id = varchar("id", ID_LENGTH)
    val title = varchar("title", TITLE_LENGTH)
    val emoji = varchar("emoji", EMOJI_LENGTH)
    val note = varchar("note", NOTE_LENGTH).nullable()
    val link = varchar("link", LINK_LENGTH).nullable()
    val setting = varchar("setting", ENUM_LENGTH).nullable()
    val cost = varchar("cost", ENUM_LENGTH).nullable()
    val duration = varchar("duration", ENUM_LENGTH).nullable()
    val status = varchar("status", ENUM_LENGTH)
    val rejectionReason = varchar("rejection_reason", REASON_LENGTH).nullable()
    val authorId = varchar("author_id", ID_LENGTH)
    val decidedBy = varchar("decided_by", ID_LENGTH).nullable()
    val decidedAt = long("decided_at").nullable()
    val createdAt = long("created_at")
    val updatedAt = long("updated_at")

    override val primaryKey = PrimaryKey(id)
}

object LeisureIdeaVotesTable : Table("leisure_idea_votes") {
    val ideaId = varchar("idea_id", ID_LENGTH)
    val memberId = varchar("member_id", ID_LENGTH)
    val votedAt = long("voted_at")

    override val primaryKey = PrimaryKey(ideaId, memberId)
}

object LeisureActivitiesTable : Table("leisure_activities") {
    val id = varchar("id", ID_LENGTH)
    val ideaId = varchar("idea_id", ID_LENGTH)
    val startDate = varchar("start_date", DATE_LENGTH)
    val startTime = varchar("start_time", TIME_LENGTH).nullable()
    val endDate = varchar("end_date", DATE_LENGTH).nullable()
    val endTime = varchar("end_time", TIME_LENGTH).nullable()
    val lastDate = varchar("last_date", DATE_LENGTH)
    val status = varchar("status", ENUM_LENGTH)
    val createdBy = varchar("created_by", ID_LENGTH).nullable()
    val createdAt = long("created_at")
    val updatedAt = long("updated_at")
    val cancelledAt = long("cancelled_at").nullable()

    override val primaryKey = PrimaryKey(id)
}

object LeisureActivityParticipantsTable : Table("leisure_activity_participants") {
    val activityId = varchar("activity_id", ID_LENGTH)
    val memberId = varchar("member_id", ID_LENGTH)
    val position = integer("position")

    override val primaryKey = PrimaryKey(activityId, memberId)
}

internal const val ID_LENGTH = 36
internal const val TITLE_LENGTH = 40
internal const val EMOJI_LENGTH = 16
internal const val NOTE_LENGTH = 500
internal const val LINK_LENGTH = 500
internal const val ENUM_LENGTH = 10
internal const val REASON_LENGTH = 200
internal const val DATE_LENGTH = 10
internal const val TIME_LENGTH = 5
