plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

description = "Bitmap based text animation engine shared by the AnimatedEditText widgets."

android {
    namespace = "com.alimuzaffar.lib.widgets.core"
}

dependencies {
    implementation(libs.androidx.annotation)
}
