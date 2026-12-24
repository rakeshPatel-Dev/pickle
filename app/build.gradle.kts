import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.dagger.hilt)
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use { localProperties.load(it) }
}

fun getSecretProperty(key: String): String {
    localProperties.getProperty(key)?.takeIf { it.isNotBlank() }?.let { return it }
    project.findProperty(key)?.toString()?.takeIf { it.isNotBlank() }?.let { return it }
    System.getenv(key)?.takeIf { it.isNotBlank() }?.let { return it }
    return ""
}

val supabaseUrl = getSecretProperty("SUPABASE_URL")
val supabaseAnonKey = getSecretProperty("SUPABASE_ANON_KEY")
val githubRepo = getSecretProperty("GITHUB_REPO").ifBlank { "rakeshPatel-Dev/pickle" }
val appVersionName = getSecretProperty("VERSION_NAME").ifBlank { "0.2.16" }
val appVersionCode = getSecretProperty("VERSION_CODE").ifBlank { "20216" }.toIntOrNull() ?: 20216

if (supabaseUrl.isBlank() || supabaseAnonKey.isBlank()) {
    val missing = mutableListOf<String>()
    if (supabaseUrl.isBlank()) missing.add("SUPABASE_URL")
    if (supabaseAnonKey.isBlank()) missing.add("SUPABASE_ANON_KEY")
    throw GradleException(
        "Missing required configuration properties: ${missing.joinToString(", ")}. " +
        "Define them in 'local.properties' (see local.properties.example)."
    )
}

android {
    namespace = "com.pickle.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pickle.app"
        minSdk = 26
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKey\"")
        buildConfigField("String", "GITHUB_REPO", "\"$githubRepo\"")
    }

    val releaseKeyFile = rootProject.file(
        getSecretProperty("RELEASE_STORE_FILE").ifBlank { "pickle-release-key.jks" }
    )
    val releaseStorePassword = getSecretProperty("RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = getSecretProperty("RELEASE_KEY_ALIAS")
    val releaseKeyPassword = getSecretProperty("RELEASE_KEY_PASSWORD")
    val hasReleaseKey = releaseKeyFile.exists() && releaseStorePassword.isNotBlank() && releaseKeyAlias.isNotBlank()

    signingConfigs {
        create("release") {
            if (hasReleaseKey) {
                storeFile = releaseKeyFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword.ifBlank { releaseStorePassword }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseKey) signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        // AGP 9.5 lint crashes analyzing Compose code in release builds.
        checkReleaseBuilds = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/LICENSE"
            excludes += "META-INF/LICENSE.txt"
            excludes += "META-INF/NOTICE"
            excludes += "META-INF/NOTICE.txt"
        }
    }
}

// Only apply FCM config once google-services.json has been added (see docs/SETUP.md).
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.text)

    implementation(libs.dagger.hilt.android)
    ksp(libs.dagger.hilt.compiler)
    implementation(libs.dagger.hilt.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.realtime)
    implementation(libs.ktor.client.android)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
