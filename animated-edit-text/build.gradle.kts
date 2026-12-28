plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

description = "An EditText that animates the text in as you type."

android {
    namespace = "com.alimuzaffar.lib.widgets"
}

dependencies {
    // api: AnimatedEditText extends AppCompatEditText, so apps need it on their classpath.
    api(libs.androidx.appcompat)
    implementation(project(":animated-text-core"))
}
