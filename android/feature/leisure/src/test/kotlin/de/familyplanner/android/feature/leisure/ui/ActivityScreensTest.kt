package de.familyplanner.android.feature.leisure.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import de.familyplanner.android.feature.leisure.LeisureSection
import de.familyplanner.android.feature.leisure.domain.IdeaBoard
import de.familyplanner.android.feature.leisure.domain.IdeaDetail
import de.familyplanner.android.feature.leisure.domain.LoadIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.activity.ActivityActions
import de.familyplanner.android.feature.leisure.domain.activity.PlanActivityUseCase
import de.familyplanner.android.feature.leisure.domain.activity.RescheduleActivityUseCase
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.fakes.FakeActivityNotifier
import de.familyplanner.android.feature.leisure.fakes.FakeActivityRepository
import de.familyplanner.android.feature.leisure.fakes.FakeDiaryRepository
import de.familyplanner.android.feature.leisure.fakes.FakeIdeaRepository
import de.familyplanner.android.feature.leisure.fakes.FakeMemberDirectory
import de.familyplanner.android.feature.leisure.fakes.InMemoryActivityNoticeStore
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.clock
import de.familyplanner.android.feature.leisure.fakes.idea
import de.familyplanner.android.feature.leisure.fakes.memberNames
import de.familyplanner.android.feature.leisure.fakes.nextWeek
import de.familyplanner.android.feature.leisure.fakes.parentSession
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditArgs
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditEvent
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditScreen
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditUiState
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditViewModel
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailEvent
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailScreen
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailUiState
import de.familyplanner.android.feature.leisure.ui.home.LeisureHomeScreen
import de.familyplanner.android.feature.leisure.ui.list.IdeaListScreen
import de.familyplanner.android.feature.leisure.ui.list.IdeaListUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalTime
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h2000dp")
class ActivityScreensTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val climbing = idea("i-1")
    private val planned = activity("x", time = LocalTime.of(14, 0), participantIds = memberNames.keys.toList())
    private val planRequests = mutableListOf<String?>()
    private val events = mutableListOf<IdeaDetailEvent>()

    private fun showDetail(
        isParent: Boolean,
        state: IdeaDetailUiState =
            IdeaDetailUiState(
                detail = IdeaDetail(climbing, memberNames, listOf(planned)),
                memberId = if (isParent) "p-1" else "c-1",
                isParent = isParent,
                isLoading = false,
            ),
    ) = compose.setContent {
        FamilyPlannerTheme { IdeaDetailScreen(state, { events += it }, {}, {}, { planRequests += it }) }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun `REQ-LEIS-010 parents plan and move dates`() {
        showDetail(isParent = true)

        compose.onNodeWithText("Sa. 19.12. 14:00 · Dabei: Alle").assertIsDisplayed()
        tap("Verschieben")
        tap("Einplanen")
        tap("Absagen")

        assertEquals(listOf("x", null), planRequests)
        assertEquals(listOf<IdeaDetailEvent>(IdeaDetailEvent.AskCancel(planned)), events)
    }

    @Test
    fun `REQ-LEIS-020 a completed date offers no reschedule or cancel`() {
        val done = planned.copy(diaryEntryId = "d")
        val state =
            IdeaDetailUiState(
                detail = IdeaDetail(climbing, memberNames, listOf(done)),
                isParent = true,
                isLoading = false,
            )
        showDetail(isParent = true, state = state)

        compose.onNodeWithText("Sa. 19.12. 14:00 · Dabei: Alle · ✓ Erledigt").assertIsDisplayed()
        listOf("Verschieben", "Absagen").forEach { compose.onAllNodesWithText(it).assertCountEquals(0) }
    }

    @Test
    fun `REQ-LEIS-011 cancelling asks first`() {
        val state =
            IdeaDetailUiState(
                detail = IdeaDetail(climbing, memberNames, listOf(planned)),
                isParent = true,
                isLoading = false,
                cancelling = planned,
            )
        showDetail(isParent = true, state = state)

        compose.onNodeWithText("🧗 Kletterhalle am Sa. 19.12. absagen?").assertIsDisplayed()
        compose.onAllNodesWithText("Absagen")[1].performClick()

        assertEquals(listOf<IdeaDetailEvent>(IdeaDetailEvent.ConfirmCancel), events)
    }

    @Test
    fun `REQ-LEIS-004 children see dates without buttons`() {
        showDetail(isParent = false)

        compose.onNodeWithText("Sa. 19.12. 14:00 · Dabei: Alle").assertIsDisplayed()
        listOf("Einplanen", "Verschieben", "Absagen").forEach { compose.onAllNodesWithText(it).assertCountEquals(0) }
    }

    @Test
    fun `REQ-LEIS-004 idea row shows the next date`() {
        val board = IdeaBoard(listOf(climbing), memberNames, mapOf("i-1" to planned))
        compose.setContent {
            FamilyPlannerTheme { IdeaListScreen(IdeaListUiState(board, "c-1", isLoading = false), {}, {}, {}) }
        }

        compose.onNodeWithText("📅 Sa. 19.12. 14:00").assertIsDisplayed()
    }

    @Test
    fun `the switch shows ideas or the calendar slot`() {
        var section by mutableStateOf(LeisureSection.IDEAS)
        compose.setContent {
            FamilyPlannerTheme { LeisureHomeScreen(section, { section = it }, { Text("IDEEN") }, { Text("SLOT") }, {}) }
        }
        compose.onNodeWithText("IDEEN").assertIsDisplayed()

        compose.onNodeWithText("Kalender").performClick()

        compose.onNodeWithText("SLOT").assertIsDisplayed()
        compose.onAllNodesWithText("IDEEN").assertCountEquals(0)
    }

    @Test
    fun `REQ-LEIS-010 the form offers date and participants`() {
        val editEvents = mutableListOf<ActivityEditEvent>()
        val state =
            ActivityEditUiState(
                draft = ScheduleDraft(nextWeek, participantIds = listOf("p-1")),
                isNew = true,
                idea = climbing,
                members = memberNames.toList(),
                isLoading = false,
            )
        compose.setContent { FamilyPlannerTheme { ActivityEditScreen(state, { editEvents += it }, {}) } }

        compose.onNodeWithText("Einplanen: 🧗 Kletterhalle").assertIsDisplayed()
        compose.onNodeWithText("Datum: Sa. 19.12.").assertIsDisplayed()
        tap("Einplanen")

        assertEquals(listOf<ActivityEditEvent>(ActivityEditEvent.Save), editEvents)
    }

    @Test
    fun `without loaded dates nothing can be planned twice`() {
        val state =
            IdeaDetailUiState(
                detail = IdeaDetail(climbing, memberNames, activitiesError = AppError.Network),
                isParent = true,
                isLoading = false,
            )
        showDetail(isParent = true, state = state)

        compose.onNodeWithText("Termine konnten nicht geladen werden.").assertIsDisplayed()
        compose.onAllNodesWithText("Einplanen").assertCountEquals(0)
    }

    @Test
    fun `REQ-LEIS-011 tapping a chip off and saving sends the remaining participants`() {
        val activities = FakeActivityRepository(listOf(activity("x", participantIds = listOf("p-1", "c-1"))))
        val members = FakeMemberDirectory()
        val sync =
            SyncActivityNoticesUseCase(
                InMemorySessionStore(parentSession),
                activities,
                InMemoryActivityNoticeStore(),
                FakeActivityNotifier(),
                FakeDiaryRepository(),
                clock,
            )
        val viewModel =
            ActivityEditViewModel(
                ActivityEditArgs("i-1", "x"),
                LoadIdeaUseCase(FakeIdeaRepository(listOf(climbing)), members, activities),
                members,
                ActivityActions(PlanActivityUseCase(activities, sync), RescheduleActivityUseCase(activities, sync)),
                clock,
            )
        compose.setContent {
            val state by viewModel.state.collectAsState()
            FamilyPlannerTheme { ActivityEditScreen(state, viewModel::onEvent, {}) }
        }

        tap("Ben")
        tap("Speichern")
        compose.waitForIdle()

        assertEquals(listOf("p-1"), activities.savedDraft?.participantIds)
    }
}
