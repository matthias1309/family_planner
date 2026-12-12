package de.familyplanner.android.feature.leisure.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.fakes.idea
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class RejectIdeaDialogTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `REQ-LEIS-002 reject dialog names the idea`() {
        val rejection = Rejection(idea("p", title = "Zoo", status = IdeaStatus.PENDING), reason = "nein")
        compose.setContent { FamilyPlannerTheme { RejectIdeaDialog(rejection, false, {}, {}, {}) } }

        compose.onNodeWithText("🧗 Zoo ablehnen").assertIsDisplayed()
        compose.onNodeWithText("4/200").assertIsDisplayed()
    }

    @Test
    fun `REQ-LEIS-002 a given reason can be confirmed or cancelled`() {
        val calls = mutableListOf<String>()
        val rejection = Rejection(idea("p", status = IdeaStatus.PENDING), reason = "nein")
        compose.setContent {
            FamilyPlannerTheme { RejectIdeaDialog(rejection, false, {}, { calls += "confirm" }, { calls += "dismiss" }) }
        }

        compose.onNodeWithText("Ablehnen").assertIsEnabled().performClick()
        compose.onNodeWithText("Abbrechen").performClick()

        assertEquals(listOf("confirm", "dismiss"), calls)
    }
}
