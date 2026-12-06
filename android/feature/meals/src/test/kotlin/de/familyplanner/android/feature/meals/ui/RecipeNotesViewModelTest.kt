package de.familyplanner.android.feature.meals.ui

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.meals.domain.recipe.RecipeNote
import de.familyplanner.android.feature.meals.fakes.FakeMealPlanRepository
import de.familyplanner.android.feature.meals.fakes.FakeRecipeRepository
import de.familyplanner.android.feature.meals.fakes.carbonara
import de.familyplanner.android.feature.meals.fakes.childSession
import de.familyplanner.android.feature.meals.fakes.noteOfAnna
import de.familyplanner.android.feature.meals.fakes.noteOfBen
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.fakes.planWeek
import de.familyplanner.android.feature.meals.fakes.recipeUseCases
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEvent
import de.familyplanner.android.feature.meals.ui.recipe.RecipeViewArgs
import de.familyplanner.android.feature.meals.ui.recipe.RecipeViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Notizen in der Rezept- und Kochansicht (REQ-MEAL-064–068). */
class RecipeNotesViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val recipes = FakeRecipeRepository()
    private val plan = FakeMealPlanRepository()
    private var sessions = InMemorySessionStore(parentSession)

    private fun viewViewModel(args: RecipeViewArgs = RecipeViewArgs("r-1")) = RecipeViewModel(args, sessions, recipeUseCases(recipes), plan)

    private fun messageOf(error: AppError?) = (error as? AppError.Validation)?.message

    private fun withNotes(vararg notes: RecipeNote) {
        recipes.recipeResult = { ApiResult.Success(carbonara.copy(id = it, notes = notes.toList())) }
    }

    @Test
    fun `REQ-MEAL-064 view shows notes newest first with author names`() {
        withNotes(noteOfBen, noteOfAnna)

        val state = viewViewModel().state.value

        assertEquals(listOf("p-1", "c-1"), state.notes.map { it.memberId })
        assertEquals("Ben", state.memberNames["c-1"])
    }

    @Test
    fun `REQ-MEAL-064 notes stay visible when member names fail to load`() {
        withNotes(noteOfBen)
        plan.membersResult = ApiResult.Failure(AppError.Network)

        val state = viewViewModel().state.value

        assertEquals(1, state.notes.size)
        assertTrue(state.memberNames.isEmpty())
        assertNull(state.error)
    }

    @Test
    fun `REQ-MEAL-065 child writes own note and list is replaced by server answer`() {
        sessions = InMemorySessionStore(childSession)
        recipes.noteResult = ApiResult.Success(listOf(noteOfBen))
        val viewModel = viewViewModel()

        viewModel.onEvent(RecipeEvent.StartNote)
        viewModel.onEvent(RecipeEvent.NoteChanged("  Lauch vorher waschen!  "))
        viewModel.onEvent(RecipeEvent.SaveNote)

        assertEquals(listOf("r-1" to "Lauch vorher waschen!"), recipes.savedNotes)
        assertEquals(listOf(noteOfBen), viewModel.state.value.notes)
        assertNull(viewModel.state.value.noteDraft)
    }

    @Test
    fun `REQ-MEAL-065 editing starts with own text`() {
        sessions = InMemorySessionStore(childSession)
        withNotes(noteOfBen)
        val viewModel = viewViewModel()

        viewModel.onEvent(RecipeEvent.StartNote)

        assertEquals(noteOfBen.text, viewModel.state.value.noteDraft)
    }

    @Test
    fun `REQ-MEAL-065 blank note shows validation message and keeps draft`() {
        val viewModel = viewViewModel()

        viewModel.onEvent(RecipeEvent.StartNote)
        viewModel.onEvent(RecipeEvent.NoteChanged("   "))
        viewModel.onEvent(RecipeEvent.SaveNote)

        assertEquals("Bitte einen Text eingeben.", messageOf(viewModel.state.value.noteError))
        assertEquals("   ", viewModel.state.value.noteDraft)
        assertTrue(recipes.savedNotes.isEmpty())
    }

    @Test
    fun `REQ-MEAL-065 double save sends once`() {
        val gate = CompletableDeferred<Unit>()
        recipes.noteGate = gate
        val viewModel = viewViewModel()
        viewModel.onEvent(RecipeEvent.StartNote)
        viewModel.onEvent(RecipeEvent.NoteChanged("Text"))

        viewModel.onEvent(RecipeEvent.SaveNote)
        viewModel.onEvent(RecipeEvent.SaveNote)
        gate.complete(Unit)

        assertEquals(1, recipes.savedNotes.size)
    }

    @Test
    fun `REQ-MEAL-065 failed save keeps draft and shows error`() {
        recipes.noteResult = ApiResult.Failure(AppError.Network)
        val viewModel = viewViewModel()
        viewModel.onEvent(RecipeEvent.StartNote)
        viewModel.onEvent(RecipeEvent.NoteChanged("Text"))

        viewModel.onEvent(RecipeEvent.SaveNote)

        assertEquals(AppError.Network, viewModel.state.value.noteError)
        assertEquals("Text", viewModel.state.value.noteDraft)
        assertFalse(viewModel.state.value.isSavingNote)
    }

    @Test
    fun `REQ-MEAL-065 refresh keeps open draft`() {
        val viewModel = viewViewModel()
        viewModel.onEvent(RecipeEvent.StartNote)
        viewModel.onEvent(RecipeEvent.NoteChanged("halb fertig"))

        viewModel.onEvent(RecipeEvent.Refresh)

        assertEquals("halb fertig", viewModel.state.value.noteDraft)
    }

    @Test
    fun `REQ-MEAL-066 own note delete asks and then removes`() {
        sessions = InMemorySessionStore(childSession)
        withNotes(noteOfBen)
        recipes.noteResult = ApiResult.Success(emptyList())
        val viewModel = viewViewModel()

        viewModel.onEvent(RecipeEvent.RequestDeleteNote("c-1"))
        assertEquals("c-1", viewModel.state.value.confirmDeleteNoteOf)
        assertTrue(recipes.deletedOwnNotes.isEmpty())
        viewModel.onEvent(RecipeEvent.ConfirmDeleteNote)

        assertEquals(listOf("r-1"), recipes.deletedOwnNotes)
        assertTrue(
            viewModel.state.value.notes
                .isEmpty(),
        )
        assertNull(viewModel.state.value.confirmDeleteNoteOf)
    }

    @Test
    fun `REQ-MEAL-067 child cannot delete foreign note`() {
        sessions = InMemorySessionStore(childSession)
        withNotes(noteOfAnna)
        val viewModel = viewViewModel()

        viewModel.onEvent(RecipeEvent.RequestDeleteNote("p-1"))
        viewModel.onEvent(RecipeEvent.ConfirmDeleteNote)

        assertNull(viewModel.state.value.confirmDeleteNoteOf)
        assertTrue(recipes.deletedNotes.isEmpty() && recipes.deletedOwnNotes.isEmpty())
    }

    @Test
    fun `REQ-MEAL-068 parent deletes child's note via member route`() {
        withNotes(noteOfBen)
        recipes.noteResult = ApiResult.Success(emptyList())
        val viewModel = viewViewModel()

        viewModel.onEvent(RecipeEvent.RequestDeleteNote("c-1"))
        viewModel.onEvent(RecipeEvent.ConfirmDeleteNote)

        assertEquals(listOf("r-1" to "c-1"), recipes.deletedNotes)
        assertTrue(
            viewModel.state.value.notes
                .isEmpty(),
        )
    }

    @Test
    fun `REQ-MEAL-064 notes are editable in cooking view`() {
        val viewModel = viewViewModel(RecipeViewArgs("r-1", planWeek.plusDays(1), "d-1"))
        recipes.noteResult = ApiResult.Success(listOf(noteOfAnna))

        viewModel.onEvent(RecipeEvent.StartNote)
        viewModel.onEvent(RecipeEvent.NoteChanged("Weniger Salz nehmen"))
        viewModel.onEvent(RecipeEvent.SaveNote)

        assertFalse(viewModel.state.value.canManage)
        assertEquals(listOf(noteOfAnna), viewModel.state.value.notes)
    }

    @Test
    fun `REQ-MEAL-064 known names survive a failed refresh`() {
        withNotes(noteOfBen)
        val viewModel = viewViewModel()
        plan.membersResult = ApiResult.Failure(AppError.Network)

        viewModel.onEvent(RecipeEvent.Refresh)

        assertEquals("Ben", viewModel.state.value.memberNames["c-1"])
    }

    @Test
    fun `REQ-MEAL-065 refresh during save does not replace the saved list`() {
        val gate = CompletableDeferred<Unit>()
        recipes.noteGate = gate
        recipes.noteResult = ApiResult.Success(listOf(noteOfAnna))
        val viewModel = viewViewModel()
        viewModel.onEvent(RecipeEvent.StartNote)
        viewModel.onEvent(RecipeEvent.NoteChanged("Weniger Salz nehmen"))
        viewModel.onEvent(RecipeEvent.SaveNote)

        viewModel.onEvent(RecipeEvent.Refresh)
        gate.complete(Unit)

        assertEquals(listOf(noteOfAnna), viewModel.state.value.notes)
    }

    @Test
    fun `REQ-MEAL-065 draft is cut at 500 characters`() {
        val viewModel = viewViewModel()
        viewModel.onEvent(RecipeEvent.StartNote)

        viewModel.onEvent(RecipeEvent.NoteChanged("a".repeat(600)))

        assertEquals(
            500,
            viewModel.state.value.noteDraft
                ?.length,
        )
    }
}
