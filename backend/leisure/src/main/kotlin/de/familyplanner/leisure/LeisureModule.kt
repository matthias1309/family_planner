package de.familyplanner.leisure

import de.familyplanner.leisure.idea.IdeaRepository
import de.familyplanner.leisure.idea.IdeaReviewService
import de.familyplanner.leisure.idea.IdeaService
import de.familyplanner.leisure.idea.IdeaVoteService
import de.familyplanner.leisure.persistence.ExposedIdeaRepository
import org.koin.dsl.module
import java.time.Clock

/** `Database` comes from `coreModule`. */
fun leisureModule(clock: Clock) =
    module {
        single<IdeaRepository> { ExposedIdeaRepository(get()) }
        single { IdeaService(get(), clock) }
        single { IdeaReviewService(get(), clock) }
        single { IdeaVoteService(get(), clock) }
    }
