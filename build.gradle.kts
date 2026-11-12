// Top-level build file.
//
// Android Gradle Plugin (AGP) 9 compiles Kotlin by itself, so the separate
// "org.jetbrains.kotlin.android" plugin that older projects list here is gone on purpose.
// The Compose compiler plugin must be the same version as the Kotlin that AGP brings along
// (Kotlin 2.2.10 for AGP 9.0). If Android Studio offers to upgrade these, that is optional;
// when you do, let its "AGP Upgrade Assistant" change both lines together.
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
