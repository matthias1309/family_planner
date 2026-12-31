package de.familyplanner.meals.persistence

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals

class MealsMigrationV23Test {
    @TempDir
    lateinit var dir: Path

    private fun Connection.runMigration(name: String) {
        val sql = checkNotNull(javaClass.getResource("/db/migration/$name")) { "missing $name" }.readText()
        createStatement().use { statement ->
            sql
                .split(";")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach(statement::execute)
        }
    }

    private fun Connection.execute(sql: String) = createStatement().use { it.execute(sql) }

    private fun Connection.insertRecipe(id: String) =
        execute(
            "INSERT INTO meal_recipes(id, name, name_key, servings, created_by, created_at, updated_at) " +
                "VALUES ('$id', '$id', '$id', 4, 'm1', 0, 0)",
        )

    private fun Connection.insertDish(
        id: String,
        day: Int,
        recipeId: String? = null,
    ) = execute(
        "INSERT INTO meal_dishes(id, meal_date, cook_member_id, name, recipe_id, created_at, updated_at) " +
            "VALUES ('$id', '2026-10-$day', 'm1', 'Gericht', ${recipeId?.let { "'$it'" } ?: "NULL"}, 0, 0)",
    )

    private fun Connection.insertCourse(
        dishId: String,
        course: String,
        recipeId: String,
    ) = execute(
        "INSERT INTO meal_dish_courses(dish_id, course, name, recipe_id, servings) " +
            "VALUES ('$dishId', '$course', 'Gang', '$recipeId', 4)",
    )

    private fun Connection.pairs(sql: String): List<Pair<String, String?>> =
        createStatement().use { statement ->
            val rows = statement.executeQuery(sql)
            buildList { while (rows.next()) add(rows.getString(1) to rows.getString(2)) }
        }

    @Test
    fun `REQ-MEAL-086 existing recipes get an unconfirmed meal type from how they were planned`() {
        DriverManager.getConnection("jdbc:sqlite:${dir.resolve("t.db")}").use { connection ->
            // Arrange
            listOf(
                "V1__auth.sql",
                "V2__meals_attendance.sql",
                "V3__meals_plan.sql",
                "V4__meals_submissions.sql",
                "V5__meals_recipes.sql",
                "V22__meals_dish_courses.sql",
            ).forEach { connection.runMigration(it) }
            connection.execute("INSERT INTO members(id, name, role, created_at) VALUES ('m1', 'Mama', 'PARENT', 0)")
            listOf("onlyDessert", "mainAndDessert", "starterAndDessert", "neverPlanned").forEach { connection.insertRecipe(it) }
            connection.insertDish("d1", 20)
            connection.insertDish("d2", 21, "mainAndDessert")
            connection.insertDish("d3", 22)
            connection.insertCourse("d1", "DESSERT", "onlyDessert")
            connection.insertCourse("d1", "STARTER", "starterAndDessert")
            connection.insertCourse("d2", "DESSERT", "mainAndDessert")
            connection.insertCourse("d3", "DESSERT", "starterAndDessert")

            // Act
            connection.runMigration("V23__meals_recipe_categories.sql")

            // Assert
            assertEquals(
                listOf(
                    "mainAndDessert" to "MAIN",
                    "neverPlanned" to "MAIN",
                    "onlyDessert" to "DESSERT",
                    "starterAndDessert" to "DESSERT",
                    "starterAndDessert" to "STARTER",
                ),
                connection.pairs("SELECT recipe_id, meal_type FROM meal_recipe_meal_types ORDER BY recipe_id, meal_type"),
            )
            assertEquals(
                listOf(null),
                connection.pairs("SELECT DISTINCT 'x', categorized_at FROM meal_recipes").map { it.second },
            )
            assertEquals(emptyList(), connection.pairs("SELECT recipe_id, main_ingredient FROM meal_recipe_main_ingredients"))
        }
    }
}
