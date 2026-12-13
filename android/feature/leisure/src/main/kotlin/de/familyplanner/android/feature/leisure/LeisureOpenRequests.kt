package de.familyplanner.android.feature.leisure

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Wunsch „Freizeit öffnen“ (Benachrichtigung, Karte auf „Heute“) bis der angemeldete Hauptbereich ihn abholt. */
class LeisureOpenRequests {
    private val _pending = MutableStateFlow<LeisureSection?>(null)
    val pending: StateFlow<LeisureSection?> = _pending.asStateFlow()

    fun request(section: LeisureSection = LeisureSection.IDEAS) {
        _pending.value = section
    }

    fun consume() {
        _pending.value = null
    }

    companion object {
        const val EXTRA_OPEN_LEISURE = "de.familyplanner.android.OPEN_LEISURE"
        const val EXTRA_LEISURE_SECTION = "de.familyplanner.android.LEISURE_SECTION"
    }
}
