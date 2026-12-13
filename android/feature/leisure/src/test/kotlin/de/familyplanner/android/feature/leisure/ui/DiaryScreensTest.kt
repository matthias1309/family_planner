package de.familyplanner.android.feature.leisure.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import de.familyplanner.android.feature.leisure.LeisureSection
import de.familyplanner.android.feature.leisure.domain.diary.DiaryBoard
import de.familyplanner.android.feature.leisure.domain.diary.DiaryEntry
import de.familyplanner.android.feature.leisure.domain.diary.DiaryEntryDetail
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRating
import de.familyplanner.android.feature.leisure.domain.diary.Mood
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.diaryEntry
import de.familyplanner.android.feature.leisure.fakes.memberNames
import de.familyplanner.android.feature.leisure.fakes.today
import de.familyplanner.android.feature.leisure.ui.diary.CompletionDraft
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryEvent
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryScreen
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryUiState
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEvent
import de.familyplanner.android.feature.leisure.ui.diary.DiaryScreen
import de.familyplanner.android.feature.leisure.ui.diary.DiaryUiState
import de.familyplanner.android.feature.leisure.ui.home.LeisureHomeScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h2000dp")
class DiaryScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val due = activity("x", day = today)
    private val rated =
        diaryEntry(
            "d",
            title = "Schwimmbad",
            ratings =
                listOf(
                    DiaryRating("c-1", Mood.LOVED, "Nächstes Mal länger!"),
                    DiaryRating("p-1", Mood.LOVED, null),
                ),
        )
    private val unrated = diaryEntry("e", title = "Zoo")
    private val events = mutableListOf<DiaryEvent>()
    private val entryEvents = mutableListOf<DiaryEntryEvent>()
    private val opened = mutableListOf<String>()
    private val repeated = mutableListOf<String>()

    private fun board(
        entries: List<DiaryEntry> = listOf(rated, unrated),
        open: List<de.familyplanner.android.feature.leisure.domain.activity.Activity> = listOf(due),
        dueError: AppError? = null,
    ) = DiaryBoard(entries, open, dueError, memberNames.toList())

    private fun showDiary(state: DiaryUiState) =
        compose.setContent { FamilyPlannerTheme { DiaryScreen(state, { events += it }, { opened += it }) } }

    private fun showEntry(
        isParent: Boolean,
        entry: DiaryEntry = rated,
        state: DiaryEntryUiState =
            DiaryEntryUiState(
                detail = DiaryEntryDetail(entry, memberNames),
                memberId = if (isParent) "p-1" else "c-1",
                isParent = isParent,
                isLoading = false,
            ),
    ) = compose.setContent {
        FamilyPlannerTheme { DiaryEntryScreen(state, { entryEvents += it }, {}, { repeated += it }) }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun assertAbsent(vararg texts: String) = texts.forEach { compose.onAllNodesWithText(it).assertCountEquals(0) }

    @Test
    fun `REQ-LEIS-023 the diary lists entries with date and ratings`() {
        showDiary(DiaryUiState(board(), isParent = false, isLoading = false))

        compose.onNodeWithText("🧗 Schwimmbad").assertIsDisplayed()
        compose.onNodeWithText("Sa. 12.12. · 😍 2").assertIsDisplayed()
        compose.onNodeWithText("Sa. 12.12. · Noch keine Bewertung").assertIsDisplayed()
        compose.onNodeWithText("🧗 Zoo").performClick()

        assertEquals(listOf("e"), opened)
    }

    @Test
    fun `REQ-LEIS-020 parents see what is left to complete`() {
        showDiary(DiaryUiState(board(), isParent = true, isLoading = false))

        compose.onNodeWithText("Zum Abhaken").assertIsDisplayed()
        compose.onNodeWithText("🧗 Kletterhalle · Sa. 12.12.").assertIsDisplayed()
        tap("Erledigt")

        assertEquals(listOf<DiaryEvent>(DiaryEvent.StartComplete(due)), events)
    }

    @Test
    fun `REQ-LEIS-020 children see no open dates`() {
        showDiary(DiaryUiState(board(), isParent = false, isLoading = false))

        assertAbsent("Zum Abhaken", "Erledigt")
    }

    @Test
    fun `REQ-LEIS-020 a failed due list is named`() {
        showDiary(DiaryUiState(board(open = emptyList(), dueError = AppError.Server), isParent = true, isLoading = false))

        compose.onNodeWithText("Offene Termine konnten nicht geladen werden.").assertIsDisplayed()
    }

    @Test
    fun `REQ-LEIS-023 an empty diary says how it fills`() {
        showDiary(DiaryUiState(board(emptyList(), emptyList()), isParent = true, isLoading = false))

        compose.onNodeWithText("Noch nichts im Tagebuch — erledigte Aktivitäten erscheinen hier.").assertIsDisplayed()
    }

    @Test
    fun `REQ-LEIS-020 the dialog asks who took part`() {
        val draft = CompletionDraft(due, listOf("p-1"))
        showDiary(DiaryUiState(board(), isParent = true, isLoading = false, completing = draft))

        compose.onNodeWithText("🧗 Kletterhalle erledigt?").assertIsDisplayed()
        compose.onNodeWithText("Wer war dabei?").assertIsDisplayed()
        compose.onNodeWithText("Ben").performClick()
        compose.onAllNodesWithText("Erledigt")[1].performClick()

        assertEquals(
            listOf(DiaryEvent.CompletionParticipantsChanged(listOf("p-1", "c-1")), DiaryEvent.ConfirmComplete),
            events,
        )
    }

    @Test
    fun `REQ-LEIS-020 the dialog needs at least one participant`() {
        val draft = CompletionDraft(due, emptyList())
        showDiary(DiaryUiState(board(), isParent = true, isLoading = false, completing = draft))

        compose.onAllNodesWithText("Erledigt")[1].assertIsNotEnabled()
    }

    @Test
    fun `REQ-LEIS-021 ratings show names and sentences`() {
        showEntry(isParent = false)

        compose.onNodeWithText("Dabei: Anna, Ben").assertIsDisplayed()
        compose.onNodeWithText("😍 Ben: Nächstes Mal länger!").assertIsDisplayed()
        compose.onNodeWithText("😍 Anna").assertIsDisplayed()
    }

    @Test
    fun `REQ-LEIS-021 rating offers four moods and a sentence`() {
        showEntry(isParent = false)

        listOf("super", "gut", "geht so", "nicht gut").forEach { compose.onNodeWithContentDescription(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("gut").performScrollTo().performClick()
        compose.onNodeWithText("Ein Satz dazu (optional)").performTextInput("Toll")
        compose.onNodeWithText("Speichern").assertIsNotEnabled()

        assertEquals(
            listOf(DiaryEntryEvent.MoodSelected(Mood.LIKED), DiaryEntryEvent.CommentChanged("Toll")),
            entryEvents,
        )
    }

    @Test
    fun `REQ-LEIS-023 repeat opens the idea`() {
        showEntry(isParent = false)

        tap("Nochmal machen")

        assertEquals(listOf("i-1"), repeated)
    }

    @Test
    fun `REQ-LEIS-023 repeat is hidden without an idea`() {
        showEntry(isParent = false, entry = diaryEntry("d", ideaId = null))

        assertAbsent("Nochmal machen")
        compose.onNodeWithText("Noch keine Bewertung").assertIsDisplayed()
    }

    @Test
    fun `REQ-LEIS-020 only parents delete entries`() {
        showEntry(isParent = false)

        assertAbsent("Eintrag löschen")
    }

    @Test
    fun `REQ-LEIS-020 deleting asks first`() {
        val state =
            DiaryEntryUiState(
                detail = DiaryEntryDetail(rated, memberNames),
                isParent = true,
                isLoading = false,
                isConfirmingDelete = true,
            )
        showEntry(isParent = true, state = state)

        compose.onNodeWithText("Eintrag löschen?").assertIsDisplayed()
        compose.onNodeWithText("Löschen").performClick()

        assertEquals(listOf<DiaryEntryEvent>(DiaryEntryEvent.ConfirmDelete), entryEvents)
    }

    @Test
    fun `REQ-LEIS-023 a vanished entry is explained`() {
        showEntry(isParent = true, state = DiaryEntryUiState(isLoading = false, error = AppError.NotFound))

        compose.onNodeWithText("Diesen Eintrag gibt es nicht mehr.").assertIsDisplayed()
    }

    @Test
    fun `REQ-LEIS-023 the diary is the third tab`() {
        var section by mutableStateOf(LeisureSection.IDEAS)
        compose.setContent {
            FamilyPlannerTheme {
                LeisureHomeScreen(section, { section = it }, { Text("IDEEN") }, { Text("SLOT") }, { Text("BUCH") })
            }
        }

        compose.onNodeWithText("Tagebuch").performClick()

        compose.onNodeWithText("BUCH").assertIsDisplayed()
        assertEquals(LeisureSection.DIARY, section)
    }
}
