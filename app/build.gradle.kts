import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * Release signing is optional and stays OUTSIDE the project (never commit it). Put storeFile,
 * storePassword, keyAlias and keyPassword in ~/.android-signing/clashtimers/keystore.properties,
 * or pass another file with -PclashtimersSigning=<path to keystore.properties>.
 * Without one, assembleRelease builds an unsigned APK. See "Building from source" in the README.
 */
val signingPropsFile: File = (findProperty("clashtimersSigning") as String?)?.let(::File)
    ?: File(System.getProperty("user.home"), ".android-signing/clashtimers/keystore.properties")
val signingProps: Properties? = signingPropsFile.takeIf { it.isFile }?.let { f ->
    Properties().apply { f.inputStream().use(::load) }
}

android {
    namespace = "com.kuswa.clashtimer"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.kuswa.clashtimer"
        applicationIdSuffix = ".custom"
        minSdk = 26
        targetSdk = 37
        // Bump both for every release; a lower versionCode can't install over a higher one.
        versionCode = 17
        versionName = "1.7.2-custom"
        // Shown in crash reports (crash/CrashReporter.kt). R8 is off in every build (see release below).
        manifestPlaceholders["r8"] = "off"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions {
        unitTests.all {
            it.systemProperty("user.language", "en")
            it.systemProperty("user.country", "US")
        }
    }

    signingConfigs {
        if (signingProps != null) {
            create("release") {
                storeFile = File(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Without keystore.properties Gradle builds app-release-unsigned.apk, which phones refuse to install.
            signingConfig = signingConfigs.findByName("release")
            // R8 is OFF on purpose: 1.0.1's R8 build crashed at start-up on Android 10
            // with IllegalAccessError (a merged Kotlin class could no longer reach a package-private
            // one). The app goes to many different phones, so no code shrinking or renaming.
            // Resource shrinking needs R8 code shrinking, so it is off too.
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
/**
 * `./gradlew archiveRelease` = assembleRelease, then copies app-release.apk to
 * both CCBuddy-<version>.apk and CCBuddy-latest.apk in the project root.
 * R8 is off, so there is no mapping file: crash reports are readable as-is.
 */
abstract class ArchiveReleaseTask : DefaultTask() {
    @get:InputFile abstract val apk: RegularFileProperty
    @get:OutputFile abstract val apkOut: RegularFileProperty
    @get:OutputFile abstract val latestApkOut: RegularFileProperty

    @TaskAction
    fun archive() {
        val src = apk.get().asFile
        src.copyTo(apkOut.get().asFile, overwrite = true)
        src.copyTo(latestApkOut.get().asFile, overwrite = true)
        logger.lifecycle("APK -> ${apkOut.get().asFile}")
        logger.lifecycle("Latest APK -> ${latestApkOut.get().asFile}")
    }
}

/**
 * Copies widget-used icons from `app/src/main/assets/icons/` into generated
 * `res/drawable-nodpi/wicon_<name>.<ext>` resources so RemoteViews can use
 * `setImageViewResource(...)` instead of Binder bitmaps (avoiding HyperOS 4's
 * 8-slot `SharedDecodedBitmaps` cap and Android 17 `views_bitmap_memory` leak).
 */
abstract class GenerateWidgetIconDrawablesTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val iconsDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputResDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val outRoot = outputResDir.get().asFile
        val drawableDir = File(outRoot, "drawable-nodpi")
        if (drawableDir.exists()) {
            drawableDir.deleteRecursively()
        }
        drawableDir.mkdirs()

        val allowedNamed = setOf("apprentice", "lab_assistant", "goblin")
        val digitsOnly = Regex("^[0-9]+$")
        val validExt = setOf("webp", "png")

        val files = iconsDir.get().asFile.listFiles()?.sortedBy { it.name }.orEmpty()
        var copied = 0
        for (file in files) {
            if (!file.isFile) continue
            val ext = file.extension.lowercase()
            if (ext !in validExt) continue
            val base = file.nameWithoutExtension.lowercase()
            if (!digitsOnly.matches(base) && base !in allowedNamed) continue
            val target = File(drawableDir, "wicon_${base}.$ext")
            file.copyTo(target, overwrite = true)
            copied++
        }
        logger.lifecycle("Generated $copied widget icon drawables -> $drawableDir")
    }
}

androidComponents {
    onVariants { variant ->
        val taskName = "generate${variant.name.replaceFirstChar { it.uppercaseChar() }}WidgetIconDrawables"
        val genTask = tasks.register<GenerateWidgetIconDrawablesTask>(taskName) {
            iconsDir.set(layout.projectDirectory.dir("src/main/assets/icons"))
            outputResDir.set(layout.buildDirectory.dir("generated/res/widgetIcons/${variant.name}"))
        }
        variant.sources.res?.addGeneratedSourceDirectory(
            genTask,
            GenerateWidgetIconDrawablesTask::outputResDir,
        )
    }
}

val releaseVersion = android.defaultConfig.versionName!!
tasks.register<ArchiveReleaseTask>("archiveRelease") {
    dependsOn("assembleRelease")
    apk.set(layout.buildDirectory.file("outputs/apk/release/app-release.apk"))
    apkOut.set(rootProject.layout.projectDirectory.file("CCBuddy-$releaseVersion.apk"))
    latestApkOut.set(rootProject.layout.projectDirectory.file("CCBuddy-latest.apk"))
}
