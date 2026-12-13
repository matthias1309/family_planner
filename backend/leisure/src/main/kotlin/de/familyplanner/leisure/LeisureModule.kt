package de.familyplanner.leisure

import de.familyplanner.leisure.activity.ActivityRepository
import de.familyplanner.leisure.activity.ActivityService
import de.familyplanner.leisure.diary.DiaryRepository
import de.familyplanner.leisure.diary.DiaryService
import de.familyplanner.leisure.idea.IdeaRepository
import de.familyplanner.leisure.idea.IdeaReviewService
import de.familyplanner.leisure.idea.IdeaService
import de.familyplanner.leisure.idea.IdeaVoteService
import de.familyplanner.leisure.persistence.ExposedActivityRepository
import de.familyplanner.leisure.persistence.ExposedDiaryRepository
import de.familyplanner.leisure.persistence.ExposedIdeaRepository
import org.koin.dsl.module
import java.time.Clock

/** `Database` comes from `coreModule`. */
fun leisureModule(clock: Clock) =
    module {
        single<IdeaRepository> { ExposedIdeaRepository(get()) }
        single<ActivityRepository> { ExposedActivityRepository(get()) }
        single { ActivityService(get(), get(), get(), clock) }
        single<DiaryRepository> { ExposedDiaryRepository(get()) }
        single { DiaryService(get(), get(), clock) }
        single { IdeaService(get(), get(), clock) }
        single { IdeaReviewService(get(), clock) }
        single { IdeaVoteService(get(), clock) }
    }
