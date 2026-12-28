package de.familyplanner.app

import de.familyplanner.app.plugins.configureMonitoring
import de.familyplanner.app.plugins.configureRateLimiting
import de.familyplanner.app.plugins.configureSecurity
import de.familyplanner.app.plugins.configureSerialization
import de.familyplanner.app.plugins.configureStatusPages
import de.familyplanner.calendar.CALENDAR_SUBSCRIBER
import de.familyplanner.calendar.calendarModule
import de.familyplanner.calendar.entry.CalendarService
import de.familyplanner.calendar.entry.ScheduleEventHandler
import de.familyplanner.calendar.web.calendarRoutes
import de.familyplanner.core.coreModule
import de.familyplanner.core.device.DeviceService
import de.familyplanner.core.events.DomainEventDispatcher
import de.familyplanner.core.member.MemberService
import de.familyplanner.core.pairing.PairingService
import de.familyplanner.core.pairing.SetupService
import de.familyplanner.core.web.authRoutes
import de.familyplanner.core.web.deviceRoutes
import de.familyplanner.core.web.memberRoutes
import de.familyplanner.gamification.POINTS_SUBSCRIBER
import de.familyplanner.gamification.account.AccountService
import de.familyplanner.gamification.avatar.AvatarService
import de.familyplanner.gamification.badges.BadgeService
import de.familyplanner.gamification.gamificationModule
import de.familyplanner.gamification.ledger.PointsEventHandler
import de.familyplanner.gamification.rewards.RedemptionService
import de.familyplanner.gamification.rewards.RewardService
import de.familyplanner.gamification.settings.GameSettingsService
import de.familyplanner.gamification.web.avatarRoutes
import de.familyplanner.gamification.web.gamificationRoutes
import de.familyplanner.gamification.web.rewardRoutes
import de.familyplanner.leisure.activity.ActivityService
import de.familyplanner.leisure.diary.DiaryService
import de.familyplanner.leisure.idea.IdeaReviewService
import de.familyplanner.leisure.idea.IdeaService
import de.familyplanner.leisure.idea.IdeaVoteService
import de.familyplanner.leisure.leisureModule
import de.familyplanner.leisure.web.activityRoutes
import de.familyplanner.leisure.web.diaryRoutes
import de.familyplanner.leisure.web.ideaRoutes
import de.familyplanner.meals.attendance.AttendanceService
import de.familyplanner.meals.attendance.DeadlineSettingsService
import de.familyplanner.meals.mealsModule
import de.familyplanner.meals.plan.CookingConfirmationService
import de.familyplanner.meals.plan.CookingWeekService
import de.familyplanner.meals.plan.DishReviewService
import de.familyplanner.meals.plan.MealPlanService
import de.familyplanner.meals.recipe.RecipeImageService
import de.familyplanner.meals.recipe.RecipeNoteService
import de.familyplanner.meals.recipe.RecipeService
import de.familyplanner.meals.shopping.ShoppingListService
import de.familyplanner.meals.web.attendanceRoutes
import de.familyplanner.meals.web.cookingRoutes
import de.familyplanner.meals.web.planRoutes
import de.familyplanner.meals.web.recipeImageRoutes
import de.familyplanner.meals.web.recipeNoteRoutes
import de.familyplanner.meals.web.recipeRoutes
import de.familyplanner.meals.web.shoppingRoutes
import de.familyplanner.tasks.board.BoardService
import de.familyplanner.tasks.board.NoteService
import de.familyplanner.tasks.board.PoolService
import de.familyplanner.tasks.catalog.CatalogService
import de.familyplanner.tasks.tasksModule
import de.familyplanner.tasks.web.taskRoutes
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStarted
import io.ktor.server.application.install
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.connector
import io.ktor.server.engine.embeddedServer
import io.ktor.server.engine.sslConnector
import io.ktor.server.netty.Netty
import io.ktor.server.routing.routing
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.ktor.ext.get
import org.koin.ktor.plugin.Koin
import org.koin.logger.slf4jLogger
import java.io.FileInputStream
import java.security.KeyStore
import java.time.Clock
import java.time.ZoneOffset

