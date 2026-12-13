plugins {
    alias(libs.plugins.android.application) apply false
    // Alleen om de Kotlin-versie vast te pinnen; AGP 9 heeft ingebouwde Kotlin-ondersteuning.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
