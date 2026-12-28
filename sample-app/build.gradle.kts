plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.alimuzaffar.sample.widgets"
    compileSdk = property("compileSdk").toString().toInt()

    defaultConfig {
        applicationId = "com.alimuzaffar.sample.widgets"
        minSdk = property("minSdk").toString().toInt()
        targetSdk = 36
        versionCode = 3
        versionName = property("VERSION_NAME").toString()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(project(":animated-edit-text"))
    implementation(project(":animated-edit-text-compose"))
    implementation(libs.androidx.activity.compose)
}
