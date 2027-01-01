package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.data.parseInstant
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaCost
import de.familyplanner.android.feature.leisure.domain.IdeaDraft
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.domain.IdeaSetting
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.api.model.IdeaInput
import de.familyplanner.api.model.Idea as ApiIdea
import de.familyplanner.api.model.IdeaCost as ApiIdeaCost
import de.familyplanner.api.model.IdeaDuration as ApiIdeaDuration
import de.familyplanner.api.model.IdeaSetting as ApiIdeaSetting

/** `null` bei unlesbarem Datum oder unbekanntem Status (Serverfehler). */
internal fun ApiIdea.toDomain(): Idea? {
    val created = parseInstant(createdAt)
    val decided = parseInstant(decidedAt)
    val parsedStatus = IdeaStatus.entries.firstOrNull { it.name == status.name }
    val isDecisionUnreadable = decidedAt != null && decided == null
    if (created == null || parsedStatus == null || isDecisionUnreadable) return null
    return Idea(
        id = id,
        title = title,
        emoji = emoji,
        note = note,
        link = link,
        setting = setting?.let { IdeaSetting.valueOf(it.name) },
        cost = cost?.let { IdeaCost.valueOf(it.name) },
        duration = duration?.let { IdeaDuration.valueOf(it.name) },
        status = parsedStatus,
        rejectionReason = rejectionReason,
        authorId = authorId,
        voterIds = voterIds,
        createdAt = created,
        version = updatedAt,
        decidedAt = decided,
    )
}

internal fun IdeaDraft.toInput() =
    IdeaInput(
        title = title,
        emoji = emoji,
        note = note.ifEmpty { null },
        link = link.ifEmpty { null },
        setting = setting?.let { ApiIdeaSetting.valueOf(it.name) },
        cost = cost?.let { ApiIdeaCost.valueOf(it.name) },
        duration = duration?.let { ApiIdeaDuration.valueOf(it.name) },
    )
