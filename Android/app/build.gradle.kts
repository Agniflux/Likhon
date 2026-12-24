// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
//
// Likhon's Android keyboard. The typing engine is Rust (Source/crates/likhon-jni): build-android.sh compiles it into
// src/main/jniLibs before Gradle runs. Everything else shared comes from scripts/make-resources.mjs.
plugins {
    id("com.android.application")
}

val repo: File = rootDir.parentFile

/** Likhon's version is the one in Source/Cargo.toml. */
val likhonVersion = providers.fileContents(rootProject.layout.projectDirectory.file("../Source/Cargo.toml")).asText.map {
    Regex("""(?m)^version = "(\d+\.\d+\.\d+)"""").find(it)?.groupValues?.get(1) ?: error("no version in Source/Cargo.toml")
}.get()

/** The build's number (the workflow's run number), so a newer test build can replace an older one. */
val buildNumber = (System.getenv("LIKHON_BUILD") ?: "0").toInt()

/** The colours, icons, font, layouts, dictionary and legal texts, made from the shared files. */
abstract class MakeResources @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val from: ConfigurableFileCollection
    @get:Internal abstract val script: RegularFileProperty
    @get:OutputDirectory abstract val res: DirectoryProperty
    @get:OutputDirectory abstract val assets: DirectoryProperty

    @TaskAction
    fun make() {
        exec.exec { commandLine("node", script.get().asFile.path, res.get().asFile.path, assets.get().asFile.path) }
    }
}

val makeResources = tasks.register<MakeResources>("makeResources") {
    script.set(rootProject.file("scripts/make-resources.mjs"))
    from.from(
        rootProject.file("scripts/make-resources.mjs"), rootProject.file("licenses"),
        repo.resolve("Reference/design-tokens.json"), repo.resolve("Reference/design-v2/icons.js"),
        repo.resolve("Source/shared/icons/build-icons.mjs"), repo.resolve("Source/assets/legal"), repo.resolve("Source/assets/licenses"),
        repo.resolve("Source/assets/dict/mpl"), repo.resolve("Source/assets/fonts"), repo.resolve("Source/assets/layouts/avro"),
        repo.resolve("LICENSE"), repo.resolve("NOTICE"), repo.resolve("NOTICES.md"), repo.resolve("SOURCE-OFFER.txt"),
    )
    res.set(layout.buildDirectory.dir("likhon/res"))
    assets.set(layout.buildDirectory.dir("likhon/assets"))
}

android {
    namespace = "app.likhon.keyboard"
    compileSdk = 37
    ndkVersion = "28.2.13676358"

    defaultConfig {
        // The owner confirms this id before the first public release: it can never change after that.
        applicationId = "app.likhon.keyboard"
        minSdk = 26
        targetSdk = 37
        val (major, minor, patch) = likhonVersion.split(".").map(String::toInt)
        versionCode = (major * 10000 + minor * 100 + patch) * 10000 + buildNumber
        versionName = likhonVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    signingConfigs {
        // The owner's own key, when the workflow has it (README.md, "A lasting key"). Never in git.
        System.getenv("LIKHON_KEYSTORE")?.takeIf { it.isNotEmpty() }?.let { file ->
            create("owner") {
                storeFile = File(file)
                storePassword = System.getenv("LIKHON_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("LIKHON_KEY_ALIAS")
                keyPassword = System.getenv("LIKHON_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release { isMinifyEnabled = false }
        // What testers get: the release build under its own id, so it can sit beside a later public Likhon. Signed
        // with the owner's key if there is one, else with a debug key that is made new on every build machine.
        create("trial") {
            initWith(getByName("release"))
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test.$buildNumber"
            signingConfig = signingConfigs.findByName("owner") ?: signingConfigs.getByName("debug")
        }
    }
    testBuildType = "trial"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Only the two languages Likhon speaks.
    androidResources { localeFilters += listOf("en", "bn") }
    packaging {
        // Uncompressed and 16 KB aligned in the APK: Android maps the library straight from it.
        jniLibs { useLegacyPackaging = false }
        resources { excludes += listOf("META-INF/*.version", "META-INF/**/*.kotlin_module", "kotlin/**", "DebugProbesKt.bin") }
    }
    dependenciesInfo { includeInApk = false }
    lint {
        abortOnError = true
        warningsAsErrors = false
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // The engine for this computer (build-android.sh builds it), so the tests type through the real one.
                it.systemProperty("java.library.path", System.getenv("LIKHON_HOST_LIB") ?: repo.resolve("Source/target/release").path)
                it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
                it.maxHeapSize = "2g"
            }
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(makeResources, MakeResources::res)
        variant.sources.assets?.addGeneratedSourceDirectory(makeResources, MakeResources::assets)
    }
}

dependencies {
    // Tests only: the app itself has no libraries besides Kotlin's own.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.4.1")
}
