package de.familyplanner.android.feature.leisure.domain

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ValidationTest {
    private val valid = IdeaDraft(title = "  Eis ", emoji = "🍦")

    @Test
    fun `REQ-LEIS-001 title needs 1 to 40 characters after trimming`() {
        assertNull(validateIdea(valid))
        assertNull(validateIdea(valid.copy(title = "a".repeat(40))))
        assertNotNull(validateIdea(valid.copy(title = "   ")))
        assertNotNull(validateIdea(valid.copy(title = "a".repeat(41))))
    }

    @Test
    fun `REQ-LEIS-001 symbol is required and note is limited`() {
        assertNotNull(validateIdea(valid.copy(emoji = " ")))
        assertNotNull(validateIdea(valid.copy(emoji = "x".repeat(17))))
        assertNotNull(validateIdea(valid.copy(note = "x".repeat(501))))
    }

    @Test
    fun `REQ-LEIS-001 link must be a web address`() {
        listOf("ftp://x.de", "https://", "kein link", "javascript:alert(1)", "https://a.de/" + "x".repeat(500)).forEach {
            assertNotNull(validateIdea(valid.copy(link = it)), it)
        }
        listOf("", "HTTPS://a.de", "http://a.de/pfad?x=1").forEach { assertNull(validateIdea(valid.copy(link = it)), it) }
    }

    @Test
    fun `REQ-LEIS-002 rejection needs a reason of at most 200 characters`() {
        assertNotNull(validateRejection("  "))
        assertNotNull(validateRejection("x".repeat(201)))
        assertNull(validateRejection("Zu teuer"))
    }

    @Test
    fun `REQ-LEIS-001 draft of an idea keeps all fields`() {
        val idea =
            de.familyplanner.android.feature.leisure.fakes
                .idea("i-1", note = "n", link = "https://a.de", cost = IdeaCost.LOW)

        val draft = IdeaDraft.of(idea)

        assertEquals(listOf("i-1", "n", "https://a.de"), listOf(draft.ideaId, draft.note, draft.link))
        assertEquals(IdeaCost.LOW, draft.cost)
    }
}
