import java.time.Instant
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

fun escapeBuildConfigString(value: String): String {
    val sanitized = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "")
        .replace("\r", "")
    return "\"$sanitized\""
}

fun resolveGitCommit(): String {
    val envSha = System.getenv("GITHUB_SHA")?.trim().orEmpty()
    if (envSha.isNotEmpty()) return envSha
    return try {
        val process = ProcessBuilder("git", "rev-parse", "HEAD")
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText().trim()
        if (process.waitFor() == 0 && output.matches(Regex("[0-9a-fA-F]{7,40}"))) {
            output
        } else {
            "unknown"
        }
    } catch (_: Exception) {
        "unknown"
    }
}

val sourceCommit = resolveGitCommit()
val ciWorkflow = System.getenv("GITHUB_WORKFLOW")?.takeIf { it.isNotBlank() } ?: "local"
val ciRunId = System.getenv("GITHUB_RUN_ID")?.takeIf { it.isNotBlank() } ?: "local"
val ciRunUrl = run {
    val server = System.getenv("GITHUB_SERVER_URL")?.trimEnd('/')
    val repo = System.getenv("GITHUB_REPOSITORY")?.trim('/')
    val runId = System.getenv("GITHUB_RUN_ID")?.trim()
    if (!server.isNullOrBlank() && !repo.isNullOrBlank() && !runId.isNullOrBlank()) {
        "$server/$repo/actions/runs/$runId"
    } else {
        ""
    }
}
val buildOrigin = if (System.getenv("GITHUB_ACTIONS") == "true") "github-actions" else "local"
val buildTimestamp = System.getenv("DROIDNUX_BUILD_TIMESTAMP")?.takeIf { it.isNotBlank() }
    ?: Instant.now().toString()
val appVersionCode = (System.getenv("DROIDNUX_VERSION_CODE")?.toIntOrNull()?.takeIf { it > 0 }) ?: 31
val appVersionBase = System.getenv("DROIDNUX_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "0.6.12-m5"

// GPU-04: opt-in ggml-vulkan build. Off by default so every release/debug artifact shipped by the
// main CI job stays a CPU-only binary. Enable with `./gradlew :app:assembleDebug -PdroidnuxGpuOffload=true`
// (or DROIDNUX_GPU_OFFLOAD=true in the environment) to compile ggml-vulkan + shaderc + the NDK
// libvulkan stub into libdroidnux_llama.so. Runtime offload still requires the user opt-in and the
// GpuOffloadGuard crash latch, so a GPU-capable APK never offloads silently.
val gpuOffloadBuild = (
    (project.findProperty("droidnuxGpuOffload") as String?)
        ?: System.getenv("DROIDNUX_GPU_OFFLOAD")
        ?: "false"
    ).trim().equals("true", ignoreCase = true)

/**
 * Owner request (2026-12-26): the APK's version string must say which build it is.
 *
 * The CPU build is the one that answers; the GPU build is the experimental ggml-vulkan offload build whose
 * numerics are still wrong on Adreno 825. Reporting a bug against the wrong one wasted a round, so the name
 * now carries `-cpu` or `-gpu` and everything derived from it (BuildConfig, About screen, diagnostics
 * export, bug reports) says the same thing.
 */
val buildFlavorTag = if (gpuOffloadBuild) "gpu" else "cpu"
val appVersionName = if (appVersionBase.endsWith("-$buildFlavorTag")) {
    appVersionBase
} else {
    "$appVersionBase-$buildFlavorTag"
}

val releaseKeystorePath = System.getenv("RELEASE_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
val releaseKeystorePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
val releaseKeyAlias = System.getenv("RELEASE_KEY_ALIAS")?.takeIf { it.isNotBlank() }
val releaseKeyPassword = System.getenv("RELEASE_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
val hasReleaseSigning = releaseKeystorePath != null &&
    file(releaseKeystorePath).isFile &&
    releaseKeystorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null

android {
    namespace = "io.droidnux.app"
    ndkVersion = "29.0.14206865"
    // Compose BOM 2026.11.01 (Compose 1.13.0 / Material 3 1.5.0) requires compileSdk >= 37.1.
    // targetSdk remains 36 (Android 16) to match Google Play target API policy (effective 2026-08-31).
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "io.droidnux.app"
        minSdk = 29
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            // GPU-04 artifacts target the physical-device ABI only: it halves the shaderc/glslang
            // cross-build cost (build time + runner disk) and the owner's device is arm64-v8a.
            // CPU-only release artifacts keep both ABIs.
            abiFilters += if (gpuOffloadBuild) listOf("arm64-v8a") else listOf("arm64-v8a", "x86_64")
        }

        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON")
                arguments += listOf("-DDROIDNUX_GPU_OFFLOAD=${if (gpuOffloadBuild) "ON" else "OFF"}")
                if (gpuOffloadBuild) {
                    // ggml-vulkan's shaderc/glslang/SPIRV-Tools external projects are long builds;
                    // parallelism keeps the GPU-04 job inside its CI timeout.
                    arguments += listOf("-DCMAKE_BUILD_PARALLEL_LEVEL=${Runtime.getRuntime().availableProcessors()}")
                }
            }
        }

        buildConfigField("boolean", "GPU_LLM_OFFLOAD_BUILD", gpuOffloadBuild.toString())
        buildConfigField("String", "SOURCE_COMMIT", escapeBuildConfigString(sourceCommit))
        buildConfigField("String", "CI_WORKFLOW", escapeBuildConfigString(ciWorkflow))
        buildConfigField("String", "CI_RUN_ID", escapeBuildConfigString(ciRunId))
        buildConfigField("String", "CI_RUN_URL", escapeBuildConfigString(ciRunUrl))
        buildConfigField("String", "BUILD_ORIGIN", escapeBuildConfigString(buildOrigin))
        buildConfigField("String", "BUILD_TIMESTAMP", escapeBuildConfigString(buildTimestamp))
        buildConfigField("String", "COMPILE_SDK_LABEL", escapeBuildConfigString("37.2"))
        buildConfigField("int", "MIN_SDK_INT", "29")
        buildConfigField("int", "TARGET_SDK_INT", "36")
        buildConfigField("String", "GRADLE_VERSION_PIN", escapeBuildConfigString("9.6.0"))
        buildConfigField("String", "AGP_VERSION_PIN", escapeBuildConfigString(libs.versions.agp.get()))
        buildConfigField("String", "KOTLIN_VERSION_PIN", escapeBuildConfigString(libs.versions.kotlin.get()))
        buildConfigField("String", "COMPOSE_BOM_PIN", escapeBuildConfigString(libs.versions.composeBom.get()))
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(checkNotNull(releaseKeystorePath))
                storePassword = checkNotNull(releaseKeystorePassword)
                keyAlias = checkNotNull(releaseKeyAlias)
                keyPassword = checkNotNull(releaseKeyPassword)
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isDebuggable = true
            isMinifyEnabled = false
        }
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.31.6"
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE.md",
                "/META-INF/LICENSE-notice.md",
            )
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all {
                it.testLogging {
                    events("passed", "skipped", "failed")
                    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                }
            }
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        htmlReport = true
        xmlReport = true
        textReport = true
        lintConfig = file("lint.xml")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.work.testing)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
