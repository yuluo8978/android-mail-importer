import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val releaseSigningProperties = rootProject.file("keystore.properties")
    .takeIf { it.isFile }
    ?.inputStream()
    ?.use { input ->
        Properties().apply { load(input) }
    }

val outlookProperties = rootProject.file("outlook.properties")
    .takeIf { it.isFile }
    ?.inputStream()
    ?.use { input ->
        Properties().apply { load(input) }
    }

fun escapeBuildConfigString(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"")

val outlookClientId = outlookProperties?.getProperty("outlookClientId")?.trim().orEmpty()
val outlookRedirectPath = outlookProperties?.getProperty("outlookRedirectPath")?.trim().orEmpty()
val manifestOutlookRedirectPath = outlookRedirectPath.ifBlank { "/unconfigured" }

android {
    namespace = "com.railtrace.mailimporter"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.railtrace.mailimporter"
        minSdk = 28
        targetSdk = 37
        versionCode = 4
        versionName = "0.2.2"
        manifestPlaceholders["outlookRedirectPath"] = manifestOutlookRedirectPath
        buildConfigField("String", "OUTLOOK_CLIENT_ID", "\"${escapeBuildConfigString(outlookClientId)}\"")
        buildConfigField("String", "OUTLOOK_REDIRECT_PATH", "\"${escapeBuildConfigString(outlookRedirectPath)}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    buildTypes {
        signingConfigs {
            if (releaseSigningProperties != null) {
                create("release") {
                    storeFile = file(releaseSigningProperties.getProperty("storeFile"))
                    storePassword = releaseSigningProperties.getProperty("storePassword")
                    keyAlias = releaseSigningProperties.getProperty("keyAlias")
                    keyPassword = releaseSigningProperties.getProperty("keyPassword")
                }
            }
        }

        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/LICENSE.md",
                "META-INF/NOTICE.md",
            )
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.08.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.navigation:navigation-compose:2.9.3")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.work:work-runtime-ktx:2.10.3")
    implementation("androidx.documentfile:documentfile:1.1.0")
    implementation("org.eclipse.angus:jakarta.mail:2.0.4")
    implementation("org.eclipse.angus:angus-activation:2.0.2")
    implementation("jakarta.activation:jakarta.activation-api:2.1.3")
    implementation("org.jsoup:jsoup:1.21.2")
    implementation("net.openid:appauth:0.11.1")
    ksp("androidx.room:room-compiler:2.7.2")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
