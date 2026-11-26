plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("kotlin-kapt")
}

import java.util.Properties
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import org.gradle.internal.os.OperatingSystem
import org.gradle.api.tasks.bundling.Zip
import java.nio.ByteBuffer
import java.nio.ByteOrder

// The F-Droid edition (-Pdistribution=fdroid): its own package name, and none of Google's libraries or Gradle plugins
// (Firebase Crashlytics, Analytics and App Check, Play's in-app review). The default build is the Google Play app.
val fdroidEdition = (findProperty("distribution") as? String) == "fdroid"
if (!fdroidEdition) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

// The Firebase project currently has a release client only; skip non-release processing.
tasks.configureEach {
    if (
        name.startsWith("process") &&
        name.endsWith("GoogleServices") &&
        !name.contains("Release")
    ) {
        enabled = false
    }
    if (
        name.startsWith("uploadCrashlyticsMappingFile") &&
        !name.contains("Release")
    ) {
        enabled = false
    }
    // The ART baseline profile isn't byte-for-byte reproducible between machines, so the F-Droid edition goes without.
    if (fdroidEdition && name.contains("ArtProfile")) {
        enabled = false
    }
}

val liveForwardHttpPort = ((findProperty("liveForwardHttpPort") as? String)?.toIntOrNull() ?: 56323).coerceAtLeast(1024)
val releaseAbiFilters = listOf("arm64-v8a", "x86_64")

