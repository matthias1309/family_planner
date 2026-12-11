package de.familyplanner.android.feature.meals.ui.recipes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.familyplanner.android.core.ui.components.ErrorText
import de.familyplanner.android.feature.meals.R
import de.familyplanner.android.feature.meals.domain.recipe.BackfillFailure
import de.familyplanner.android.feature.meals.domain.recipe.BackfillMiss
import org.koin.androidx.compose.koinViewModel

@Composable
fun RecipeImageBackfillRoute(
    onOpenRecipe: (recipeId: String) -> Unit,
    onDone: () -> Unit,
) {
    val viewModel = koinViewModel<RecipeImageBackfillViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    RecipeImageBackfillScreen(state, viewModel::onEvent, onOpenRecipe, onDone)
}

@Composable
fun RecipeImageBackfillScreen(
    state: RecipeImageBackfillUiState,
    onEvent: (RecipeImageBackfillEvent) -> Unit,
    onOpenRecipe: (recipeId: String) -> Unit,
    onDone: () -> Unit,
) {
    KeepScreenOn(state.running)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(stringResource(R.string.backfill_title), style = MaterialTheme.typography.headlineMedium) }
        item { ErrorText(state.error) }
        if (state.running) item { Progress(state, onCancel = { onEvent(RecipeImageBackfillEvent.Cancel) }) }
        if (!state.running && state.added != null) item { Summary(state) }
        items(state.misses, key = { it.recipeId }) { MissRow(it) { onOpenRecipe(it.recipeId) } }
        if (!state.running) {
            item {
                OutlinedButton(
                    onClick = { onEvent(RecipeImageBackfillEvent.Retry) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.backfill_retry)) }
            }
            item { Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.backfill_done)) } }
        }
    }
}

/** Hält das Display an, solange der Lauf geht; sonst pausiert die WebView. */
@Composable
private fun KeepScreenOn(active: Boolean) {
    val view = LocalView.current
    DisposableEffect(active) {
        view.keepScreenOn = active
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun Progress(
    state: RecipeImageBackfillUiState,
    onCancel: () -> Unit,
) {
    val fraction = if (state.total == 0) 0f else state.done.toFloat() / state.total
    state.currentName?.let { Text(stringResource(R.string.backfill_loading, it)) }
    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.backfill_progress, state.done, state.total), style = MaterialTheme.typography.bodyMedium)
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.backfill_cancel)) }
}

@Composable
private fun Summary(state: RecipeImageBackfillUiState) {
    val added = state.added ?: 0
    val text =
        when {
            state.finished && state.total == 0 -> stringResource(R.string.backfill_all_have_image)
            state.finished ->
                pluralStringResource(R.plurals.backfill_added, added, added) + ", " +
                    pluralStringResource(R.plurals.backfill_missing, state.misses.size, state.misses.size)
            // Abgebrochen oder fehlgeschlagen: die Liste ohne Bild ist unvollständig und wird nicht gezählt.
            state.error != null -> pluralStringResource(R.plurals.backfill_added, added, added)
            else -> stringResource(R.string.backfill_cancelled) + " " + pluralStringResource(R.plurals.backfill_added, added, added)
        }
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun MissRow(
    miss: BackfillMiss,
    onClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Text(
            stringResource(R.string.backfill_miss, miss.name, stringResource(miss.reason.label())),
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
        )
        Text("›", style = MaterialTheme.typography.headlineSmall)
    }
}

private fun BackfillFailure.label() =
    when (this) {
        BackfillFailure.NO_SOURCE -> R.string.backfill_reason_no_source
        BackfillFailure.UNREACHABLE -> R.string.backfill_reason_unreachable
        BackfillFailure.NO_IMAGE -> R.string.backfill_reason_no_image
        BackfillFailure.IMAGE_UNREADABLE -> R.string.backfill_reason_unreadable
        BackfillFailure.UPLOAD_FAILED -> R.string.backfill_reason_upload
    }
