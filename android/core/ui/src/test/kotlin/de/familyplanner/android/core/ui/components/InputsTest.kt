package de.familyplanner.android.core.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import de.familyplanner.android.core.ui.R
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class InputsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the stepper stops at both limits`() {
        var points by mutableIntStateOf(1)
        compose.setContent { FamilyPlannerTheme { PointsStepper(points, min = 1, max = 2, onChange = { points = it }) } }
        compose.onNodeWithContentDescription("Weniger Punkte").assertIsNotEnabled()

        compose.onNodeWithContentDescription("Mehr Punkte").performClick()

        compose.onNodeWithContentDescription("Mehr Punkte").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Weniger Punkte").assertIsEnabled()
        assertEquals(2, points)
    }

    @Test
    fun `the counted field shows the length of its value`() {
        var text by mutableStateOf("")
        compose.setContent {
            FamilyPlannerTheme { CountedField(R.string.schedule_date, text, max = 80, enabled = true) { text = it } }
        }

        compose.onNodeWithText("Datum").performTextInput("Zoo")

        compose.onNodeWithText("3/80", useUnmergedTree = true).assertExists()
        assertEquals("Zoo", text)
    }
}
