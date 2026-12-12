package de.familyplanner.calendar.entry

import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role

/** Who performs a request. */
data class Actor(
    val id: MemberId,
    val role: Role,
) {
    val isParent: Boolean get() = role == Role.PARENT
}
