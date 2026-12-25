plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.lithub.kotlin.strict)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    compileOnly(libs.detekt.api)
    testImplementation(libs.detekt.test)
    testImplementation(libs.junit)
}
