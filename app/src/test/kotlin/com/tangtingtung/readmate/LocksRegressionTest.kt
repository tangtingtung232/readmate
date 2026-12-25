package com.tangtingtung.readmate

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Validates: Requirements 29.1, 29.2, 29.3, 29.4
 *
 * Reads project configuration files from disk and asserts that the locked
 * build settings are still in place. No Android, Compose, or Room dependencies.
 *
 * Tests run from the app/ module directory, so project root is one level up.
 */
class LocksRegressionTest {

    // Resolve the workspace root by walking up from the module working directory
    // until we find settings.gradle.kts, so the test is robust to working-dir changes.
    private val projectRoot: File = run {
        var dir = File(System.getProperty("user.dir"))
        while (dir.parentFile != null && !File(dir, "settings.gradle.kts").exists()) {
            dir = dir.parentFile
        }
        dir
    }

    private fun read(vararg segments: String): String {
        val file = File(projectRoot, segments.joinToString(File.separator))
        assertTrue(file.exists(), "Expected file not found: ${file.absolutePath}")
        return file.readText()
    }

    // ── Manifest ─────────────────────────────────────────────────────────────

    @Test
    fun `manifest has allowBackup false`() {
        val manifest = read("app", "src", "main", "AndroidManifest.xml")
        assertTrue(manifest.contains("""android:allowBackup="false""""),
            "Manifest must contain android:allowBackup=\"false\"")
    }

    @Test
    fun `manifest has fullBackupContent false`() {
        val manifest = read("app", "src", "main", "AndroidManifest.xml")
        assertTrue(manifest.contains("""android:fullBackupContent="false""""),
            "Manifest must contain android:fullBackupContent=\"false\"")
    }

    @Test
    fun `manifest has no uses-permission elements`() {
        val manifest = read("app", "src", "main", "AndroidManifest.xml")
        assertFalse(manifest.contains("<uses-permission"),
            "Manifest must not declare any uses-permission (found one or more)")
    }

    @Test
    fun `namespace is com tangtingtung readmate`() {
        val appGradle = read("app", "build.gradle.kts")
        assertTrue(
            appGradle.contains("""namespace = "com.tangtingtung.readmate""""),
            "app/build.gradle.kts must set namespace = \"com.tangtingtung.readmate\""
        )
    }

    // ── app/build.gradle.kts ─────────────────────────────────────────────────

    @Test
    fun `applicationId is com tangtingtung readmate`() {
        val appGradle = read("app", "build.gradle.kts")
        assertTrue(
            appGradle.contains("""applicationId = "com.tangtingtung.readmate""""),
            "app/build.gradle.kts must set applicationId = \"com.tangtingtung.readmate\""
        )
    }

    @Test
    fun `compileSdk is 35`() {
        val appGradle = read("app", "build.gradle.kts")
        assertTrue(appGradle.contains("compileSdk = 35"),
            "app/build.gradle.kts must set compileSdk = 35")
    }

    @Test
    fun `targetSdk is 35`() {
        val appGradle = read("app", "build.gradle.kts")
        assertTrue(appGradle.contains("targetSdk = 35"),
            "app/build.gradle.kts must set targetSdk = 35")
    }

    @Test
    fun `minSdk is 26`() {
        val appGradle = read("app", "build.gradle.kts")
        assertTrue(appGradle.contains("minSdk = 26"),
            "app/build.gradle.kts must set minSdk = 26")
    }

    @Test
    fun `jdk toolchain is 21`() {
        val appGradle = read("app", "build.gradle.kts")
        // Accept either jvmToolchain(21) or sourceCompatibility = JavaVersion.VERSION_21
        val hasToolchain = appGradle.contains("jvmToolchain(21)")
        val hasSourceCompat = appGradle.contains("VERSION_21")
        assertTrue(hasToolchain || hasSourceCompat,
            "app/build.gradle.kts must configure JDK 21 via jvmToolchain(21) or JavaVersion.VERSION_21")
    }

    // ── Gradle wrapper ───────────────────────────────────────────────────────

    @Test
    fun `gradle wrapper version is 8_9`() {
        val props = read("gradle", "wrapper", "gradle-wrapper.properties")
        assertTrue(props.contains("gradle-8.9-"),
            "gradle-wrapper.properties must reference gradle-8.9 (found no match)")
    }

    // ── Version catalog ──────────────────────────────────────────────────────

    @Test
    fun `agp version is 8_7_3`() {
        val catalog = read("gradle", "libs.versions.toml")
        assertTrue(catalog.contains("""agp = "8.7.3""""),
            "libs.versions.toml must set agp = \"8.7.3\"")
    }

    @Test
    fun `kotlin version is 2_0_21`() {
        val catalog = read("gradle", "libs.versions.toml")
        assertTrue(catalog.contains("""kotlin = "2.0.21""""),
            "libs.versions.toml must set kotlin = \"2.0.21\"")
    }
}
