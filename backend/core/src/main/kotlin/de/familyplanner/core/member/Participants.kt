package de.familyplanner.core.member

import de.familyplanner.core.error.AppException

const val PARTICIPANTS_MAX = 20

/** Deduplicates [ids], requires 1..[PARTICIPANTS_MAX] known members and returns them in member-list order. */
suspend fun validatedParticipants(
    ids: List<String>,
    members: MemberRepository,
): List<MemberId> {
    val wanted = ids.map(::MemberId).toSet()
    requireValid(wanted.isNotEmpty(), "Mindestens eine Person muss teilnehmen")
    requireValid(wanted.size <= PARTICIPANTS_MAX, "Zu viele Teilnehmende")
    val known = members.findAll().map { it.id }.filter { it in wanted }
    requireValid(known.size == wanted.size, "Unbekanntes Mitglied")
    return known
}

private fun requireValid(
    condition: Boolean,
    message: String,
) {
    if (!condition) throw AppException.Validation(message)
}
