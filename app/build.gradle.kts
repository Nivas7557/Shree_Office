plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

fun readOptionalGeminiApiKey(): String {
    val envKey = System.getenv("GEMINI_API_KEY")?.trim().orEmpty()
    if (envKey.isNotEmpty()) return envKey
    val propKey = (project.findProperty("GEMINI_API_KEY") as? String)?.trim().orEmpty()
    if (propKey.isNotEmpty()) return propKey
    val envFile = rootProject.file(".env")
    if (envFile.exists()) {
        val line = envFile.readLines()
            .firstOrNull { it.trimStart().startsWith("GEMINI_API_KEY=") }
        if (line != null) {
            return line.substringAfter("=", "").trim().trim('"', '\'')
        }
    }
    return ""
}

val escapedGeminiApiKey = readOptionalGeminiApiKey()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "shree.office"
    compileSdk = 34

    defaultConfig {
        applicationId = "shree.office"
        minSdk = 26
        targetSdk = 34
        versionCode = (project.findProperty("appVersionCode") as? String)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("appVersionName") as? String) ?: "0.0.1"
        buildConfigField("String", "GEMINI_API_KEY", "\"$escapedGeminiApiKey\"")
    }

    signingConfigs {
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debugConfig")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("io.coil-kt:coil-compose:2.7.0")
    // Local Room cache for instant document/spreadsheet reopening (zero OOXML re-parse)
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")
    // Replaced by native ComponentActivity.enableEdgeToEdge() bar styling
    // implementation("com.google.accompanist:accompanist-systemuicontroller:0.36.0")
    testImplementation("junit:junit:4.13.2")
}
