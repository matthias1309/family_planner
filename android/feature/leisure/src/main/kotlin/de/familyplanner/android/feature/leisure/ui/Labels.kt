package de.familyplanner.android.feature.leisure.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.IdeaCost
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.domain.IdeaSetting

@StringRes
fun IdeaSetting.labelRes(): Int =
    when (this) {
        IdeaSetting.INDOOR -> R.string.leisure_setting_indoor
        IdeaSetting.OUTDOOR -> R.string.leisure_setting_outdoor
        IdeaSetting.EITHER -> R.string.leisure_setting_either
    }

@StringRes
fun IdeaCost.labelRes(): Int =
    when (this) {
        IdeaCost.FREE -> R.string.leisure_cost_free
        IdeaCost.LOW -> R.string.leisure_cost_low
        IdeaCost.HIGH -> R.string.leisure_cost_high
    }

@StringRes
fun IdeaDuration.labelRes(): Int =
    when (this) {
        IdeaDuration.SHORT -> R.string.leisure_duration_short
        IdeaDuration.HALF_DAY -> R.string.leisure_duration_half_day
        IdeaDuration.FULL_DAY -> R.string.leisure_duration_full_day
        IdeaDuration.WEEKEND -> R.string.leisure_duration_weekend
    }

fun ideaLabel(
    emoji: String,
    title: String,
) = "$emoji $title"

@Composable
fun memberName(
    memberId: String,
    names: Map<String, String>,
): String = names[memberId] ?: stringResource(R.string.leisure_someone)

/** Namen kommagetrennt in der Reihenfolge der Stimmen. */
@Composable
fun memberNames(
    memberIds: List<String>,
    names: Map<String, String>,
): String {
    val fallback = stringResource(R.string.leisure_someone)
    return memberIds.joinToString { names[it] ?: fallback }
}
