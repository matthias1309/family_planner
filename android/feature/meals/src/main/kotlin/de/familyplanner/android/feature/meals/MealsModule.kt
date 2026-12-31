package de.familyplanner.android.feature.meals

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import de.familyplanner.android.core.data.network.EXTERNAL_HTTP_CLIENT
import de.familyplanner.android.core.data.network.ServerConfig
import de.familyplanner.android.feature.meals.data.attendance.RemoteAttendanceRepository
import de.familyplanner.android.feature.meals.data.cooking.RemoteCookingRepository
import de.familyplanner.android.feature.meals.data.plan.DataStorePlanCache
import de.familyplanner.android.feature.meals.data.plan.PlanCacheSerializer
import de.familyplanner.android.feature.meals.data.plan.RemoteMealPlanRepository
import de.familyplanner.android.feature.meals.data.recipe.AndroidLocalPhotos
import de.familyplanner.android.feature.meals.data.recipe.HttpImageDownloader
import de.familyplanner.android.feature.meals.data.recipe.JpegShrinker
import de.familyplanner.android.feature.meals.data.recipe.PageScriptLoader
import de.familyplanner.android.feature.meals.data.recipe.RecipeImageApi
import de.familyplanner.android.feature.meals.data.recipe.RemoteRecipeImageRepository
import de.familyplanner.android.feature.meals.data.recipe.RemoteRecipeRepository
import de.familyplanner.android.feature.meals.data.recipe.WebRecipeSource
import de.familyplanner.android.feature.meals.data.recipe.WebViewPageScriptLoader
import de.familyplanner.android.feature.meals.data.reminder.AlarmReminderScheduler
import de.familyplanner.android.feature.meals.data.reminder.AndroidNotifier
import de.familyplanner.android.feature.meals.data.reminder.DataStoreReminderStore
import de.familyplanner.android.feature.meals.data.reminder.ReminderStoreSerializer
import de.familyplanner.android.feature.meals.data.reminder.WorkManagerReminderSync
import de.familyplanner.android.feature.meals.data.shopping.RemoteShoppingRepository
import de.familyplanner.android.feature.meals.domain.attendance.AddExceptionUseCase
import de.familyplanner.android.feature.meals.domain.attendance.AttendanceRepository
import de.familyplanner.android.feature.meals.domain.attendance.DeleteExceptionUseCase
import de.familyplanner.android.feature.meals.domain.attendance.ExceptionUseCases
import de.familyplanner.android.feature.meals.domain.attendance.LoadDeadlineSettingsUseCase
import de.familyplanner.android.feature.meals.domain.attendance.LoadExceptionsUseCase
import de.familyplanner.android.feature.meals.domain.attendance.LoadProfilesUseCase
import de.familyplanner.android.feature.meals.domain.attendance.LoadWeekOverviewUseCase
import de.familyplanner.android.feature.meals.domain.attendance.SaveDeadlineSettingsUseCase
import de.familyplanner.android.feature.meals.domain.attendance.SaveProfileUseCase
import de.familyplanner.android.feature.meals.domain.cooking.CancelCookingUseCase
import de.familyplanner.android.feature.meals.domain.cooking.CookingRepository
import de.familyplanner.android.feature.meals.domain.cooking.CookingUseCases
import de.familyplanner.android.feature.meals.domain.cooking.LoadWeekStatusUseCase
import de.familyplanner.android.feature.meals.domain.cooking.ReviewDishUseCase
import de.familyplanner.android.feature.meals.domain.cooking.WithdrawCancellationUseCase
import de.familyplanner.android.feature.meals.domain.plan.DeleteDishUseCase
import de.familyplanner.android.feature.meals.domain.plan.DishUseCases
import de.familyplanner.android.feature.meals.domain.plan.LoadDishEditorUseCase
import de.familyplanner.android.feature.meals.domain.plan.LoadWeekPlanUseCase
import de.familyplanner.android.feature.meals.domain.plan.MealPlanRepository
import de.familyplanner.android.feature.meals.domain.plan.PlanCache
import de.familyplanner.android.feature.meals.domain.plan.SaveDishUseCase
import de.familyplanner.android.feature.meals.domain.recipe.BackfillRecipeImagesUseCase
import de.familyplanner.android.feature.meals.domain.recipe.DeleteRecipeImageUseCase
import de.familyplanner.android.feature.meals.domain.recipe.DeleteRecipeNoteUseCase
import de.familyplanner.android.feature.meals.domain.recipe.DeleteRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.ImageDownloader
import de.familyplanner.android.feature.meals.domain.recipe.ImageShrinker
import de.familyplanner.android.feature.meals.domain.recipe.ImportRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.LoadRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.LoadRecipesUseCase
import de.familyplanner.android.feature.meals.domain.recipe.LocalPhotos
import de.familyplanner.android.feature.meals.domain.recipe.PrepareRecipeImageUseCase
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageRepository
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageUseCases
import de.familyplanner.android.feature.meals.domain.recipe.RecipeListCache
import de.familyplanner.android.feature.meals.domain.recipe.RecipeRepository
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSource
import de.familyplanner.android.feature.meals.domain.recipe.RecipeUseCases
import de.familyplanner.android.feature.meals.domain.recipe.SaveRecipeCategoriesUseCase
import de.familyplanner.android.feature.meals.domain.recipe.SaveRecipeNoteUseCase
import de.familyplanner.android.feature.meals.domain.recipe.SaveRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.SetRecipeImageUseCase
import de.familyplanner.android.feature.meals.domain.reminder.LoadPendingCookingUseCase
import de.familyplanner.android.feature.meals.domain.reminder.Notifier
import de.familyplanner.android.feature.meals.domain.reminder.ReminderScheduler
import de.familyplanner.android.feature.meals.domain.reminder.ReminderStore
import de.familyplanner.android.feature.meals.domain.reminder.ReminderSync
import de.familyplanner.android.feature.meals.domain.reminder.RestoreRemindersUseCase
import de.familyplanner.android.feature.meals.domain.reminder.ShowDueReminderUseCase
import de.familyplanner.android.feature.meals.domain.reminder.SyncRemindersUseCase
import de.familyplanner.android.feature.meals.domain.shopping.AddShoppingItemUseCase
import de.familyplanner.android.feature.meals.domain.shopping.DeleteShoppingItemUseCase
import de.familyplanner.android.feature.meals.domain.shopping.LoadShoppingListUseCase
import de.familyplanner.android.feature.meals.domain.shopping.SetShoppingCheckUseCase
import de.familyplanner.android.feature.meals.domain.shopping.ShoppingListCache
import de.familyplanner.android.feature.meals.domain.shopping.ShoppingRepository
import de.familyplanner.android.feature.meals.domain.shopping.ShoppingUseCases
import de.familyplanner.android.feature.meals.ui.dish.DishEditViewModel
import de.familyplanner.android.feature.meals.ui.image.RecipeImages
import de.familyplanner.android.feature.meals.ui.image.createRecipeImageLoader
import de.familyplanner.android.feature.meals.ui.plan.WeekPlanViewModel
import de.familyplanner.android.feature.meals.ui.profile.ProfileEditViewModel
import de.familyplanner.android.feature.meals.ui.profiles.ProfilesViewModel
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditViewModel
import de.familyplanner.android.feature.meals.ui.recipe.RecipeViewModel
import de.familyplanner.android.feature.meals.ui.recipes.RecipeCategorizeViewModel
import de.familyplanner.android.feature.meals.ui.recipes.RecipeImageBackfillViewModel
import de.familyplanner.android.feature.meals.ui.recipes.RecipeListViewModel
import de.familyplanner.android.feature.meals.ui.settings.DeadlineSettingsViewModel
import de.familyplanner.android.feature.meals.ui.shopping.ShoppingListViewModel
import de.familyplanner.android.feature.meals.ui.today.TodayMealViewModel
import de.familyplanner.android.feature.meals.ui.week.WeekOverviewViewModel
import de.familyplanner.api.client.MealsApi
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit

private const val PLAN_CACHE_FILE = "meal_plan_cache.json"
private const val REMINDER_STORE_FILE = "meal_reminders.json"

val mealsModule =
    module {
        // Der einzige MealsApi-Eintrag: weitere Teilbereiche (Wochenplan, …) nutzen dasselbe single.
        single { get<Retrofit>().create(MealsApi::class.java) }

        // attendance
        single<AttendanceRepository> { RemoteAttendanceRepository(get(), get(), get()) }
        factory { LoadWeekOverviewUseCase(get()) }
        factory { LoadProfilesUseCase(get()) }
        factory { SaveProfileUseCase(get()) }
        factory { ExceptionUseCases(LoadExceptionsUseCase(get()), AddExceptionUseCase(get()), DeleteExceptionUseCase(get())) }
        factory { LoadDeadlineSettingsUseCase(get()) }
        factory { SaveDeadlineSettingsUseCase(get()) }
        viewModel { WeekOverviewViewModel(get(), get()) }
        viewModel { ProfilesViewModel(get()) }
        viewModel { params -> ProfileEditViewModel(params.get(), get(), get(), get()) }
        viewModel { DeadlineSettingsViewModel(get(), get()) }

        // plan
        single<MealPlanRepository> { RemoteMealPlanRepository(get(), get(), get()) }
        // Genau eine DataStore-Instanz je Datei und Prozess, sonst IllegalStateException.
        single<PlanCache> {
            DataStorePlanCache(
                DataStoreFactory.create(
                    serializer = PlanCacheSerializer(get()),
                    produceFile = { androidContext().dataStoreFile(PLAN_CACHE_FILE) },
                ),
            )
        }
        factory { LoadWeekPlanUseCase(get(), get(), get()) }
        factory {
            DishUseCases(
                LoadDishEditorUseCase(get(), get()),
                SaveDishUseCase(get(), get()),
                DeleteDishUseCase(get(), get()),
                ReviewDishUseCase(get()),
                LoadRecipeUseCase(get()),
            )
        }
        viewModel { WeekPlanViewModel(get(), get(), get(), get()) }
        viewModel { TodayMealViewModel(get()) }
        viewModel { params -> DishEditViewModel(params.get(), get(), get()) }

        // recipe
        single<RecipeRepository> { RemoteRecipeRepository(get(), get()) }
        // single: Die gemerkte Liste muss das Schließen des Bildschirms überleben (ADR-0018).
        single { RecipeListCache(get()) }
        factory {
            RecipeUseCases(
                LoadRecipesUseCase(get(), get()),
                LoadRecipeUseCase(get()),
                SaveRecipeUseCase(get(), get()),
                DeleteRecipeUseCase(get(), get()),
                SaveRecipeNoteUseCase(get()),
                DeleteRecipeNoteUseCase(get()),
                SaveRecipeCategoriesUseCase(get(), get()),
            )
        }
        viewModel { params -> RecipeListViewModel(params.get(), get(), get()) }
        viewModel { RecipeImageBackfillViewModel(get(), get()) }
        viewModel { RecipeCategorizeViewModel(get(), get()) }
        viewModel { params -> RecipeViewModel(params.get(), get(), get(), get()) }
        viewModel { params -> RecipeEditViewModel(params.get(), get(), get(), get(), get()) }
        single { SharedRecipeInbox() }
        single<PageScriptLoader> { WebViewPageScriptLoader(androidContext()) }
        single<RecipeSource> { WebRecipeSource(get()) }
        factory { ImportRecipeUseCase(get()) }

        // recipe images (ADR-0020): Download ohne Token, Upload und Anzeige über den Pi-Client
        single { get<Retrofit>().create(RecipeImageApi::class.java) }
        single<RecipeImageRepository> { RemoteRecipeImageRepository(get(), get(), get()) }
        single<ImageDownloader> { HttpImageDownloader(get(named(EXTERNAL_HTTP_CLIENT))) }
        single<ImageShrinker> { JpegShrinker() }
        single<LocalPhotos> { AndroidLocalPhotos(androidContext()) }
        factory {
            RecipeImageUseCases(
                PrepareRecipeImageUseCase(get(), get(), get()),
                SetRecipeImageUseCase(get(), get()),
                DeleteRecipeImageUseCase(get(), get()),
            )
        }
        factory {
            val recipes = get<RecipeUseCases>()
            val images = get<RecipeImageUseCases>()
            BackfillRecipeImagesUseCase(recipes.list, recipes.load, get(), images.prepare, images.set)
        }
        single { RecipeImages(createRecipeImageLoader(androidContext(), get()), get<ServerConfig>().baseUrl) }

        // cooking
        single<CookingRepository> { RemoteCookingRepository(get(), get()) }
        factory {
            CookingUseCases(
                LoadWeekStatusUseCase(get(), get()),
                CancelCookingUseCase(get(), get()),
                WithdrawCancellationUseCase(get(), get()),
            )
        }

        // reminder
        single<ReminderStore> {
            DataStoreReminderStore(
                DataStoreFactory.create(
                    serializer = ReminderStoreSerializer(get()),
                    produceFile = { androidContext().dataStoreFile(REMINDER_STORE_FILE) },
                ),
            )
        }
        single<ReminderScheduler> { AlarmReminderScheduler(androidContext()) }
        single<Notifier> { AndroidNotifier(androidContext()) }
        single<ReminderSync> { WorkManagerReminderSync(androidContext()) }
        // single wegen des Mutex: periodischer und sofortiger Abgleich dürfen nicht gleichzeitig laufen.
        single { SyncRemindersUseCase(get(), get(), get(), get(), get(), get()) }
        factory { ShowDueReminderUseCase(get(), get(), get()) }
        factory { RestoreRemindersUseCase(get(), get()) }
        factory { LoadPendingCookingUseCase(get(), get()) }
        single { PlanOpenRequests() }

        // shopping
        single<ShoppingRepository> { RemoteShoppingRepository(get(), get()) }
        // single: Die gemerkte Liste muss das Schließen des Bildschirms überleben (ADR-0018).
        single { ShoppingListCache(get()) }
        factory {
            ShoppingUseCases(
                LoadShoppingListUseCase(get(), get()),
                AddShoppingItemUseCase(get(), get()),
                SetShoppingCheckUseCase(get(), get()),
                DeleteShoppingItemUseCase(get(), get()),
            )
        }
        viewModel { params -> ShoppingListViewModel(params.get(), get(), get()) }
    }
