plugins {
    id("familyplanner.android-library")
    id("familyplanner.android-compose")
}

android {
    namespace = "de.familyplanner.android.feature.calendar"
}

dependencies {
    api(project(":core:data"))
    api(project(":core:ui"))
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.koin.compose)
    implementation(libs.datastore)
    implementation(libs.navigation.compose)

    testImplementation(project(":core:testing"))
    testImplementation(libs.mockwebserver)
}
