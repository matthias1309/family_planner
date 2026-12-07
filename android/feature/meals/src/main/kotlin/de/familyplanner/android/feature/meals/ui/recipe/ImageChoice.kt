package de.familyplanner.android.feature.meals.ui.recipe

/** Was beim Speichern mit dem Rezeptbild passiert. */
sealed interface ImageChoice {
    data object Keep : ImageChoice

    data object Remove : ImageChoice

    /** Neues, bereits verkleinertes Bild (Seitenbild oder Foto). */
    class New(
        val jpeg: ByteArray,
    ) : ImageChoice
}
