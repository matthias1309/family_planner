package de.familyplanner.android.feature.meals

import de.familyplanner.android.core.data.network.EXTERNAL_HTTP_CLIENT
import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.core.data.network.createExternalHttpClient
import de.familyplanner.android.core.data.network.createJson
import de.familyplanner.android.core.data.network.createRetrofit
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.meals.data.recipe.PageScriptLoader
import de.familyplanner.android.feature.meals.domain.plan.PlanCache
import de.familyplanner.android.feature.meals.domain.recipe.ImageDownloader
import de.familyplanner.android.feature.meals.domain.recipe.ImageShrinker
import de.familyplanner.android.feature.meals.domain.recipe.LocalPhotos
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSource
import de.familyplanner.android.feature.meals.domain.reminder.Notifier
import de.familyplanner.android.feature.meals.domain.reminder.ReminderScheduler
import de.familyplanner.android.feature.meals.domain.reminder.ReminderStore
import de.familyplanner.android.feature.meals.domain.reminder.ReminderSync
import de.familyplanner.android.feature.meals.domain.reminder.SyncRemindersUseCase
import de.familyplanner.android.feature.meals.fakes.FakeImageDownloader
import de.familyplanner.android.feature.meals.fakes.FakeImageShrinker
import de.familyplanner.android.feature.meals.fakes.FakeLocalPhotos
import de.familyplanner.android.feature.meals.fakes.FakeNotifier
import de.familyplanner.android.feature.meals.fakes.FakePageScriptLoader
import de.familyplanner.android.feature.meals.fakes.FakeRecipeSource
import de.familyplanner.android.feature.meals.fakes.FakeReminderScheduler
import de.familyplanner.android.feature.meals.fakes.FakeReminderStore
import de.familyplanner.android.feature.meals.fakes.FakeReminderSync
import de.familyplanner.android.feature.meals.fakes.InMemoryPlanCache
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.ui.dish.DishEditArgs
import de.familyplanner.android.feature.meals.ui.dish.DishEditViewModel
import de.familyplanner.android.feature.meals.ui.plan.WeekPlanViewModel
import de.familyplanner.android.feature.meals.ui.profile.ProfileEditViewModel
import de.familyplanner.android.feature.meals.ui.profiles.ProfilesViewModel
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditArgs
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditViewModel
import de.familyplanner.android.feature.meals.ui.recipe.RecipeListArgs
import de.familyplanner.android.feature.meals.ui.recipe.RecipeViewArgs
import de.familyplanner.android.feature.meals.ui.recipe.RecipeViewModel
import de.familyplanner.android.feature.meals.ui.recipes.RecipeCategorizeViewModel
import de.familyplanner.android.feature.meals.ui.recipes.RecipeListViewModel
import de.familyplanner.android.feature.meals.ui.settings.DeadlineSettingsViewModel
import de.familyplanner.android.feature.meals.ui.shopping.ShoppingListArgs
import de.familyplanner.android.feature.meals.ui.shopping.ShoppingListViewModel
import de.familyplanner.android.feature.meals.ui.today.TodayMealViewModel
import de.familyplanner.android.feature.meals.ui.week.WeekOverviewViewModel
import de.familyplanner.api.client.MembersApi
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.Test
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import retrofit2.Retrofit
import java.time.LocalDate
import kotlin.test.assertNotNull

class MealsModuleTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    /** Ersatz für das, was `networkModule`/`sessionModule` in der App bereitstellen. */
    private val platform =
        module {
            single { createJson() }
            single<Retrofit> { createRetrofit(ServerConfig("http://localhost:1/"), OkHttpClient(), get()) }
            single { get<Retrofit>().create(MembersApi::class.java) }
            single<SessionStore> { InMemorySessionStore(parentSession) }
            single { ServerConfig("http://localhost:1/") }
            single { OkHttpClient() }
            single(named(EXTERNAL_HTTP_CLIENT)) { createExternalHttpClient() }
        }

    /** Ersetzt den DataStore-Cache (braucht einen Android-`Context`); muss nach `mealsModule` geladen werden. */
    private val testOverrides =
        module {
            single<PlanCache> { InMemoryPlanCache() }
            single<LocalPhotos> { FakeLocalPhotos() }
            single<PageScriptLoader> { FakePageScriptLoader() }
            single<ReminderStore> { FakeReminderStore() }
            single<ReminderScheduler> { FakeReminderScheduler() }
            single<Notifier> { FakeNotifier() }
            single<ReminderSync> { FakeReminderSync() }
            // Kein Netz: Der Import liefe sonst auf Dispatchers.IO über das Testende hinaus.
            single<RecipeSource> { FakeRecipeSource() }
            single<ImageDownloader> { FakeImageDownloader() }
            single<ImageShrinker> { FakeImageShrinker() }
        }

    @Test
    fun `every view model can be built from the koin graph`() {
        val koin = koinApplication { modules(platform, mealsModule, testOverrides) }.koin

        assertNotNull(koin.get<WeekOverviewViewModel>())
        assertNotNull(koin.get<ProfilesViewModel>())
        assertNotNull(koin.get<ProfileEditViewModel> { parametersOf("c-1") })
        assertNotNull(koin.get<DeadlineSettingsViewModel>())
        assertNotNull(koin.get<WeekPlanViewModel>())
        assertNotNull(koin.get<TodayMealViewModel>())
        assertNotNull(koin.get<DishEditViewModel> { parametersOf(DishEditArgs(LocalDate.of(2026, 10, 19))) })
        assertNotNull(koin.get<DishEditViewModel> { parametersOf(DishEditArgs(LocalDate.of(2026, 10, 19), "d-1")) })
        assertNotNull(koin.get<RecipeListViewModel> { parametersOf(RecipeListArgs()) })
        assertNotNull(koin.get<RecipeCategorizeViewModel>())
        assertNotNull(koin.get<RecipeViewModel> { parametersOf(RecipeViewArgs("r-1")) })
        assertNotNull(koin.get<RecipeEditViewModel> { parametersOf(RecipeEditArgs()) })
        assertNotNull(koin.get<RecipeEditViewModel> { parametersOf(RecipeEditArgs(importText = "https://www.rewe.de/rezepte/x/")) })
        assertNotNull(koin.get<ShoppingListViewModel> { parametersOf(ShoppingListArgs()) })
        assertNotNull(koin.get<ShoppingListViewModel> { parametersOf(ShoppingListArgs(LocalDate.of(2026, 10, 19))) })
        assertNotNull(koin.get<SharedRecipeInbox>())
        assertNotNull(koin.get<PlanOpenRequests>())
        assertNotNull(koin.get<SyncRemindersUseCase>())
    }
}