android {
    namespace = "com.majordaftapps.sshpeaches.app"
    compileSdk = 36
    // The NDK installed for the native modules; without it, AGP's default NDK (not installed) is missing and the
    // release build packages native libraries unstripped, debug info and build paths included.
    ndkVersion = "27.0.11902837"
    val liveSuiteAnnotation = "com.majordaftapps.sshpeaches.app.testutil.LiveTransportTest"
    val releaseLaneAnnotation = "com.majordaftapps.sshpeaches.app.testutil.ReleaseLaneTest"
    val storeScreenshotAnnotation = "com.majordaftapps.sshpeaches.app.testutil.StoreScreenshotTest"
    val releaseInstrumentationRequested = gradle.startParameter.taskNames.any { taskName ->
        val lowerName = taskName.lowercase()
        lowerName.contains("releaselaneandroidtest") ||
            lowerName.contains("releaselanemanageddevicescheck") ||
            (lowerName.contains("release") && lowerName.contains("androidtest"))
    }
    val liveSuiteRequested = gradle.startParameter.taskNames.any {
        it.contains("liveAndroidTest", ignoreCase = true)
    }
    val liveSshHost = (findProperty("liveSshHost") as? String)
        ?.takeIf { it.isNotBlank() }
        ?: "10.0.2.2"
    val liveSshPort = ((findProperty("liveSshPort") as? String)?.toIntOrNull() ?: 56321).coerceAtLeast(1024)
    val liveSshUsername = (findProperty("liveSshUsername") as? String)
        ?.takeIf { it.isNotBlank() }
        ?: "tester"
    val liveSshPassword = (findProperty("liveSshPassword") as? String)
        ?.takeIf { it.isNotBlank() }
        ?: "peaches-password"

    val keystoreProperties = Properties().apply {
        val propsFile = rootProject.file(".keystore/keystore.properties")
        if (propsFile.exists()) {
            propsFile.inputStream().use { load(it) }
        }
    }
    fun keystoreProp(name: String): String? =
        (keystoreProperties[name] as? String)
            ?: (project.findProperty(name) as? String)
            ?: System.getenv(name)

    val diagnosticsEndpoint = (
        keystoreProp("SSHPEACHES_DIAGNOSTICS_ENDPOINT")
            ?: ""
        ).replace("\"", "\\\"")

    defaultConfig {
        applicationId = if (fdroidEdition) "com.majordaftapps.sshpeaches.fdroid" else "com.majordaftapps.sshpeaches"
        minSdk = 26
        targetSdk = 36
        // Version-code convention for 0.x releases: MMpp.
        // Examples: 0.10.10 -> 1010, 0.11.0 -> 1100.
        versionCode = 1000001
        versionName = "1.0.1-beta1"
        buildConfigField("String", "DIAGNOSTICS_ENDPOINT", "\"$diagnosticsEndpoint\"")
        // Crash, usage and problem reports go through Firebase and App Check (Play Integrity): Google Play edition only.
        buildConfigField("boolean", "REPORTS_AVAILABLE", (!fdroidEdition).toString())
        buildConfigField(
            "String",
            "STORE_PAGE_URL",
            if (fdroidEdition) {
                "\"https://f-droid.org/packages/com.majordaftapps.sshpeaches.fdroid/\""
            } else {
                "\"https://play.google.com/store/apps/details?id=com.majordaftapps.sshpeaches\""
            }
        )
        ndk {
            abiFilters += releaseAbiFilters
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
        if (liveSuiteRequested) {
            testInstrumentationRunnerArguments["annotation"] = liveSuiteAnnotation
            testInstrumentationRunnerArguments["notAnnotation"] = "$releaseLaneAnnotation,$storeScreenshotAnnotation"
            testInstrumentationRunnerArguments["liveSshHost"] = liveSshHost
            testInstrumentationRunnerArguments["liveSshPort"] = liveSshPort.toString()
            testInstrumentationRunnerArguments["liveSshUsername"] = liveSshUsername
            testInstrumentationRunnerArguments["liveSshPassword"] = liveSshPassword
            testInstrumentationRunnerArguments["liveSshKeyUsername"] = "tester-key"
            testInstrumentationRunnerArguments["liveForwardHttpPort"] = liveForwardHttpPort.toString()
        } else if (releaseInstrumentationRequested) {
            testInstrumentationRunnerArguments["annotation"] = releaseLaneAnnotation
            testInstrumentationRunnerArguments["notAnnotation"] = "$liveSuiteAnnotation,$storeScreenshotAnnotation"
        } else {
            testInstrumentationRunnerArguments["notAnnotation"] =
                "$liveSuiteAnnotation,$releaseLaneAnnotation,$storeScreenshotAnnotation"
        }
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val storeFilePath = keystoreProp("SSHPEACHES_STORE_FILE")
        ?: keystoreProp("storeFile")
        ?: keystoreProp("STORE_FILE")
        ?: rootProject.file(".keystore/sshpeaches").takeIf { it.exists() }?.path
    val storePassword = keystoreProp("SSHPEACHES_STORE_PASSWORD")
        ?: keystoreProp("storePassword")
        ?: keystoreProp("STORE_PASSWORD")
    val keyAlias = keystoreProp("SSHPEACHES_KEY_ALIAS")
        ?: keystoreProp("keyAlias")
        ?: keystoreProp("KEY_ALIAS")
    val keyPassword = keystoreProp("SSHPEACHES_KEY_PASSWORD")
        ?: keystoreProp("keyPassword")
        ?: keystoreProp("KEY_PASSWORD")

    val releaseSigning = if (
        !storeFilePath.isNullOrBlank() &&
        !storePassword.isNullOrBlank() &&
        !keyAlias.isNullOrBlank() &&
        !keyPassword.isNullOrBlank()
    ) {
        signingConfigs.create("release") {
            storeFile = file(storeFilePath)
            this.storePassword = storePassword
            this.keyAlias = keyAlias
            this.keyPassword = keyPassword
        }
    } else {
        null
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                debugSymbolLevel = "FULL"
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releaseInstrumentationRequested) {
                proguardFile("proguard-release-androidtest-rules.pro")
            }
            testProguardFiles("proguard-release-test-apk-rules.pro")
            if (fdroidEdition) {
                // Left unsigned like F-Droid's own build of it; tools/fdroid/sign.sh signs it with the F-Droid edition key.
            } else if (releaseSigning != null) {
                signingConfig = releaseSigning
            } else {
                logger.warn("Release signing is not configured; set SSHPEACHES_* keystore properties.")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // The code editor's TextMate module uses newer java.* APIs (backfilled below API 33).
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Bouncy Castle's bcprov, bcpkix and bcutil each ship the same license file.
            excludes += "/META-INF/LICENSE.md"
        }
    }
    if (fdroidEdition) {
        // F-Droid must rebuild the APK byte for byte: no dependency list encrypted for Google, and no git state
        // (this tree is often built from a copy without .git, F-Droid builds from a checkout).
        dependenciesInfo {
            includeInApk = false
            includeInBundle = false
        }
        buildTypes.configureEach { vcsInfo.include = false }
    }
    sourceSets {
        getByName("main") {
            java.srcDir(if (fdroidEdition) "src/fdroid/java" else "src/play/java")
        }
        if (fdroidEdition) {
            // The release-only classes use Firebase; the F-Droid release gets the debug build's no-op versions.
            getByName("release") {
                java.setSrcDirs(listOf("src/debug/java"))
            }
        }
        getByName("benchmark") {
            java.srcDir("src/debug/java")
        }
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                // Robolectric resolves its Android framework jar through its own
                // Maven resolver. Keep that lookup local and deterministic.
                test.systemProperty(
                    "maven.repo.local",
                    System.getProperty("maven.repo.local")
                        ?: "${System.getProperty("user.home")}${File.separator}.m2${File.separator}repository",
                )
                // Prefer a memory-backed tmpdir when available; Robolectric temp
                // cleanup races with async app I/O on loaded disks.
                val shm = File("/dev/shm")
                if (shm.isDirectory && shm.canWrite()) {
                    test.systemProperty("java.io.tmpdir", shm.absolutePath)
                }
            }
        }
        managedDevices {
            localDevices {
                create("pixel2Api34") {
                    device = "Medium Phone"
                    apiLevel = 34
                    systemImageSource = "aosp-atd"
                    testedAbi = "x86_64"
                }
                create("nexus9Api34") {
                    device = "Nexus 9"
                    apiLevel = 34
                    systemImageSource = "aosp-atd"
                    testedAbi = "x86_64"
                }
            }
        }
    }
    testBuildType = if (releaseInstrumentationRequested) "release" else "debug"
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-process:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")

    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material3.adaptive:adaptive:1.0.0")
    implementation("androidx.compose.material3.adaptive:adaptive-layout:1.0.0")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.datastore:datastore-preferences:1.0.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("org.slf4j:slf4j-api:2.0.17")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")
    // Draws the bundled OS logos directly (OsLogo); the same version coil-svg uses.
    implementation("com.caverock:androidsvg-aar:1.4")
    implementation("com.hierynomus:sshj:0.40.0")
    // File boost client (QUIC), built from tools/boost with gomobile: arm64-v8a and x86_64 only.
    implementation(files("libs/boostclient.aar"))
    // Code editor for snippets and remote files (LGPL-2.1). 0.23.4 is built with Kotlin 1.9.22 like this app.
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(platform("io.github.Rosemoe.sora-editor:bom:0.23.4"))
    implementation("io.github.Rosemoe.sora-editor:editor")
    implementation("io.github.Rosemoe.sora-editor:language-textmate")
    implementation("org.bouncycastle:bcprov-jdk18on:1.86")
    // sshj 0.40.0 pulls bcpkix/bcutil 1.80, which have known advisories (CVE-2026-5588 and others); keep all three on one
    // current release.
    implementation("org.bouncycastle:bcpkix-jdk18on:1.86")
    implementation("org.bouncycastle:bcutil-jdk18on:1.86")
    implementation("com.google.zxing:core:3.5.4")
    if (!fdroidEdition) {
        // Google Play's in-app review sheet, asked for once after a good session (ReviewPrompt, src/play).
        implementation("com.google.android.play:review-ktx:2.0.2")
    }
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation(project(":terminal-emulator"))
    implementation(project(":terminal-view"))
    implementation("com.google.guava:listenablefuture:1.0")
    debugRuntimeOnly("org.slf4j:slf4j-simple:2.0.17")
    releaseRuntimeOnly("org.slf4j:slf4j-nop:2.0.7")

    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    kapt("androidx.room:room-compiler:$roomVersion")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.apache.sshd:sshd-core:2.12.1")
    testImplementation("org.apache.sshd:sshd-sftp:2.12.1")
    testImplementation("org.robolectric:robolectric:4.11.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    androidTestImplementation("androidx.tracing:tracing:1.0.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-intents:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    if (!fdroidEdition) {
        val firebaseBom = platform("com.google.firebase:firebase-bom:33.7.0")
        releaseImplementation(firebaseBom)
        releaseImplementation("com.google.firebase:firebase-crashlytics")
        releaseImplementation("com.google.firebase:firebase-crashlytics-ndk")
        releaseImplementation("com.google.firebase:firebase-analytics")
        releaseImplementation("com.google.firebase:firebase-appcheck-playintegrity")
    }

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

val liveServerMainClass = "com.majordaftapps.sshpeaches.livetest.LiveSshServerKt"
val liveServerPort = ((findProperty("liveSshPort") as? String)?.toIntOrNull() ?: 56321).coerceAtLeast(1024)
val liveServerStateDir = rootProject.layout.buildDirectory.dir("live-ssh-server-state")
val liveServerMarkerFile = layout.buildDirectory.file("live-ssh-server/process.properties")
val liveServerLogFile = layout.buildDirectory.file("live-ssh-server/server.log")
val liveSshUseAdbReverse = (findProperty("liveSshUseAdbReverse") as? String)?.equals("true", ignoreCase = true) == true
val liveSshDeviceSerial = (findProperty("liveSshDeviceSerial") as? String)?.takeIf { it.isNotBlank() }
val liveSshHostKeyAlgorithm = (findProperty("liveSshHostKeyAlgorithm") as? String)?.takeIf { it.isNotBlank() } ?: "RSA"

fun adbExecutablePath(): String {
    val adbName = if (OperatingSystem.current().isWindows) "adb.exe" else "adb"
    return File(android.sdkDirectory, "platform-tools/$adbName").absolutePath
}

fun Project.helperRuntimeClasspath(): String {
    val helperProject = project(":tools:live-ssh-server")
    val jarTask = helperProject.tasks.named("jar").get()
    val jarFile = jarTask.outputs.files.singleFile
    val runtimeClasspath = helperProject.configurations.getByName("runtimeClasspath").files
    return (runtimeClasspath + jarFile).joinToString(File.pathSeparator) { it.absolutePath }
}

fun adbCommand(vararg args: String): List<String> = buildList {
    add(adbExecutablePath())
    liveSshDeviceSerial?.let {
        add("-s")
        add(it)
    }
    addAll(args)
}

fun Project.captureCommandOutput(command: List<String>, ignoreExitValue: Boolean = false): String {
    val process = ProcessBuilder(command)
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().use { it.readText() }
    val exitCode = process.waitFor()
    if (exitCode != 0 && !ignoreExitValue) {
        throw GradleException("Command failed with exit code $exitCode: ${command.joinToString(" ")}\n$output")
    }
    return output.trim()
}

tasks.register("startLiveSshServer") {
    dependsOn(":tools:live-ssh-server:jar")
    doLast {
        val markerFile = liveServerMarkerFile.get().asFile
        val logFile = liveServerLogFile.get().asFile
        markerFile.parentFile.mkdirs()
        logFile.parentFile.mkdirs()
        if (markerFile.exists()) {
            logger.lifecycle("Live SSH server marker exists; stopping stale process first.")
            val pid = markerFile.readLines()
                .firstOrNull { it.startsWith("pid=") }
                ?.substringAfter("=")
                ?.toLongOrNull()
            if (pid != null) {
                ProcessHandle.of(pid).ifPresent { handle ->
                    handle.destroy()
                    handle.onExit().get(5, TimeUnit.SECONDS)
                }
            }
            markerFile.delete()
        }

        val javaExecutable = File(
            System.getProperty("java.home"),
            if (OperatingSystem.current().isWindows) "bin/java.exe" else "bin/java"
        ).absolutePath
        val process = ProcessBuilder(
            javaExecutable,
            "-cp",
            helperRuntimeClasspath(),
            liveServerMainClass,
            "--port=$liveServerPort",
            "--httpPort=$liveForwardHttpPort",
            "--stateDir=${liveServerStateDir.get().asFile.absolutePath}",
            "--keyProfile=primary",
            "--hostKeyAlgorithm=$liveSshHostKeyAlgorithm"
        )
            .directory(rootProject.projectDir)
            .redirectErrorStream(true)
            .start()

        val reader = process.inputStream.bufferedReader()
        val readyLine = buildString {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20)
            while (System.nanoTime() < deadline) {
                val line = reader.readLine() ?: break
                logFile.appendText(line + System.lineSeparator())
                if (line.startsWith("LIVE_SSH_SERVER_READY")) {
                    append(line)
                    break
                }
            }
        }

        check(readyLine.isNotBlank()) {
            "Live SSH server failed to start. Check ${logFile.absolutePath}"
        }

        val pid = process.pid()
        markerFile.writeText(
            buildString {
                appendLine("pid=$pid")
                appendLine("ready=$readyLine")
            }
        )

        if (liveSshUseAdbReverse) {
            val adbArgs = buildList {
                add(adbExecutablePath())
                liveSshDeviceSerial?.let {
                    add("-s")
                    add(it)
                }
                add("reverse")
                add("tcp:$liveServerPort")
                add("tcp:$liveServerPort")
            }
            captureCommandOutput(adbArgs)
        }
    }
}

