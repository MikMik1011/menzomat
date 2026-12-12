import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvmToolchain(17)
}

val keystoreProperties: Properties? = providers
    .fileContents(rootProject.layout.projectDirectory.file("keys/keystore.properties"))
    .asText
    .orNull
    ?.let { text -> Properties().apply { load(text.reader()) } }

android {
    namespace = "st.misa.menzomat"
    compileSdk = 37

    defaultConfig {
        applicationId = "st.misa.menzomat"
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "0.2.2-alpha"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        keystoreProperties?.let { props ->
            create("release") {
                storeFile = rootProject.file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release")
            // The bundle holds native libraries from AndroidX; with their symbol tables inside it,
            // Play Console can name functions in native crashes. Only the bundle changes, not the APK.
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
        // Debug builds run Compose several times slower, so judge scrolling and animation on this one:
        // a release build signed with the debug key. `./gradlew :androidApp:installBenchmark`
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
        }
        // Replays a card dump instead of reading NFC (androidApp/src/mock), installed next to the real app
        // so its stored card is untouched. `./gradlew :androidApp:installMock`
        create("mock") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".mock"
            versionNameSuffix = "-mock"
            matchingFallbacks += "debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // F-Droid and IzzyOnDroid reject APKs whose signing block carries this Google-encrypted
    // dependency list. The app bundle uploaded to Google Play keeps it.
    dependenciesInfo {
        includeInApk = false
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set(output.versionName.map { "menzomat-$it-${variant.name}.apk" })
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.koin.android)
    implementation(libs.androidx.glance.appwidget)

    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlin.test)
    androidTestImplementation(libs.kotlinx.coroutines.core)
    androidTestImplementation(libs.kotlinx.datetime)
    androidTestImplementation(libs.compose.resources)
    debugImplementation(libs.compose.ui.test.manifest)
    "mockImplementation"(libs.kotlinx.serialization.json)
}
