package de.familyplanner.android.feature.leisure

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LeisureSection { IDEAS, CALENDAR, DIARY }

/** Gewählter Reiter in „Freizeit“; überlebt Unterseiten (ADR-0021 Nr. 2). */
class LeisureSections {
    private val _selected = MutableStateFlow(LeisureSection.IDEAS)
    val selected: StateFlow<LeisureSection> = _selected.asStateFlow()

    fun select(section: LeisureSection) {
        _selected.value = section
    }
}