tasks.register("stopLiveSshServer") {
    doLast {
        if (liveSshUseAdbReverse) {
            val adbArgs = buildList {
                add(adbExecutablePath())
                liveSshDeviceSerial?.let {
                    add("-s")
                    add(it)
                }
                add("reverse")
                add("--remove")
                add("tcp:$liveServerPort")
            }
            captureCommandOutput(adbArgs, ignoreExitValue = true)
        }

        val markerFile = liveServerMarkerFile.get().asFile
        if (!markerFile.exists()) {
            return@doLast
        }
        val pid = markerFile.readLines()
            .firstOrNull { it.startsWith("pid=") }
            ?.substringAfter("=")
            ?.toLongOrNull()
        if (pid != null) {
            ProcessHandle.of(pid).ifPresent { handle ->
                handle.destroy()
                runCatching { handle.onExit().get(10, TimeUnit.SECONDS) }
                if (handle.isAlive) {
                    handle.destroyForcibly()
                }
            }
        }
        markerFile.delete()
    }
}

tasks.matching { it.name == "connectedDebugAndroidTest" }.configureEach {
    doNotTrackState("UTP result locks on Windows can leave unreadable .lck files in task outputs.")
    if (gradle.startParameter.taskNames.any { it.contains("liveAndroidTest", ignoreCase = true) }) {
        dependsOn("startLiveSshServer")
        finalizedBy("stopLiveSshServer")
    }
}

