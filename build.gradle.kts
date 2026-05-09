// Top-level build file. Plugins are declared `apply false` here and applied in
// the modules that need them. Subprojects share ktlint + detekt config.

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    // ktlint + detekt plugin aliases live in libs.versions.toml; they're
    // wired in v0.1 stage 5 (CI).
}
