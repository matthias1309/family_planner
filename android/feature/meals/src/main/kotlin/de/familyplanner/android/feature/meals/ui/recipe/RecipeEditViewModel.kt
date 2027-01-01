package de.familyplanner.android.feature.meals.ui.recipe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.meals.domain.plan.PlanLimits
import de.familyplanner.android.feature.meals.domain.recipe.Diet
import de.familyplanner.android.feature.meals.domain.recipe.ImportRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import de.familyplanner.android.feature.meals.domain.recipe.Recipe
import de.familyplanner.android.feature.meals.domain.recipe.RecipeCategories
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageUseCases
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImportError
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImportResult
import de.familyplanner.android.feature.meals.domain.recipe.RecipeInput
import de.familyplanner.android.feature.meals.domain.recipe.RecipeLimits
import de.familyplanner.android.feature.meals.domain.recipe.RecipeUseCases
import de.familyplanner.android.feature.meals.domain.recipe.extractRecipeUrl
import de.familyplanner.android.feature.meals.domain.recipe.ingredientsFromText
import de.familyplanner.android.feature.meals.domain.recipe.ingredientsToText
import de.familyplanner.android.feature.meals.domain.recipe.suggestMainIngredients
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecipeEditUiState(
    val recipeId: String?,
    val name: String = "",
    val servings: Int = RecipeLimits.SERVINGS_DEFAULT,
    val ingredientsText: String = "",
    val stepsText: String = "",
    val sourceUrl: String = "",
    val isLoading: Boolean = false,
    val loadError: AppError? = null,
    val isBusy: Boolean = false,
    val isImporting: Boolean = false,
    val importError: RecipeImportError? = null,
    val error: AppError? = null,
    val isDone: Boolean = false,
    /** Vorhandenes Bild des Rezepts (Bearbeiten). */
    val imageId: String? = null,
    val imageChoice: ImageChoice = ImageChoice.Keep,
    val isPreparingImage: Boolean = false,
    val imageError: Boolean = false,
    /** Rezept gespeichert, Bild nicht (REQ-MEAL-075). */
    val imageWarning: Boolean = false,
    val categories: RecipeCategories = RecipeCategories(),
) {
    /** Nur ein Hinweis; übernommen wird er erst auf Tippen (REQ-MEAL-087). */
    val suggestion: Set<MainIngredient>
        get() =
            if (categories.mainIngredients.isNotEmpty()) {
                emptySet()
            } else {
                suggestMainIngredients(ingredientsFromText(ingredientsText).map { it.name })
            }

    val hasImage: Boolean get() = imageChoice is ImageChoice.New || (imageChoice == ImageChoice.Keep && imageId != null)
    val isNew: Boolean get() = recipeId == null
    val canSave: Boolean get() =
        !isLoading &&
            loadError == null &&
            !isBusy &&
            !isImporting &&
            !isPreparingImage &&
            // Das Rezept ist schon gespeichert: nicht ein zweites Mal anlegen.
            !imageWarning &&
            name.isNotBlank() &&
            ingredientsText.isNotBlank() &&
            categories.mealTypes.isNotEmpty()
    val canImport: Boolean
        get() = isNew && !isLoading && loadError == null && !isBusy && !isImporting && sourceUrl.isNotBlank()
}

sealed interface RecipeEditEvent {
    data class NameChanged(
        val value: String,
    ) : RecipeEditEvent

    data class ServingsChanged(
        val value: Int,
    ) : RecipeEditEvent

    data class IngredientsChanged(
        val value: String,
    ) : RecipeEditEvent

    data class StepsChanged(
        val value: String,
    ) : RecipeEditEvent

    data class SourceUrlChanged(
        val value: String,
    ) : RecipeEditEvent

    data object Save : RecipeEditEvent

    data object Import : RecipeEditEvent

    data object Retry : RecipeEditEvent

    data class PhotoPicked(
        val uri: String,
    ) : RecipeEditEvent

    data object RemoveImage : RecipeEditEvent

    data object CameraUnavailable : RecipeEditEvent

    data object ImageWarningAcknowledged : RecipeEditEvent
}

