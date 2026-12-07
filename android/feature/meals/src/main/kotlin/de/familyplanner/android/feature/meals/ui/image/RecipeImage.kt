package de.familyplanner.android.feature.meals.ui.image

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import de.familyplanner.android.feature.meals.R

internal const val RECIPE_IMAGE_TAG = "recipe-image"
internal const val RECIPE_PLACEHOLDER_TAG = "recipe-image-placeholder"
internal const val HEADER_ASPECT_RATIO = 16f / 9f

private val CORNER = 8.dp
private val ICON_SIZE = 24.dp
private val HEADER_PLACEHOLDER_HEIGHT = 56.dp

/** Quadratische Vorschau in fester Größe, damit beim Laden nichts springt (REQ-MEAL-070). */
@Composable
fun RecipeThumbnail(
    recipeId: String?,
    imageId: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) = RecipeImageBox(recipeId, imageId, modifier.size(size))

/** Kopfbild der Rezept-/Kochansicht; ohne Bild nur ein flacher Platzhalter (REQ-MEAL-072). */
@Composable
fun RecipeHeaderImage(
    recipeId: String?,
    imageId: String?,
    modifier: Modifier = Modifier,
) {
    val height = if (imageId == null) Modifier.height(HEADER_PLACEHOLDER_HEIGHT) else Modifier.aspectRatio(HEADER_ASPECT_RATIO)
    RecipeImageBox(recipeId, imageId, modifier.fillMaxWidth().then(height))
}

/** Der Platzhalter liegt immer darunter: Er bleibt sichtbar beim Laden, offline ohne Cache und bei Fehlern. */
@Composable
private fun RecipeImageBox(
    recipeId: String?,
    imageId: String?,
    modifier: Modifier,
) {
    val hasImage = recipeId != null && imageId != null
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .clip(RoundedCornerShape(CORNER))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .testTag(if (hasImage) RECIPE_IMAGE_TAG else RECIPE_PLACEHOLDER_TAG),
    ) {
        Icon(
            painterResource(R.drawable.ic_recipe_placeholder),
            // Der Name des Rezepts steht daneben bzw. darunter.
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ICON_SIZE),
        )
        val images = LocalRecipeImages.current
        if (images != null && recipeId != null && imageId != null) {
            val context = LocalContext.current
            val request =
                remember(context, images, recipeId, imageId) {
                    recipeImageRequest(context, recipeImageUrl(images.baseUrl, recipeId, imageId), imageId)
                }
            AsyncImage(
                model = request,
                contentDescription = null,
                imageLoader = images.loader,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
