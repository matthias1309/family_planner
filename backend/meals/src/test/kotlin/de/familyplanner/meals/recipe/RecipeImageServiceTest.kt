package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.member.Actor
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import de.familyplanner.meals.fakes.InMemoryRecipeImageRepository
import de.familyplanner.meals.fakes.InMemoryRecipeRepository
import de.familyplanner.meals.fakes.jpeg
import de.familyplanner.meals.fakes.lines
import kotlinx.coroutines.test.runTest
import java.time.Instant
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class RecipeImageServiceTest {
    private val now = Instant.parse("2026-10-14T10:00:00Z")
    private val recipes = InMemoryRecipeRepository()
    private val images = InMemoryRecipeImageRepository(recipes)
    private val service = RecipeImageService(images, MutableClock(now))
    private val parent = Actor(MemberId("p1"), Role.PARENT)
    private val child = Actor(MemberId("c1"), Role.CHILD)
    private val recipeId = RecipeId("r1")

    @BeforeTest
    fun setUp() =
        runTest {
            recipes.createIfNameFree(Recipe(recipeId, "Carbonara", 4, lines("Nudeln"), emptyList(), null, parent.id), now)
        }

    @Test
    fun `REQ-MEAL-076 parent sets and replaces image with new id`() =
        runTest {
            // Act
            val first = service.save(parent, recipeId, jpeg(marker = 1))
            val second = service.save(parent, recipeId, jpeg(marker = 2))

            // Assert
            assertNotEquals(first, second)
            val stored = service.get(recipeId)
            assertEquals(second, stored.imageId)
            assertEquals(now, stored.updatedAt)
            assertContentEquals(jpeg(marker = 2), stored.content)
        }

    @Test
    fun `REQ-MEAL-076 child cannot set or delete image`() =
        runTest {
            val id = service.save(parent, recipeId, jpeg())

            assertFailsWith<AppException.Forbidden> { service.save(child, recipeId, jpeg(marker = 9)) }
            assertFailsWith<AppException.Forbidden> { service.delete(child, recipeId) }

            assertEquals(id, service.get(recipeId).imageId)
        }

    @Test
    fun `REQ-MEAL-076 role is checked before content and recipe`() =
        runTest {
            assertFailsWith<AppException.Forbidden> { service.save(child, RecipeId("missing"), ByteArray(0)) }
        }

    @Test
    fun `REQ-MEAL-077 invalid image is rejected and old image stays`() =
        runTest {
            val id = service.save(parent, recipeId, jpeg())

            assertFailsWith<AppException.Validation> { service.save(parent, recipeId, "kein Bild".toByteArray()) }

            assertEquals(id, service.get(recipeId).imageId)
        }

    @Test
    fun `REQ-MEAL-076 delete removes the image and may be repeated`() =
        runTest {
            service.save(parent, recipeId, jpeg())

            service.delete(parent, recipeId)
            service.delete(parent, recipeId)

            assertFailsWith<AppException.NotFound> { service.get(recipeId) }
        }

    @Test
    fun `REQ-MEAL-076 unknown recipe returns not found`() =
        runTest {
            val missing = RecipeId("missing")

            assertFailsWith<AppException.NotFound> { service.get(missing) }
            assertFailsWith<AppException.NotFound> { service.save(parent, missing, jpeg()) }
            assertFailsWith<AppException.NotFound> { service.delete(parent, missing) }
        }
}
