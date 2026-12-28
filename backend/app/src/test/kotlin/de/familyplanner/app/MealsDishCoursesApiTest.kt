package de.familyplanner.app

import de.familyplanner.api.model.Dish
import de.familyplanner.api.model.DishCourse
import de.familyplanner.api.model.DishCourseType
import de.familyplanner.api.model.DishResponse
import de.familyplanner.api.model.DishStatus
import de.familyplanner.api.model.RecipeResponse
import de.familyplanner.api.model.ShoppingListResponse
import de.familyplanner.api.model.WeekPlanResponse
import io.ktor.client.HttpClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val DISHES = "/api/v1/meals/dishes"
private const val WEEK = "2026-10-19"
private const val TUESDAY = "2026-10-20"
private const val DESSERT = """{"type":"DESSERT","name":"Apfelringe","ingredients":[{"name":"Apfel","quantity":3}]}"""
private const val STARTER = """{"type":"STARTER","name":"Salat","ingredients":[]}"""

class MealsDishCoursesApiTest {
    @TempDir
    lateinit var dir: Path

    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }

    /** [courses] is the raw JSON value of the field; null leaves the field out, as older apps do. */
    private fun body(
        cookId: String,
        courses: String? = null,
    ): String {
        val field = courses?.let { ""","courses":$it""" }.orEmpty()
        return """{"date":"$TUESDAY","cookId":"$cookId","name":"Kartoffelsuppe","ingredients":["Kartoffeln"]$field}"""
    }

    private suspend fun HttpResponse.dish(): Dish = checkNotNull(json.decodeFromString<DishResponse>(bodyAsText()).data)

    private suspend fun HttpClient.plannedDish(token: String): Dish {
        val response = call(HttpMethod.Get, "/api/v1/meals/weeks/$WEEK/plan", token)
        val plan = checkNotNull(json.decodeFromString<WeekPlanResponse>(response.bodyAsText()).data)
        return checkNotNull(plan.days.single { it.date == TUESDAY }.dish)
    }

    private fun List<DishCourse>?.names() = orEmpty().map { it.name }

    @Test
    fun `REQ-MEAL-081 dish with starter and dessert shows up in the week plan`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val parentId = client.memberIdOf(family.parentToken)

            val created = client.call(HttpMethod.Post, DISHES, family.parentToken, body(parentId, "[$DESSERT,$STARTER]"))
            val courses = client.plannedDish(family.childToken).courses

            assertEquals(HttpStatusCode.Created, created.status)
            assertEquals(listOf(DishCourseType.STARTER, DishCourseType.DESSERT), courses?.map { it.type })
            assertEquals(listOf("Apfel"), courses?.last()?.ingredients?.map { it.name })
        }

    @Test
    fun `REQ-MEAL-081 older app update keeps courses and empty list removes them`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val parentId = client.memberIdOf(family.parentToken)
            val token = family.parentToken
            val id = client.call(HttpMethod.Post, DISHES, token, body(parentId, "[$DESSERT]")).dish().id

            listOf(null, "null").forEach { courses ->
                val updated = client.call(HttpMethod.Put, "$DISHES/$id", token, body(parentId, courses))
                assertEquals(HttpStatusCode.OK, updated.status)
                assertEquals(listOf("Apfelringe"), client.plannedDish(token).courses.names())
            }
            client.call(HttpMethod.Put, "$DISHES/$id", token, body(parentId, "[]"))

            assertEquals(emptyList(), client.plannedDish(token).courses.names())
        }

    @Test
    fun `REQ-MEAL-082 child adds dessert to own dish but not to another cook's`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            client.makeChildCook(family)
            val parentId = client.memberIdOf(family.parentToken)

            val own = client.call(HttpMethod.Post, DISHES, family.childToken, body(family.childId, "[$DESSERT]"))
            val other = client.call(HttpMethod.Post, DISHES, family.childToken, body(parentId, "[$DESSERT]"))

            assertEquals(HttpStatusCode.Created, own.status)
            assertEquals(DishStatus.SUBMITTED, own.dish().status)
            assertEquals(HttpStatusCode.Forbidden, other.status)
        }

    @Test
    fun `REQ-MEAL-081 invalid courses are rejected with 400`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val parentId = client.memberIdOf(family.parentToken)
            val recipeId = UUID.randomUUID()

            suspend fun statusFor(
                courses: String,
                violatesSchema: Boolean = false,
            ) = client
                .call(
                    HttpMethod.Post,
                    DISHES,
                    family.parentToken,
                    body(parentId, courses),
                    invalidRequestExpected = violatesSchema,
                ).status

            fun dessert(
                name: String = "Eis",
                ingredients: Int = 0,
                extra: String = "",
            ): String {
                val list = (1..ingredients).joinToString(",") { """{"name":"Zutat $it"}""" }
                return """{"type":"DESSERT","name":"$name","ingredients":[$list]$extra}"""
            }

            val statuses =
                listOf(
                    statusFor("[$DESSERT,$DESSERT]"),
                    statusFor("""[${dessert(extra = ""","recipeId":"$recipeId"""")}]"""),
                    statusFor("""[${dessert(name = "   ")}]"""),
                    statusFor("""[{"type":"SNACK","name":"Eis","ingredients":[]}]""", violatesSchema = true),
                    statusFor("[${dessert(name = "x".repeat(61))}]", violatesSchema = true),
                    statusFor("[${dessert(ingredients = 31)}]", violatesSchema = true),
                )

            assertEquals(List(statuses.size) { HttpStatusCode.BadRequest }, statuses)
        }

    @Test
    fun `REQ-MEAL-084 course from a recipe keeps reference and servings`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val parentId = client.memberIdOf(family.parentToken)
            val token = family.parentToken
            val recipe = """{"name":"Pudding","servings":4,"ingredients":[{"name":"Milch"}],"steps":["Kochen"]}"""
            val created = client.call(HttpMethod.Post, "/api/v1/meals/recipes", token, recipe)
            val recipeId = checkNotNull(json.decodeFromString<RecipeResponse>(created.bodyAsText()).data).id

            fun fromRecipe(id: String) =
                """[{"type":"DESSERT","name":"Pudding","ingredients":[{"name":"Milch"}],"recipeId":"$id","servings":3}]"""

            val saved = client.call(HttpMethod.Post, DISHES, token, body(parentId, fromRecipe(recipeId)))
            val dish = client.plannedDish(token)
            val unknown = client.call(HttpMethod.Put, "$DISHES/${dish.id}", token, body(parentId, fromRecipe("${UUID.randomUUID()}")))

            assertEquals(HttpStatusCode.Created, saved.status)
            assertEquals(recipeId to 3, dish.courses?.single()?.let { it.recipeId to it.servings })
            assertNull(dish.recipeId)
            assertEquals(HttpStatusCode.NotFound, unknown.status)
        }

    @Test
    fun `REQ-MEAL-085 shopping list contains the dessert once the dish is approved`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            client.makeChildCook(family)
            val id = client.call(HttpMethod.Post, DISHES, family.childToken, body(family.childId, "[$DESSERT]")).dish().id

            client.call(HttpMethod.Post, "$DISHES/$id/approval", family.parentToken)
            val response = client.call(HttpMethod.Get, "/api/v1/meals/weeks/$WEEK/shopping-list", family.parentToken)
            val entries = checkNotNull(json.decodeFromString<ShoppingListResponse>(response.bodyAsText()).data).propertyEntries

            assertEquals(listOf("Apfel", "Kartoffeln"), entries.map { it.name })
            assertEquals(listOf("Apfelringe"), entries.first().sources.map { it.dishName })
        }
}
