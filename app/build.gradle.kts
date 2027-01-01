import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/** Puts HELP.md into the app, where Settings > About > Help shows it. */
abstract class CopyHelpTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val help: RegularFileProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    // The same line ends on every system keep the build reproducible
    @TaskAction
    fun copy() = output.file("HELP.md").get().asFile.writeText(help.get().asFile.readText().replace("\r\n", "\n"))
}

plugins {
    alias(libs.plugins.androidApplication)
}

android {
    namespace = "com.malwinj.yeetcalculator"
    compileSdk = 37

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    androidResources {
        generateLocaleConfig = true
    }

    defaultConfig {
        applicationId = "com.malwinj.yeetcalculator"
        minSdk = 28
        targetSdk = 37
        versionCode = 28
        versionName = "1.0.2"

        // The app is intentionally English-only; avoid bundling library translations.
        androidResources.localeFilters += listOf("en")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // R8 removes unused bytecode; resource shrinking removes unused packaged resources.
            isMinifyEnabled = true
            isShrinkResources = true

            // This optimized APK is for personal sideload testing, not public distribution.
            // Replace this with a private release key before distributing a public release.
            signingConfig = signingConfigs.getByName("debug")

            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            vcsInfo.include = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

val copyHelp = tasks.register<CopyHelpTask>("copyHelp") {
    help = rootProject.layout.projectDirectory.file("HELP.md")
}

androidComponents {
    onVariants { it.sources.assets?.addGeneratedSourceDirectory(copyHelp, CopyHelpTask::output) }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

dependencies {
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.gson)

    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.livedata.core)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.preference.ktx)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
}
