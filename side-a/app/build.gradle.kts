import com.android.build.api.artifact.SingleArtifact
import java.security.KeyStore
import java.security.MessageDigest
import java.util.HexFormat

plugins {
    id("com.android.application") version "8.11.1"
    id("org.jetbrains.kotlin.android") version "2.1.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
}

val appVersion = "0.12.0"
val appTitle = "PurrPods"
val versionParts = appVersion.split('.').map(String::toInt)
require(versionParts.size == 3 && versionParts.all { it in 0..999 })
val appVersionCode = versionParts.fold(0) { code, part -> code * 1_000 + part }
val updateKey = rootProject.file("../.signing/vesper.keystore")

android {
    namespace = "my.nighttalker.sidea"
    compileSdk = 36

    defaultConfig {
        applicationId = "my.nighttalker.sidea"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion
        resValue("string", "app_name", appTitle)
        resValue("string", "app_version", "v$appVersion")
    }

    // Side A 0.1.0 used the original development key. Keep that identity for updates.
    val original = signingConfigs.getByName("debug")
    val personal = signingConfigs.create("personal") {
        initWith(original)
        storeFile = updateKey
    }
    buildTypes {
        getByName("release") { signingConfig = personal }
    }

    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

val verifyUpdateKey = tasks.register("verifyUpdateKey") {
    val signing = android.signingConfigs.getByName("personal")
    val alias = signing.keyAlias
    val password = signing.storePassword
    doLast {
        check(updateKey.isFile) { "Restore the original Vesper keystore at $updateKey." }
        val store = KeyStore.getInstance(updateKey, password!!.toCharArray())
        val cert = checkNotNull(store.getCertificate(alias)) { "Missing original signing certificate" }
        val fingerprint = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert.encoded))
        check(fingerprint == "4b1965431f1bc6c325a29ece50913ef3ebd2bd99a2918eb61091f79a384e5c44") {
            "Wrong signing certificate. Restore the original Vesper keystore for in-place updates."
        }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(verifyUpdateKey) }

androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val exportApk = tasks.register<Copy>("exportApk") {
        from(variant.artifacts.get(SingleArtifact.APK))
        include("*.apk")
        into(rootProject.file("apk"))
        rename { "$appTitle $appVersion.apk" }
    }
    tasks.matching { it.name == "assembleRelease" }.configureEach { dependsOn(exportApk) }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.08.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.3")
    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-session:1.8.0")
    testImplementation("junit:junit:4.13.2")
}
