package de.familyplanner.android.feature.meals.domain.recipe

import java.time.Instant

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
)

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
)

/** Am Gericht: „übernommen aus Rezept X für N Portionen“ (ADR-0012). */
data class RecipeRef(
    val recipeId: String,
    val servings: Int,
)
