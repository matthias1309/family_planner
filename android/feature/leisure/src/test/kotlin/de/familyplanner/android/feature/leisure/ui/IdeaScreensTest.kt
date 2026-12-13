package de.familyplanner.android.feature.leisure.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import de.familyplanner.android.feature.leisure.domain.IdeaBoard
import de.familyplanner.android.feature.leisure.domain.IdeaCost
import de.familyplanner.android.feature.leisure.domain.IdeaDetail
import de.familyplanner.android.feature.leisure.domain.IdeaDraft
import de.familyplanner.android.feature.leisure.domain.IdeaFilter
import de.familyplanner.android.feature.leisure.domain.IdeaSetting
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.domain.byPopularity
import de.familyplanner.android.feature.leisure.fakes.idea
import de.familyplanner.android.feature.leisure.fakes.memberNames
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailEvent
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailScreen
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailUiState
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditEvent
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditScreen
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditUiState
import de.familyplanner.android.feature.leisure.ui.list.IdeaListEvent
import de.familyplanner.android.feature.leisure.ui.list.IdeaListScreen
import de.familyplanner.android.feature.leisure.ui.list.IdeaListUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Hohes Fenster, damit alle Zeilen der Liste gleichzeitig aufgebaut sind.
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h2000dp")
class IdeaScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val pending = idea("p", title = "Zoo", status = IdeaStatus.PENDING)
    private val rejected = idea("r", title = "Park", status = IdeaStatus.REJECTED, reason = "Zu teuer")
    private val swim = idea("s", title = "Schwimmbad", voterIds = listOf("p-1", "c-2", "c-1"))
    private val ice = idea("e", title = "Eis", voterIds = listOf("c-1"))
    private val cinema = idea("k", title = "Kino")
    private val board = IdeaBoard(listOf(cinema, ice, swim, pending, rejected).byPopularity(), memberNames)
    private val listEvents = mutableListOf<IdeaListEvent>()
    private val detailEvents = mutableListOf<IdeaDetailEvent>()
    private val editEvents = mutableListOf<IdeaEditEvent>()

    private fun showList(state: IdeaListUiState) =
        compose.setContent { FamilyPlannerTheme { IdeaListScreen(state, { listEvents += it }, {}, {}) } }

    private fun listState(
        isParent: Boolean,
        filter: IdeaFilter = IdeaFilter(),
    ) = IdeaListUiState(board, if (isParent) "p-1" else "c-1", isParent, filter, isLoading = false)

    private fun top(text: String) =
        compose
            .onNodeWithText(text, substring = true)
            .fetchSemanticsNode()
            .positionInRoot.y

    @Test
    fun `REQ-LEIS-004 ideas are listed by thumbs up with names`() {
        showList(listState(isParent = true))

        assertTrue(top("Schwimmbad") < top("Eis"))
        assertTrue(top("Eis") < top("Kino"))
        compose.onNodeWithText("👍 Anna, Lea, Ben").assertIsDisplayed()
    }

    @Test
    fun `REQ-LEIS-002 parents see waiting ideas first and can decide`() {
        showList(listState(isParent = true))

        assertTrue(top("Warten auf Freigabe") < top("Schwimmbad"))
        compose.onNodeWithText("🧗 Zoo · von Ben").assertIsDisplayed()
        compose.onNodeWithText("Freigeben").performClick()
        compose.onNodeWithText("Ablehnen").performClick()

        assertEquals(listOf(IdeaListEvent.Approve(pending), IdeaListEvent.StartReject(pending)), listEvents)
    }

    @Test
    fun `REQ-LEIS-004 children see their suggestions with the reason`() {
        showList(listState(isParent = false))

        compose.onNodeWithText("Meine Vorschläge").assertIsDisplayed()
        compose.onNodeWithText("wartet auf Freigabe").assertIsDisplayed()
        compose.onNodeWithText("abgelehnt: Zu teuer").assertIsDisplayed()
        compose.onNodeWithText("Freigeben").assertDoesNotExist()
    }

    @Test
    fun `REQ-LEIS-004 filter chips change the filter and an empty result is explained`() {
        showList(listState(isParent = true, filter = IdeaFilter(cost = IdeaCost.FREE)))

        compose.onNodeWithText("Keine Idee passt zum Filter").assertIsDisplayed()
        compose.onNodeWithText("drinnen").performClick()

        val expected = IdeaFilter(setting = IdeaSetting.INDOOR, cost = IdeaCost.FREE)
        assertEquals(listOf<IdeaListEvent>(IdeaListEvent.SetFilter(expected)), listEvents)
    }

    @Test
    fun `REQ-LEIS-005 the thumbs up button toggles the vote`() {
        showList(listState(isParent = false).copy(board = IdeaBoard(listOf(cinema), memberNames)))

        compose.onNode(hasContentDescription("0 👍, 👍 geben")).performClick()

        assertEquals(listOf<IdeaListEvent>(IdeaListEvent.ToggleVote(cinema)), listEvents)
    }

    @Test
    fun `REQ-LEIS-004 empty list and stale review are explained`() {
        showList(IdeaListUiState(IdeaBoard(emptyList(), emptyMap()), isLoading = false, isStale = true))

        compose.onNodeWithText("Noch keine Ideen — schlag die erste vor!").assertIsDisplayed()
        compose.onNodeWithText("Die Idee wurde inzwischen geändert. Bitte noch einmal ansehen.").assertIsDisplayed()
    }

    private fun showDetail(state: IdeaDetailUiState) =
        compose.setContent { FamilyPlannerTheme { IdeaDetailScreen(state, { detailEvents += it }, {}, {}) } }

    private fun detailState(
        idea: de.familyplanner.android.feature.leisure.domain.Idea,
        memberId: String,
        isParent: Boolean = false,
    ) = IdeaDetailUiState(IdeaDetail(idea, memberNames), memberId, isParent, isLoading = false)

    @Test
    fun `REQ-LEIS-003 a child cannot change its approved idea but delete it`() {
        showDetail(detailState(idea("a", note = "Mit Oma", setting = IdeaSetting.INDOOR, cost = IdeaCost.LOW), "c-1"))

        compose.onNodeWithText("von Ben").assertIsDisplayed()
        compose.onNodeWithText("drinnen · €").assertIsDisplayed()
        compose.onNodeWithText("Mit Oma").assertIsDisplayed()
        compose.onNodeWithText("Freigegebene Ideen können nur Eltern ändern.").assertIsDisplayed()
        compose.onNodeWithText("Ändern").assertDoesNotExist()
        compose.onNodeWithText("Löschen").performClick()

        assertEquals(listOf<IdeaDetailEvent>(IdeaDetailEvent.AskDelete), detailEvents)
    }

    @Test
    fun `REQ-LEIS-002 parents review a waiting idea on the detail page`() {
        showDetail(detailState(pending, "p-1", isParent = true))

        compose.onNodeWithText("wartet auf Freigabe").assertIsDisplayed()
        compose.onNodeWithText("Freigeben").assertIsEnabled().performClick()
        compose.onNodeWithText("Ändern").assertIsDisplayed()

        assertEquals(listOf<IdeaDetailEvent>(IdeaDetailEvent.Approve), detailEvents)
    }

    @Test
    fun `REQ-LEIS-003 other children see neither edit nor delete, a link is offered`() {
        showDetail(detailState(idea("a", link = "https://a.de", voterIds = listOf("c-2")), "c-2"))

        compose.onNodeWithText("Link öffnen ↗").assertIsDisplayed()
        compose.onNode(hasContentDescription("1 👍, 👍 zurücknehmen")).performClick()
        compose.onNodeWithText("Löschen").assertDoesNotExist()
        compose.onNodeWithText("Ändern").assertDoesNotExist()

        assertEquals(listOf<IdeaDetailEvent>(IdeaDetailEvent.ToggleVote), detailEvents)
    }

    @Test
    fun `REQ-LEIS-005 the detail page marks the names as thumbs up`() {
        showDetail(detailState(swim, "p-1", isParent = true))

        compose.onNodeWithText("👍 Anna, Lea, Ben").assertIsDisplayed()
    }

    @Test
    fun `REQ-LEIS-003 a failed load offers a retry, delete asks first`() {
        showDetail(IdeaDetailUiState(isLoading = false, error = AppError.NotFound))

        compose.onNodeWithText("Erneut versuchen").performClick()

        assertEquals(listOf<IdeaDetailEvent>(IdeaDetailEvent.Refresh), detailEvents)
    }

    @Test
    fun `REQ-LEIS-003 delete dialog confirms`() {
        showDetail(detailState(swim, "p-1", isParent = true).copy(isConfirmingDelete = true, rejecting = null))

        compose.onNodeWithText("🧗 Schwimmbad löschen?").assertIsDisplayed()
    }

    private fun showEdit(state: IdeaEditUiState) =
        compose.setContent { FamilyPlannerTheme { IdeaEditScreen(state, { editEvents += it }, {}) } }

    @Test
    fun `REQ-LEIS-001 the form tells a child about approval and sends input`() {
        showEdit(IdeaEditUiState(IdeaDraft(), isChild = true))

        compose.onNodeWithText("Die anderen sehen deine Idee, sobald ein Elternteil sie freigegeben hat.").assertIsDisplayed()
        compose.onNodeWithText("Titel").performTextInput("Eis")
        compose.onNodeWithText("Notiz").performTextInput("n")
        compose.onNodeWithText("Link").performTextInput("l")
        compose.onNodeWithText("Symbol").performTextInput("x")
        compose.onNodeWithText("draußen").performScrollTo().performClick()
        compose.onNodeWithText("Speichern").assertIsNotEnabled()

        val expected =
            listOf(
                IdeaEditEvent.TitleChanged("Eis"),
                IdeaEditEvent.NoteChanged("n"),
                IdeaEditEvent.LinkChanged("l"),
                IdeaEditEvent.EmojiChanged("x"),
                IdeaEditEvent.SettingChanged(IdeaSetting.OUTDOOR),
            )
        assertTrue(editEvents.containsAll(expected), editEvents.toString())
    }

    @Test
    fun `REQ-LEIS-003 a rejected idea waits again after saving`() {
        val draft = IdeaDraft("r", "Park", "x")
        showEdit(IdeaEditUiState(draft, isChild = true, wasRejected = true))

        compose.onNodeWithText("Nach dem Speichern wartet die Idee erneut auf Freigabe.").assertIsDisplayed()
        compose.onNodeWithText("Idee ändern").assertIsDisplayed()
        compose.onNodeWithText("Speichern").performScrollTo().performClick()

        assertEquals(listOf<IdeaEditEvent>(IdeaEditEvent.Save), editEvents)
    }

    @Test
    fun `REQ-LEIS-003 the form is locked while the idea loads`() {
        showEdit(IdeaEditUiState(IdeaDraft(ideaId = "a"), isLoading = true))

        listOf("Symbol", "Titel", "Notiz", "Link", "draußen").forEach { compose.onNodeWithText(it).assertIsNotEnabled() }
    }
}
