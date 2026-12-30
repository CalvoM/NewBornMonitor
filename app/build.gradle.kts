plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization.json)
    id("com.google.devtools.ksp")
}

val webApiBaseUrlProperty = providers.gradleProperty("WEB_API_BASE_URL")
val appVersionName = providers.gradleProperty("APP_VERSION_NAME").orElse("1.0")
val appVersionCode = providers.gradleProperty("APP_VERSION_CODE").orElse("1").get().toInt()

val configuredWebApiBaseUrl = webApiBaseUrlProperty
    .orElse("http://10.0.2.2:8000")
    .get()
    .trim()
    .trimEnd('/')

android {
    namespace = "com.bazeengatech.newbornmonitor"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.bazeengatech.newbornmonitor"
        minSdk = 31
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName.get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField(
            "String",
            "WEB_API_BASE_URL",
            "\"$configuredWebApiBaseUrl\""
        )
    }

    signingConfigs {
        create("release") {
            val storeFilepath = System.getenv("SIGNING_STORE_FILE") ?: project.findProperty("SIGNING_STORE_FILE") as? String
            if (storeFilepath != null) {
                storeFile = rootProject.file(storeFilepath)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD") ?: project.findProperty("SIGNING_STORE_PASSWORD") as? String
                keyAlias = System.getenv("SIGNING_KEY_ALIAS") ?: project.findProperty("SIGNING_KEY_ALIAS") as? String
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD") ?: project.findProperty("SIGNING_KEY_PASSWORD") as? String
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val hasSigning = System.getenv("SIGNING_STORE_FILE") != null || project.hasProperty("SIGNING_STORE_FILE")
            if (hasSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

tasks.configureEach {
    if (name.matches(Regex("(assemble|bundle).*Release"))) {
        doFirst {
            check(webApiBaseUrlProperty.isPresent) {
                "Set WEB_API_BASE_URL when building a release APK, for example -PWEB_API_BASE_URL=https://api.example.com"
            }
            check(configuredWebApiBaseUrl.startsWith("https://", ignoreCase = true)) {
                "WEB_API_BASE_URL must use HTTPS for release APKs; Android blocks cleartext HTTP traffic."
            }
        }
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.room.ktx)
    testImplementation(libs.room.testing)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.google.fonts)
    implementation(libs.org.jetbrains.kotlinx.serialization.json)
    implementation(libs.lottie.compose)
    implementation(libs.coil.compose)
    implementation(libs.play.services.auth)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.app.updater.compose)
    implementation(libs.multiplatform.markdown.renderer.m3)
    testImplementation(libs.androidx.work.testing)
}
