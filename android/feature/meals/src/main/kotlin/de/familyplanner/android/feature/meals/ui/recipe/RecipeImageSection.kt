package de.familyplanner.android.feature.meals.ui.recipe

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.familyplanner.android.feature.meals.R
import de.familyplanner.android.feature.meals.data.recipe.createCameraUri
import de.familyplanner.android.feature.meals.ui.image.HEADER_ASPECT_RATIO
import de.familyplanner.android.feature.meals.ui.image.RECIPE_IMAGE_TAG
import de.familyplanner.android.feature.meals.ui.image.RecipeHeaderImage
import java.io.IOException

private val PROGRESS_SIZE = 20.dp

/** Vorschau und Auswahl des Rezeptbilds (REQ-MEAL-075/076); hochgeladen wird erst beim Speichern. */
@Composable
internal fun RecipeImageSection(
    state: RecipeEditUiState,
    onEvent: (RecipeEditEvent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ImagePreview(state)
        if (state.isPreparingImage) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(PROGRESS_SIZE))
                Text(stringResource(R.string.recipe_image_loading))
            }
        }
        if (state.imageError) Text(stringResource(R.string.recipe_image_unreadable), color = MaterialTheme.colorScheme.error)
        ImageButtons(state, onEvent)
    }
}

@Composable
private fun ImagePreview(state: RecipeEditUiState) {
    when (val choice = state.imageChoice) {
        is ImageChoice.New -> {
            val bitmap = remember(choice) { BitmapFactory.decodeByteArray(choice.jpeg, 0, choice.jpeg.size)?.asImageBitmap() }
            bitmap?.let {
                Image(
                    it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(HEADER_ASPECT_RATIO).testTag(RECIPE_IMAGE_TAG),
                )
            }
        }
        ImageChoice.Keep -> RecipeHeaderImage(state.recipeId, state.imageId)
        ImageChoice.Remove -> RecipeHeaderImage(state.recipeId, imageId = null)
    }
}

@Composable
private fun ImageButtons(
    state: RecipeEditUiState,
    onEvent: (RecipeEditEvent) -> Unit,
) {
    val context = LocalContext.current
    // Überlebt das Neuerzeugen der Activity, während die Kamera-App offen ist.
    var capture by rememberSaveable { mutableStateOf<String?>(null) }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
            val uri = capture ?: return@rememberLauncherForActivityResult
            if (taken) onEvent(RecipeEditEvent.PhotoPicked(uri)) else context.contentResolver.delete(Uri.parse(uri), null, null)
        }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { onEvent(RecipeEditEvent.PhotoPicked(it.toString())) }
        }
    val enabled = !state.isBusy && !state.isImporting
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            enabled = enabled,
            onClick = {
                val uri = newCaptureUri(context)
                capture = uri?.toString()
                if (uri == null || !camera.tryLaunch(uri)) {
                    uri?.let { context.contentResolver.delete(it, null, null) }
                    onEvent(RecipeEditEvent.CameraUnavailable)
                }
            },
        ) { Text(stringResource(R.string.recipe_image_take)) }
        OutlinedButton(
            enabled = enabled,
            onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        ) { Text(stringResource(R.string.recipe_image_choose)) }
    }
    if (state.hasImage || state.isPreparingImage) {
        TextButton(onClick = { onEvent(RecipeEditEvent.RemoveImage) }, enabled = enabled) {
            Text(stringResource(R.string.recipe_image_remove))
        }
    }
}

/** `null`, wenn keine Datei angelegt werden kann (Speicher voll). */
private fun newCaptureUri(context: Context): Uri? =
    try {
        createCameraUri(context)
    } catch (
        @Suppress("SwallowedException") e: IOException,
    ) {
        null
    }

/** `false` auf Geräten ohne Kamera-App. */
private fun ActivityResultLauncher<Uri>.tryLaunch(uri: Uri): Boolean =
    try {
        launch(uri)
        true
    } catch (
        @Suppress("SwallowedException") e: ActivityNotFoundException,
    ) {
        false
    }

/** Das Rezept ist gespeichert; erst nach „OK“ schließt der Editor. */
@Composable
internal fun ImageWarningDialog(onAcknowledge: () -> Unit) {
    AlertDialog(
        onDismissRequest = onAcknowledge,
        text = { Text(stringResource(R.string.recipe_image_not_saved)) },
        confirmButton = { TextButton(onClick = onAcknowledge) { Text(stringResource(R.string.recipe_image_ok)) } },
    )
}
