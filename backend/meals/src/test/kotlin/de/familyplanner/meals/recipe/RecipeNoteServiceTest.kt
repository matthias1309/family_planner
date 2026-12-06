package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
import de.familyplanner.meals.fakes.PlanFixture
import de.familyplanner.meals.fakes.lines
import kotlinx.coroutines.test.runTest
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RecipeNoteServiceTest {
    private val fixture = PlanFixture()
    private val service = fixture.recipeNotes

    private suspend fun recipeId(): RecipeId {
        val parent = fixture.parent()
        return fixture.recipes.create(parent.id, RecipeInput("Carbonara", 4, lines("Nudeln"), listOf("Kochen"), null)).id
    }

    @Test
    fun `REQ-MEAL-065 child saves own note with author and time`() =
        runTest {
            // Arrange
            val id = recipeId()
            val child = fixture.child()

            // Act
            val notes = service.saveOwn(child, id, "  weniger Salz  ")

            // Assert
            assertEquals(1, notes.size)
            assertEquals(child.id, notes.single().author)
            assertEquals("weniger Salz", notes.single().text)
            assertEquals(fixture.clock.instant(), notes.single().updatedAt)
        }

    @Test
    fun `REQ-MEAL-065 saving again replaces the note and updates the time`() =
        runTest {
            // Arrange
            val id = recipeId()
            val child = fixture.child()
            service.saveOwn(child, id, "alt")
            fixture.clock.advance(Duration.ofMinutes(1))

            // Act
            val notes = service.saveOwn(child, id, "neu")

            // Assert
            assertEquals(listOf("neu"), notes.map { it.text })
            assertEquals(fixture.clock.instant(), notes.single().updatedAt)
        }

    @Test
    fun `REQ-MEAL-065 blank or too long text is rejected`() =
        runTest {
            // Arrange
            val id = recipeId()
            val child = fixture.child()

            // Act / Assert
            assertFailsWith<AppException.Validation> { service.saveOwn(child, id, "") }
            assertFailsWith<AppException.Validation> { service.saveOwn(child, id, "   ") }
            assertFailsWith<AppException.Validation> { service.saveOwn(child, id, "x".repeat(NOTE_TEXT_MAX + 1)) }
            assertEquals(
                NOTE_TEXT_MAX,
                service
                    .saveOwn(child, id, "x".repeat(NOTE_TEXT_MAX))
                    .single()
                    .text.length,
            )
        }

    @Test
    fun `REQ-MEAL-064 notes are listed newest first`() =
        runTest {
            // Arrange
            val id = recipeId()
            val parent = fixture.parent()
            val child = fixture.child()
            service.saveOwn(parent, id, "erst")
            fixture.clock.advance(Duration.ofMinutes(1))
            service.saveOwn(child, id, "später")

            // Act
            val notes = service.list(id)

            // Assert
            assertEquals(listOf("später", "erst"), notes.map { it.text })
        }

    @Test
    fun `REQ-MEAL-064 notes with equal time are ordered by member id`() {
        // Arrange
        val at = java.time.Instant.parse("2026-10-14T10:00:00Z")
        val id = RecipeId("r")
        val notes =
            listOf("b", "a").map {
                RecipeNote(
                    id,
                    de.familyplanner.core.member
                        .MemberId(it),
                    "t",
                    at,
                )
            }

        // Act / Assert
        assertEquals(listOf("a", "b"), notes.newestFirst().map { it.author.value })
    }

    @Test
    fun `REQ-MEAL-064 unknown recipe is not found`() =
        runTest {
            assertFailsWith<AppException.NotFound> { service.list(RecipeId("missing")) }
            assertFailsWith<AppException.NotFound> { service.saveOwn(fixture.child(), RecipeId("missing"), "x") }
        }

    @Test
    fun `REQ-MEAL-066 member deletes own note and deleting again succeeds`() =
        runTest {
            // Arrange
            val id = recipeId()
            val child = fixture.child()
            service.saveOwn(child, id, "x")

            // Act
            val first = service.deleteOwn(child, id)
            val second = service.deleteOwn(child, id)

            // Assert
            assertTrue(first.isEmpty())
            assertTrue(second.isEmpty())
        }

    @Test
    fun `REQ-MEAL-067 child cannot delete another member's note`() =
        runTest {
            // Arrange
            val id = recipeId()
            val parent = fixture.parent()
            val child = fixture.child()
            service.saveOwn(parent, id, "Elternnotiz")

            // Act / Assert
            assertFailsWith<AppException.Forbidden> { service.delete(child, id, parent.id) }
            assertEquals(1, service.list(id).size)
        }

    @Test
    fun `REQ-MEAL-068 parent deletes a child's note`() =
        runTest {
            // Arrange
            val id = recipeId()
            val parent = fixture.parent()
            val child = fixture.child()
            service.saveOwn(child, id, "Kindnotiz")

            // Act
            val notes = service.delete(parent, id, child.id)

            // Assert
            assertTrue(notes.isEmpty())
        }

    @Test
    fun `REQ-MEAL-067 forbidden comes before not found`() =
        runTest {
            val parent = fixture.parent()
            assertFailsWith<AppException.Forbidden> { service.delete(fixture.child(), RecipeId("missing"), parent.id) }
        }

    @Test
    fun `REQ-MEAL-066 delete on unknown recipe is not found`() =
        runTest {
            assertFailsWith<AppException.NotFound> { service.deleteOwn(fixture.child(), RecipeId("missing")) }
        }
}