private const val LOOPBACK = "127.0.0.1"

fun main() {
    val config = AppConfig.fromEnv()
    buildServer(config).start(wait = true)
}

private fun buildServer(config: AppConfig): EmbeddedServer<*, *> =
    embeddedServer(
        Netty,
        configure = {
            val tls = config.tls
            if (tls != null) {
                val keyStore =
                    KeyStore.getInstance("PKCS12").apply {
                        FileInputStream(tls.keystorePath.toFile()).use { load(it, tls.keystorePassword.toCharArray()) }
                    }
                sslConnector(keyStore, tls.keyAlias, { tls.keystorePassword.toCharArray() }, { tls.keystorePassword.toCharArray() }) {
                    port = config.port
                }
            } else {
                connector { port = config.port }
            }
            connector {
                host = LOOPBACK
                port = config.healthPort
            }
        },
        module = { module(config) },
    )

fun Application.module(
    config: AppConfig,
    clock: Clock = Clock.tickMillis(ZoneOffset.UTC),
) {
    install(Koin) {
        slf4jLogger()
        modules(
            coreModule(config.dbPath, config.setupToken, clock),
            mealsModule(clock),
            tasksModule(clock),
            gamificationModule(clock),
            leisureModule(clock),
            calendarModule(clock),
        )
    }
    // Subscribe before the first request and before the catch-up delivery below (ADR-0016).
    val pointsHandler = get<PointsEventHandler>()
    get<DomainEventDispatcher>().subscribe(POINTS_SUBSCRIBER) { pointsHandler.handle(it) }
    val calendarHandler = get<ScheduleEventHandler>()
    get<DomainEventDispatcher>().subscribe(CALENDAR_SUBSCRIBER) { calendarHandler.handle(it) }
    configureSerialization()
    configureStatusPages()
    configureMonitoring()
    configureRateLimiting(config.rateLimits)
    configureSecurity(get<DeviceService>())

    routing {
        healthRoutes(get<Database>(), config.version)
        authRoutes(get<SetupService>(), get<PairingService>())
        memberRoutes(get<MemberService>(), get<PairingService>())
        deviceRoutes(get<DeviceService>())
        attendanceRoutes(get<AttendanceService>(), get<DeadlineSettingsService>())
        planRoutes(get<MealPlanService>())
        cookingRoutes(get<DishReviewService>(), get<CookingWeekService>(), get<CookingConfirmationService>())
        recipeRoutes(get<RecipeService>(), get<RecipeNoteService>())
        recipeNoteRoutes(get<RecipeNoteService>())
        recipeImageRoutes(get<RecipeImageService>())
        shoppingRoutes(get<ShoppingListService>())
        taskRoutes(get<CatalogService>(), get<BoardService>(), get<PoolService>(), get<NoteService>())
        gamificationRoutes(get<AccountService>(), get<GameSettingsService>(), get<BadgeService>())
        rewardRoutes(get<RewardService>(), get<RedemptionService>())
        avatarRoutes(get<AvatarService>())
        ideaRoutes(get<IdeaService>(), get<IdeaReviewService>(), get<IdeaVoteService>())
        activityRoutes(get<ActivityService>())
        diaryRoutes(get<DiaryService>())
        calendarRoutes(get<CalendarService>())
    }

    // Catch-up delivery for events logged before the last shutdown (ADR-0016), then badges for existing data.
    // A failing delivery must not skip the badge catch-up.
    // Resolved here: the catch-up can outlive the Koin scope when the application stops while it runs.
    val dispatcher = get<DomainEventDispatcher>()
    val badges = get<BadgeService>()
    monitor.subscribe(ApplicationStarted) {
        launch {
            try {
                dispatcher.dispatchPending()
            } finally {
                badges.evaluateAll()
            }
        }
    }
}