tasks.register("liveAndroidTest") {
    group = "verification"
    description = "Runs only the live SSH/SFTP/SCP instrumentation suite against the sandboxed helper server."
    dependsOn("connectedDebugAndroidTest")
}

tasks.register("releaseLaneAndroidTest") {
    group = "verification"
    description = "Runs the release-lane instrumentation smoke suite against the release APK on the connected device/emulator."
    dependsOn("connectedReleaseLaunchCheck", "connectedAndroidTest")
}

tasks.register("releaseLaneManagedDevicesCheck") {
    group = "verification"
    description = "Runs the release-lane instrumentation smoke suite against the release APK on the managed phone and tablet emulators."
    dependsOn("pixel2Api34ReleaseAndroidTest", "nexus9Api34ReleaseAndroidTest")
}

val packageReleaseNativeDebugSymbols = tasks.register<Zip>("packageReleaseNativeDebugSymbols") {
    group = "build"
    description = "Packages Play Console native debug symbols for the release build."
    dependsOn("mergeReleaseNativeLibs")
    from(layout.buildDirectory.dir("intermediates/merged_native_libs/release/mergeReleaseNativeLibs/out/lib")) {
        include(releaseAbiFilters.map { "$it/**" })
    }
    destinationDirectory.set(layout.buildDirectory.dir("outputs/native-debug-symbols/release"))
    archiveFileName.set("native-debug-symbols.zip")
}

tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
    finalizedBy(packageReleaseNativeDebugSymbols)
}

/** LOAD segments of a 64-bit ELF file aligned to less than 16 KB (empty for anything else). */
fun under16KbLoadSegments(so: File): List<Long> {
    val bytes = so.readBytes()
    if (bytes.size < 64 || bytes[0] != 0x7f.toByte() || bytes[1] != 'E'.code.toByte() || bytes[4].toInt() != 2) {
        return emptyList()
    }
    val elf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val headersAt = elf.getLong(0x20).toInt()
    val headerSize = elf.getShort(0x36).toInt()
    return (0 until elf.getShort(0x38).toInt()).mapNotNull { i ->
        val at = headersAt + i * headerSize
        elf.getLong(at + 0x30).takeIf { elf.getInt(at) == 1 && it < 16_384 }
    }
}

// Phones with 16 KB memory pages can't load a library with 4 KB-aligned segments, and emulators (4 KB pages) never
// notice. Every native library the app packages is checked here: libtermux silently came out 4 KB-aligned once its
// ndk-build lacked the linker flag.
tasks.matching { Regex("merge\\w*NativeLibs").matches(it.name) }.configureEach {
    doLast {
        val misaligned = outputs.files.asFileTree.files
            .filter { it.name.endsWith(".so") && under16KbLoadSegments(it).isNotEmpty() }
            .map { "${it.parentFile.name}/${it.name}" }
            .sorted()
        check(misaligned.isEmpty()) { "Native libraries not 16 KB-aligned: ${misaligned.joinToString()}" }
    }
}

