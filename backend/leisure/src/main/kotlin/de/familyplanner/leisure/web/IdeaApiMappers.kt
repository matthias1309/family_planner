package de.familyplanner.leisure.web

import de.familyplanner.core.auth.DevicePrincipal
import de.familyplanner.leisure.idea.Actor
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaCost
import de.familyplanner.leisure.idea.IdeaDuration
import de.familyplanner.leisure.idea.IdeaInput
import de.familyplanner.leisure.idea.IdeaSetting
import de.familyplanner.api.model.Idea as ApiIdea
import de.familyplanner.api.model.IdeaCost as ApiIdeaCost
import de.familyplanner.api.model.IdeaDuration as ApiIdeaDuration
import de.familyplanner.api.model.IdeaInput as ApiIdeaInput
import de.familyplanner.api.model.IdeaSetting as ApiIdeaSetting
import de.familyplanner.api.model.IdeaStatus as ApiIdeaStatus

fun DevicePrincipal.toActor() = Actor(memberId, role)

fun ApiIdeaInput.toInput() =
    IdeaInput(
        title = title,
        emoji = emoji,
        note = note,
        link = link,
        setting = setting?.let { IdeaSetting.valueOf(it.name) },
        cost = cost?.let { IdeaCost.valueOf(it.name) },
        duration = duration?.let { IdeaDuration.valueOf(it.name) },
    )

fun Idea.toApi() =
    ApiIdea(
        id = id.value,
        title = title,
        emoji = emoji,
        note = note,
        link = link,
        setting = setting?.let { ApiIdeaSetting.valueOf(it.name) },
        cost = cost?.let { ApiIdeaCost.valueOf(it.name) },
        duration = duration?.let { ApiIdeaDuration.valueOf(it.name) },
        status = ApiIdeaStatus.valueOf(status.name),
        rejectionReason = rejectionReason,
        authorId = authorId.value,
        voterIds = voterIds.map { it.value },
        createdAt = createdAt.toString(),
        updatedAt = updatedAt.toString(),
        decidedAt = decidedAt?.toString(),
    )
