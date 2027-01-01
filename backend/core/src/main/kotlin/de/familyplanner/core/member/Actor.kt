package de.familyplanner.core.member

/** Who performs a request. */
data class Actor(
    val id: MemberId,
    val role: Role,
) {
    val isParent: Boolean get() = role == Role.PARENT
}