tasks.register("connectedReleaseLaunchCheck") {
    group = "verification"
    description = "Installs the release APK on the connected device/emulator and fails if cold launch crashes."
    dependsOn("installRelease")
    doLast {
        val packageName = "com.majordaftapps.sshpeaches"
        val launcherComponent = "$packageName/com.majordaftapps.sshpeaches.app.MainActivity"

        captureCommandOutput(adbCommand("logcat", "-c"), ignoreExitValue = true)
        captureCommandOutput(adbCommand("shell", "am", "force-stop", packageName), ignoreExitValue = true)
        captureCommandOutput(adbCommand("shell", "pm", "clear", packageName), ignoreExitValue = true)

        val launchOutput = captureCommandOutput(
            adbCommand("shell", "am", "start", "-n", launcherComponent)
        )

        Thread.sleep(8_000)

        val pid = captureCommandOutput(
            adbCommand("shell", "pidof", packageName),
            ignoreExitValue = true
        )
        if (pid.isNotBlank()) {
            return@doLast
        }

        val crashLog = captureCommandOutput(
            adbCommand("logcat", "-d", "-v", "brief", "AndroidRuntime:E", "*:S"),
            ignoreExitValue = true
        )

        throw GradleException(
            buildString {
                appendLine("Release app crashed or exited during cold launch.")
                appendLine("Launch output:")
                appendLine(launchOutput)
                if (crashLog.isNotBlank()) {
                    appendLine()
                    appendLine("Crash log:")
                    appendLine(crashLog)
                }
            }
        )
    }
}

tasks.matching { it.name == "installBenchmark" }.configureEach {
    doFirst {
        captureCommandOutput(adbCommand("uninstall", "com.majordaftapps.sshpeaches"), ignoreExitValue = true)
    }
}

// Play Console treats any top-level zip directory other than `base/` as an
// app module. Injecting `BNDL/native-debug-symbols/` made bundletool (and
// Play) reject the AAB with "Module 'BNDL' is missing mandatory file
// 'manifest/AndroidManifest.xml'". Re-zipping with jarsigner also rewrote
// every entry with data-descriptor flags, unlike AGP's zipflinger output.
// Upload native-debug-symbols.zip beside the AGP-signed bundle instead.
tasks.register("embedReleaseNativeSymbols") {
    group = "build"
    description = "Checks the AGP-signed release AAB and packages a sidecar native-debug-symbols.zip for Play Console."
    dependsOn("bundleRelease", "packageReleaseNativeDebugSymbols")
    doLast {
        val aab = layout.buildDirectory.file("outputs/bundle/release/app-release.aab").get().asFile
        val symbolsZip = layout.buildDirectory
            .file("outputs/native-debug-symbols/release/native-debug-symbols.zip")
            .get()
            .asFile
        if (!aab.exists() || !symbolsZip.exists()) {
            throw GradleException("Missing bundle or native debug symbols; run bundleRelease first.")
        }
        ZipFile(aab).use { archive ->
            val bndlEntries = archive.entries().asSequence().map { it.name }.filter { it.startsWith("BNDL/") }.toList()
            if (bndlEntries.isNotEmpty()) {
                throw GradleException(
                    "AAB contains BNDL/ entries, which Play treats as a module and rejects. " +
                        "Use the unmodified bundleRelease output. Sample: ${bndlEntries.take(3)}"
                )
            }
        }
        logger.lifecycle("Release AAB ready at ${aab.absolutePath}")
        logger.lifecycle("Upload native debug symbols from ${symbolsZip.absolutePath}")
    }
}
