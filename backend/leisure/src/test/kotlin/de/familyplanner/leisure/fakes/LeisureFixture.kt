package de.familyplanner.leisure.fakes

import de.familyplanner.core.events.EventNotifier
import de.familyplanner.core.fakes.InMemoryMemberRepository
import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.Role
import de.familyplanner.leisure.activity.ActivityService
import de.familyplanner.leisure.diary.DiaryService
import de.familyplanner.leisure.idea.Actor
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaInput
import de.familyplanner.leisure.idea.IdeaReviewService
import de.familyplanner.leisure.idea.IdeaService
import de.familyplanner.leisure.idea.IdeaVoteService
import java.time.Instant

/** Wires the in-memory fakes that the idea services share in unit tests. */
class LeisureFixture(
    start: Instant = Instant.parse("2026-12-14T10:00:00Z"),
) {
    val clock = MutableClock(start)
    val members = InMemoryMemberRepository()
    val ideaRepository = InMemoryIdeaRepository()
    val activityRepository = InMemoryActivityRepository(ideaRepository)
    val diaryRepository = InMemoryDiaryRepository(activityRepository, ideaRepository)
    var dispatches = 0
    private val notifier = EventNotifier { dispatches++ }
    private var nextId = 0
    private var nextChild = 0
    private var nextActivity = 0
    private var nextEntry = 0
    val ideas = IdeaService(ideaRepository, notifier, clock) { "idea-${++nextId}" }
    val activities = ActivityService(activityRepository, members, notifier, clock) { "activity-${++nextActivity}" }
    val diary = DiaryService(diaryRepository, members, clock) { "entry-${++nextEntry}" }
    val reviews = IdeaReviewService(ideaRepository, clock)
    val votes = IdeaVoteService(ideaRepository, clock)

    suspend fun parent(): Actor = Actor(members.create(aMember(role = Role.PARENT)).id, Role.PARENT)

    suspend fun child(name: String = "Kind-${++nextChild}"): Actor =
        Actor(members.create(aMember(name = name, role = Role.CHILD)).id, Role.CHILD)

    suspend fun idea(
        actor: Actor,
        title: String = "Idee ${nextId + 1}",
        emoji: String = "🎈",
    ): Idea = ideas.create(actor, IdeaInput(title, emoji))
}
