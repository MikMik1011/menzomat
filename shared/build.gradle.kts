plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room3)
}

kotlin {
    jvmToolchain(17)

    compilerOptions {
        // Room generates the platform's side of the database constructor, an expect object, which Kotlin calls beta.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "st.misa.menzomat.shared"
        compileSdk = 37
        minSdk = 26
        // Compose Multiplatform resources (strings) are packaged as Android resources.
        androidResources { enable = true }
        withHostTest { isReturnDefaultValues = true }
    }

    // The iOS app does not exist yet. The targets are declared so that nothing in commonMain can
    // quietly depend on Android; they are only compiled on macOS.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.navigationevent.compose)
            implementation(libs.compose.resources)
            implementation(libs.compose.material3)
            implementation(libs.compose.material3.adaptive)
            implementation(libs.compose.icons.extended)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.datastore.preferences.core)
            implementation(libs.androidx.room3.runtime)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.okio)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.glance.appwidget)
            implementation(libs.koin.android)
            implementation(libs.kotlinx.coroutines.android)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        // The app runs on Android's own SQLite; only the tests bring one, since they run without Android.
        getByName("androidHostTest").dependencies {
            implementation(libs.androidx.sqlite.bundled.jvm)
        }
    }
}

dependencies {
    listOf("kspAndroid", "kspIosArm64", "kspIosSimulatorArm64").forEach { add(it, libs.androidx.room3.compiler) }
}

// The schema of every version is committed, so that a migration can be written and checked against it.
room3 {
    schemaDirectory("$projectDir/schemas")
}

compose.resources {
    packageOfResClass = "st.misa.menzomat.shared.resources"
    publicResClass = true
}

// Some host tests read resource files straight from the sources (the strings of both languages, the widget's provider
// XML) and the app's manifest, so a change to one has to run them again instead of counting as up to date.
tasks.withType<Test>().configureEach {
    inputs.files(fileTree("src/commonMain/composeResources"), fileTree("../androidApp/src/main/res"), "../androidApp/src/main/AndroidManifest.xml")
        .withPropertyName("resourcesReadByTests")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
