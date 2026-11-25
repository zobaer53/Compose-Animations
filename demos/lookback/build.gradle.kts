plugins {
    alias(libs.plugins.composeanimations.demo)
}

android {
    namespace = "com.zobaer53.composeanimations.demos.lookback"
}

dependencies {
    implementation(project(":characters:nori"))
}
