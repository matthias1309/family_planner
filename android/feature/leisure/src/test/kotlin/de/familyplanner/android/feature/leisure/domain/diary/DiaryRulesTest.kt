package de.familyplanner.android.feature.leisure.domain.diary

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.feature.leisure.fakes.diaryEntry
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiaryRulesTest {
    private val loved = DiaryRating("p-1", Mood.LOVED, null)
    private val liked = DiaryRating("c-1", Mood.LIKED, "Schön")

    @Test
    fun `REQ-LEIS-023 mood counts follow the mood order and skip zeros`() {
        val counts = moodCounts(listOf(liked, loved, loved.copy(memberId = "c-2")))

        assertEquals(listOf(Mood.LOVED to 2, Mood.LIKED to 1), counts)
        assertEquals(emptyList(), moodCounts(emptyList()))
    }

    @Test
    fun `REQ-LEIS-021 own rating is found by member`() {
        val entry = diaryEntry("d", ratings = listOf(loved, liked))

        assertEquals(liked, entry.ratingOf("c-1"))
        assertNull(entry.ratingOf("c-2"))
    }

    @Test
    fun `REQ-LEIS-021 rating needs a mood and at most 200 characters`() {
        assertIs<AppError.Validation>(validateRating(null, ""))
        assertIs<AppError.Validation>(validateRating(Mood.OKAY, "a".repeat(201)))
        assertNull(validateRating(Mood.OKAY, " " + "a".repeat(200) + " "))
    }

    @Test
    fun `REQ-LEIS-020 completion needs 1 to 20 participants`() {
        assertIs<AppError.Validation>(validateCompletion(emptyList()))
        assertIs<AppError.Validation>(validateCompletion(List(21) { "m-$it" }))
        assertNull(validateCompletion(listOf("p-1")))
    }

    @Test
    fun `REQ-LEIS-023 only entries with an idea can be repeated`() {
        assertTrue(diaryEntry("d").canRepeat)
        assertFalse(diaryEntry("d", ideaId = null).canRepeat)
    }
}
