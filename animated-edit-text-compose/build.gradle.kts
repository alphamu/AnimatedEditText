plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.maven.publish)
}

description = "Compose text fields that animate the text in as you type."

android {
    namespace = "com.alimuzaffar.lib.widgets.compose"
}

dependencies {
    // api: both show up in the signature of AnimatedTextField.
    api(libs.compose.foundation)
    api(project(":animated-text-core"))

    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
