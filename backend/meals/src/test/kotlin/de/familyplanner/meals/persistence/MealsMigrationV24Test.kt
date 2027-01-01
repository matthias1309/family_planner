package de.familyplanner.meals.persistence

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MealsMigrationV24Test {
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

    private fun Connection.single(sql: String): String? =
        createStatement().use { statement ->
            val rows = statement.executeQuery(sql)
            check(rows.next())
            rows.getString(1)
        }

    @Test
    fun `REQ-MEAL-095 existing recipes stay categorized and have unconfirmed diets`() {
        DriverManager.getConnection("jdbc:sqlite:${dir.resolve("t.db")}").use { connection ->
            // Arrange
            listOf(
                "V1__auth.sql",
                "V2__meals_attendance.sql",
                "V3__meals_plan.sql",
                "V4__meals_submissions.sql",
                "V5__meals_recipes.sql",
                "V22__meals_dish_courses.sql",
                "V23__meals_recipe_categories.sql",
            ).forEach { connection.runMigration(it) }
            connection.execute("INSERT INTO members(id, name, role, created_at) VALUES ('m1', 'Mama', 'PARENT', 0)")
            connection.execute(
                "INSERT INTO meal_recipes(id, name, name_key, servings, created_by, created_at, updated_at, categorized_at) " +
                    "VALUES ('r1', 'r1', 'r1', 4, 'm1', 0, 0, 42)",
            )

            // Act
            connection.runMigration("V24__meals_recipe_diets.sql")

            // Assert
            assertEquals("42", connection.single("SELECT categorized_at FROM meal_recipes"))
            assertNull(connection.single("SELECT diets_confirmed_at FROM meal_recipes"))
            assertEquals("0", connection.single("SELECT COUNT(*) FROM meal_recipe_diets"))
        }
    }
}
