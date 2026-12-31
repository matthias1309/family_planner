package de.familyplanner.android.feature.meals.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import de.familyplanner.android.feature.meals.ui.recipes.lastPlannedText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class LastPlannedTextTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.parse("2026-12-31")

    @Test
    fun `REQ-MEAL-090 wording for today, yesterday, days and weeks`() {
        val expected =
            listOf(
                null to "noch nie gehabt",
                // Handy-Datum hinter dem Server.
                -1L to "heute",
                0L to "heute",
                1L to "zuletzt gestern",
                6L to "zuletzt vor 6 Tagen",
                7L to "zuletzt vor 1 Woche",
                13L to "zuletzt vor 1 Woche",
                35L to "zuletzt vor 5 Wochen",
            )

        compose.setContent {
            Column {
                expected.forEachIndexed { index, (daysAgo, _) ->
                    Text("$index " + lastPlannedText(daysAgo?.let(today::minusDays), today))
                }
            }
        }

        expected.forEachIndexed { index, (_, text) -> compose.onAllNodesWithText("$index $text").assertCountEquals(1) }
    }
}