sealed interface RecipeCategoryEvent : RecipeEditEvent {
    data class MealTypeToggled(
        val type: MealType,
    ) : RecipeCategoryEvent

    data class MainIngredientToggled(
        val ingredient: MainIngredient,
    ) : RecipeCategoryEvent

    data class DietToggled(
        val diet: Diet,
    ) : RecipeCategoryEvent

    data object SuggestionAccepted : RecipeCategoryEvent
}

class RecipeEditViewModel(
    private val args: RecipeEditArgs,
    sessions: SessionStore,
    private val recipes: RecipeUseCases,
    private val importRecipe: ImportRecipeUseCase,
    private val images: RecipeImageUseCases,
) : ViewModel() {
    /** Läuft höchstens einmal: Die zuletzt getroffene Bildwahl gewinnt. */
    private var imageJob: Job? = null

    /** Ein selbst gewähltes Foto wird von keinem Import ersetzt. */
    private var hasOwnPhoto = false

    private val isParent = sessions.current?.role == Role.PARENT
    private val _state = MutableStateFlow(RecipeEditUiState(recipeId = args.recipeId))
    val state: StateFlow<RecipeEditUiState> = _state.asStateFlow()

    init {
        load()
        if (isParent && args.recipeId == null && args.importText != null) startImport(args.importText)
    }

    fun onEvent(event: RecipeEditEvent) {
        when (event) {
            is RecipeEditEvent.NameChanged -> edit { it.copy(name = event.value.take(PlanLimits.NAME_MAX)) }
            is RecipeEditEvent.ServingsChanged ->
                edit { it.copy(servings = event.value.coerceIn(RecipeLimits.SERVINGS_MIN, RecipeLimits.SERVINGS_MAX)) }
            is RecipeEditEvent.IngredientsChanged -> edit { it.copy(ingredientsText = event.value) }
            is RecipeEditEvent.StepsChanged -> edit { it.copy(stepsText = event.value) }
            is RecipeEditEvent.SourceUrlChanged -> edit { it.copy(sourceUrl = event.value, importError = null) }
            RecipeEditEvent.Save -> save()
            RecipeEditEvent.Import -> importFromLink()
            RecipeEditEvent.Retry -> load()
            is RecipeEditEvent.PhotoPicked -> pickPhoto(event.uri)
            RecipeEditEvent.RemoveImage -> removeImage()
            RecipeEditEvent.CameraUnavailable -> _state.update { it.copy(imageError = true) }
            RecipeEditEvent.ImageWarningAcknowledged -> _state.update { it.copy(imageWarning = false, isDone = true) }
            is RecipeCategoryEvent -> changeCategories(event)
        }
    }

    /** Ein zweites Tippen auf „Übernehmen“ findet keinen Vorschlag mehr und darf die Wahl nicht leeren. */
    private fun changeCategories(event: RecipeCategoryEvent) =
        edit {
            val categories =
                when (event) {
                    is RecipeCategoryEvent.MealTypeToggled -> it.categories.toggled(event.type)
                    is RecipeCategoryEvent.MainIngredientToggled -> it.categories.toggled(event.ingredient)
                    is RecipeCategoryEvent.DietToggled -> it.categories.toggled(event.diet)
                    RecipeCategoryEvent.SuggestionAccepted ->
                        it.categories.withMainIngredients(it.suggestion.ifEmpty { it.categories.mainIngredients })
                }
            it.copy(categories = categories)
        }

    private fun importFromLink() {
        if (_state.value.canImport) startImport(_state.value.sourceUrl)
    }

    private fun edit(change: (RecipeEditUiState) -> RecipeEditUiState) = _state.update { change(it).copy(error = null) }

    private fun load() {
        // Anlegen, Ändern und Löschen sind Elternsache (Server: 403); Kinder kommen gar nicht erst zum Formular.
        if (!isParent) {
            _state.update { it.copy(isLoading = false, loadError = AppError.Forbidden) }
            return
        }
        val recipeId = args.recipeId ?: return
        _state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = recipes.load(recipeId)) {
                is ApiResult.Success -> _state.update { it.withRecipe(result.data) }
                is ApiResult.Failure -> _state.update { it.copy(isLoading = false, loadError = result.error) }
            }
        }
    }

    private fun RecipeEditUiState.withRecipe(recipe: Recipe) =
        copy(
            isLoading = false,
            name = recipe.name,
            servings = recipe.servings,
            ingredientsText = ingredientsToText(recipe.ingredients),
            stepsText = recipe.steps.joinToString("\n"),
            sourceUrl = recipe.sourceUrl.orEmpty(),
            imageId = recipe.imageId,
            categories = recipe.categories,
        )

    private fun startImport(text: String) {
        _state.update {
            it.copy(isImporting = true, importError = null, error = null, sourceUrl = extractRecipeUrl(text) ?: it.sourceUrl)
        }
        viewModelScope.launch {
            when (val result = importRecipe(text)) {
                is RecipeImportResult.Success -> applyImport(result.input)
                is RecipeImportResult.Failure -> _state.update { it.copy(isImporting = false, importError = result.error) }
            }
        }
    }

    private fun applyImport(input: RecipeInput) {
        _state.update { it.withImport(input) }
        if (hasOwnPhoto) return
        // Das Bild eines früheren Imports gehört nicht zum neuen Rezept.
        imageJob?.cancel()
        _state.update { it.copy(imageChoice = ImageChoice.Keep, isPreparingImage = false, imageError = false) }
        input.imageUrl?.let { url -> prepareImage { images.prepare.fromUrl(url) } }
    }

    private fun pickPhoto(uri: String) {
        val hadOwnPhoto = hasOwnPhoto
        hasOwnPhoto = true
        prepareImage {
            images.prepare.fromPhoto(uri).also { if (it == null) hasOwnPhoto = hadOwnPhoto }
        }
    }

    private fun prepareImage(load: suspend () -> ByteArray?) {
        imageJob?.cancel()
        _state.update { it.copy(isPreparingImage = true, imageError = false) }
        imageJob =
            viewModelScope.launch {
                val jpeg = load()
                _state.update {
                    if (jpeg == null) {
                        it.copy(isPreparingImage = false, imageError = true)
                    } else {
                        it.copy(isPreparingImage = false, imageChoice = ImageChoice.New(jpeg))
                    }
                }
            }
    }

    private fun removeImage() {
        imageJob?.cancel()
        hasOwnPhoto = false
        _state.update {
            val choice = if (it.imageId == null) ImageChoice.Keep else ImageChoice.Remove
            it.copy(imageChoice = choice, isPreparingImage = false, imageError = false)
        }
    }

    private fun RecipeEditUiState.withImport(input: RecipeInput) =
        copy(
            isImporting = false,
            name = input.name,
            servings = input.servings,
            ingredientsText = input.ingredientsText,
            stepsText = input.stepsText,
            sourceUrl = input.sourceUrl,
        )

    private fun save() {
        val current = _state.value
        if (!current.canSave) return
        _state.update { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            val input =
                RecipeInput(
                    name = current.name,
                    servings = current.servings,
                    ingredientsText = current.ingredientsText,
                    stepsText = current.stepsText,
                    sourceUrl = current.sourceUrl,
                    categories = current.categories,
                )
            when (val result = recipes.save(args.recipeId, input)) {
                is ApiResult.Success -> {
                    val imageSaved = applyImage(result.data.id, current.imageChoice)
                    _state.update { it.copy(isBusy = false, isDone = imageSaved, imageWarning = !imageSaved) }
                }
                is ApiResult.Failure -> _state.update { it.copy(isBusy = false, error = result.error) }
            }
        }
    }

    /** Erst nach dem Rezept (ADR-0020); `false` = das Rezept steht, nur das Bild nicht. */
    private suspend fun applyImage(
        recipeId: String,
        choice: ImageChoice,
    ): Boolean =
        when (choice) {
            ImageChoice.Keep -> true
            ImageChoice.Remove -> images.delete(recipeId) is ApiResult.Success
            is ImageChoice.New -> images.set(recipeId, choice.jpeg) is ApiResult.Success
        }
}
