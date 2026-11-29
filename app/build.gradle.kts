plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
    alias(libs.plugins.devtools.ksp)
}

android {
    namespace = "edu.uph.learn.taskreminder"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "edu.uph.learn.taskreminder"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val excludedTests = mutableListOf<String>()
        if (providers.gradleProperty("android.testInstrumentationRunnerArguments.liveSync").orNull != "true") {
            excludedTests += "edu.uph.learn.taskreminder.AssignmentLiveSyncTest"
        }
        if (providers.gradleProperty("android.testInstrumentationRunnerArguments.deviceScenarios").orNull != "true") {
            excludedTests += "edu.uph.learn.taskreminder.ReminderPermissionDialogTest"
            excludedTests += "edu.uph.learn.taskreminder.ReminderBackgroundScenarioTest"
        }
        if (excludedTests.isNotEmpty()) testInstrumentationRunnerArguments["notClass"] = excludedTests.joinToString(",")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.androidx.work)
    implementation(libs.androidx.lifecycle.compose)

    implementation(libs.jetbrains.kotlin.coroutinesplayservices)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
