package de.familyplanner.core.member

import de.familyplanner.core.error.AppException
import de.familyplanner.core.fakes.InMemoryMemberRepository
import de.familyplanner.core.fakes.aMember
import kotlinx.coroutines.test.runTest
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ParticipantsTest {
    private val members = InMemoryMemberRepository()

    private suspend fun member(minute: Int) =
        members.create(aMember().copy(createdAt = Instant.parse("2026-10-12T09:00:00Z").plusSeconds(minute * 60L))).id

    @Test
    fun `REQ-LEIS-010 participants are deduplicated and ordered like the member list`() =
        runTest {
            val first = member(1)
            val second = member(2)

            val result = validatedParticipants(listOf(second.value, second.value, first.value), members)

            assertEquals(listOf(first, second), result)
        }

    @Test
    fun `REQ-LEIS-010 at least one participant is required`() =
        runTest {
            assertFailsWith<AppException.Validation> { validatedParticipants(emptyList(), members) }
        }

    @Test
    fun `REQ-LEIS-010 unknown participant is rejected`() =
        runTest {
            member(1)

            assertFailsWith<AppException.Validation> { validatedParticipants(listOf(UUID.randomUUID().toString()), members) }
        }

    @Test
    fun `REQ-LEIS-010 more than twenty participants are rejected`() =
        runTest {
            val ids = (1..PARTICIPANTS_MAX + 1).map { member(it).value }

            assertFailsWith<AppException.Validation> { validatedParticipants(ids, members) }
            assertEquals(PARTICIPANTS_MAX, validatedParticipants(ids.dropLast(1), members).size)
        }
}
