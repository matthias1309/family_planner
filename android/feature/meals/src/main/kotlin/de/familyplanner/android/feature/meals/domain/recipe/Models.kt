package de.familyplanner.android.feature.meals.domain.recipe

import java.time.Instant
import java.time.LocalDate

/** Zutat (ADR-0012): Name Pflicht, Menge und Einheit optional. Eine Freitextzeile ist eine Zutat nur mit Name. */
data class Ingredient(
    val name: String,
    val quantity: Double? = null,
    val unit: String? = null,
)

data class RecipeSummary(
    val id: String,
    val name: String,
    val servings: Int,
    /** Wechselt bei jedem Ersetzen des Bildes (Cache-Schlüssel, ADR-0020); `null` = ohne Bild. */
    val imageId: String? = null,
    val categories: RecipeCategories = RecipeCategories(),
    /** `false`, solange kein Elternteil die Zuordnung gespeichert hat. */
    val categorized: Boolean = true,
    /** In Rezeptreihenfolge, für Suche und Vorschlag. */
    val ingredientNames: List<String> = emptyList(),
    /** Letzter Tag bis heute, an dem es das Rezept gab; `null` = noch nie. */
    val lastPlannedOn: LocalDate? = null,
    /** `false`, solange kein Elternteil die Ernährungsform gespeichert hat; steuert nur den Durchgang, nicht die Anzeige. */
    val dietsConfirmed: Boolean = true,
) {
    /** Kommt in „Rezepte zuordnen“ vor (REQ-MEAL-092, -095). */
    val needsAssignment: Boolean get() = !categorized || !dietsConfirmed
}

data class Recipe(
    val id: String,
    val name: String,
    val servings: Int,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val sourceUrl: String?,
    val createdBy: String,
    val notes: List<RecipeNote> = emptyList(),
    val imageId: String? = null,
    val categories: RecipeCategories = RecipeCategories(),
)

/** Beitrag eines Mitglieds zu einem Rezept (ADR-0019); höchstens einer je Mitglied. */
data class RecipeNote(
    val memberId: String,
    val text: String,
    val updatedAt: Instant,
)

/** Eingabe für Anlegen/Ändern (bereits bereinigt). */
data class RecipeDraft(
    val name: String,
    val servings: Int,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val sourceUrl: String?,
    val categories: RecipeCategories = RecipeCategories(),
)

/** Formularwerte des Rezept-Editors (roh, ungeprüft). */
data class RecipeInput(
    val name: String,
    val servings: Int,
    val ingredientsText: String,
    val stepsText: String,
    val sourceUrl: String,
    /** Beim Import gefundenes Seitenbild; wird nicht mit dem Rezept gespeichert, sondern danach hochgeladen. */
    val imageUrl: String? = null,
    val categories: RecipeCategories = RecipeCategories(),
)

/** Am Gericht: „übernommen aus Rezept X für N Portionen“ (ADR-0012). */
data class RecipeRef(
    val recipeId: String,
    val servings: Int,
)
