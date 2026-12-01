import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

val versionPropsText = providers.fileContents(
  rootProject.layout.projectDirectory.file("version.properties")
).asText.orElse("major=1\nminor=2\nbuild=1\n").get()
val versionProps = Properties().apply { load(versionPropsText.reader()) }
val verMajor = versionProps.getProperty("major", "1").trim().toIntOrNull() ?: 1
val verMinor = versionProps.getProperty("minor", "2").trim().toIntOrNull() ?: 2
val verBuild = versionProps.getProperty("build", "1").trim().toIntOrNull() ?: 1

val epochStart2026 = Instant.parse("2026-01-01T00:00:00Z")
val computedVersionCode = ChronoUnit.MINUTES.between(epochStart2026, Instant.now())
  .toInt()
  .coerceAtLeast(1)
val computedVersionName = "$verMajor.$verMinor.$verBuild"

val dhakaZone = ZoneId.of("Asia/Dhaka")
val dhakaNow = ZonedDateTime.now(dhakaZone)
val dhakaFileStamp = dhakaNow.format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm"))
val dhakaBuildDateDisplay = dhakaNow.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + " (Asia/Dhaka)"

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.pixash.kxmpzq"
    minSdk = 26
    targetSdk = 36
    versionCode = computedVersionCode
    versionName = computedVersionName
    buildConfigField("String", "BUILD_DATE_TIME", "\"$dhakaBuildDateDisplay\"")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    ndk {
      abiFilters += listOf("arm64-v8a", "armeabi-v7a")
    }
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.profileinstaller)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.ui)
  implementation(libs.androidx.media3.session)
  implementation(libs.androidx.media3.common)
  implementation(libs.libvlc.all)
  implementation(libs.tdlib.android.core)
  // implementation(libs.haze)
  implementation(libs.androidx.palette.ktx)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // implementation(libs.firebase.firestore)
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

abstract class ArchivePixashApkTask : DefaultTask() {
  @get:Input abstract val rootDirPath: Property<String>
  @get:Input abstract val buildDirPath: Property<String>
  @get:Input abstract val variantSuffix: Property<String>
  @get:Input abstract val apkFileName: Property<String>
  @get:Input abstract val majorVal: Property<Int>
  @get:Input abstract val minorVal: Property<Int>
  @get:Input abstract val nextBuildVal: Property<Int>

  @TaskAction
  fun archiveApk() {
    val suffix = variantSuffix.get()
    val sourceApk = File(buildDirPath.get(), "outputs/apk/$suffix/app-$suffix.apk")
    if (sourceApk.exists()) {
      val apkDir = File(rootDirPath.get(), "apk").apply { mkdirs() }
      File(apkDir, "Pixash-v1.1-release.apk").delete()
      File(apkDir, "Pixash-v1.2-release.apk").delete()

      val versionedTarget = File(apkDir, apkFileName.get())
      sourceApk.copyTo(versionedTarget, overwrite = true)
      sourceApk.copyTo(File(apkDir, "PixashPlay-latest.apk"), overwrite = true)

      val versionedApks = apkDir.listFiles { file ->
        file.isFile && file.name.startsWith("PixashPlay_v") && file.name.endsWith(".apk")
      }?.sortedByDescending { it.lastModified() }.orEmpty()
      versionedApks.drop(5).forEach { it.delete() }
    }

    val propsFile = File(rootDirPath.get(), "version.properties")
    propsFile.writeText("major=${majorVal.get()}\nminor=${minorVal.get()}\nbuild=${nextBuildVal.get()}\n")
  }
}

val archiveRootPath = rootProject.projectDir.absolutePath
val archiveBuildPath = layout.buildDirectory.asFile.get().absolutePath

val archiveDebugApkTask = tasks.register<ArchivePixashApkTask>("archiveDebugApk") {
  rootDirPath.set(archiveRootPath)
  buildDirPath.set(archiveBuildPath)
  variantSuffix.set("debug")
  apkFileName.set("PixashPlay_v${computedVersionName}_${dhakaFileStamp}_debug.apk")
  majorVal.set(verMajor)
  minorVal.set(verMinor)
  nextBuildVal.set(verBuild + 1)
}

val archiveReleaseApkTask = tasks.register<ArchivePixashApkTask>("archiveReleaseApk") {
  rootDirPath.set(archiveRootPath)
  buildDirPath.set(archiveBuildPath)
  variantSuffix.set("release")
  apkFileName.set("PixashPlay_v${computedVersionName}_${dhakaFileStamp}_release.apk")
  majorVal.set(verMajor)
  minorVal.set(verMinor)
  nextBuildVal.set(verBuild + 1)
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
  finalizedBy(archiveDebugApkTask)
}

tasks.matching { it.name == "assembleRelease" }.configureEach {
  finalizedBy(archiveReleaseApkTask)
}


