plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The icon is the picture at the top of the repo (not the one with "store" in its name), used unchanged.
val art = rootProject.projectDir.listFiles()?.firstOrNull {
    it.extension.lowercase() in listOf("png", "jpg", "jpeg") && !it.name.contains("store", ignoreCase = true)
}
val iconRes = layout.buildDirectory.dir("generated/icon").get().asFile
if (art != null) {
    val type = if (art.extension.lowercase() == "png") "png" else "jpg"
    iconRes.deleteRecursively()
    art.copyTo(iconRes.resolve("drawable-nodpi/app_icon.$type"))
}

android {
    namespace = "com.fkbuddies.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.fkbuddies.app"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "0.1"
        manifestPlaceholders["appIcon"] = if (art != null) "@drawable/app_icon" else "@android:drawable/sym_def_app_icon"
    }
    sourceSets["main"].res.srcDir(iconRes)
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
}
