package com.example

import com.example.data.local.SeedData
import com.example.data.security.UrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaValidationTest {

    @Test
    fun urlValidator_acceptsOfficialHttpsAndRejectsUnsafeSchemes() {
        assertTrue(UrlValidator.sanitizeAndValidateHttpsUrl("https://www.jiocinema.com").isSuccess)
        assertTrue(UrlValidator.sanitizeAndValidateHttpsUrl("nptel.ac.in").isSuccess)

        assertTrue(UrlValidator.sanitizeAndValidateHttpsUrl("http://example.com").isFailure)
        assertTrue(UrlValidator.sanitizeAndValidateHttpsUrl("javascript:alert(1)").isFailure)
        assertTrue(UrlValidator.sanitizeAndValidateHttpsUrl("https://localhost/admin").isFailure)
        assertTrue(UrlValidator.sanitizeAndValidateHttpsUrl("https://127.0.0.1/").isFailure)
        assertTrue(UrlValidator.sanitizeAndValidateHttpsUrl("https://192.168.1.1/").isFailure)
    }

    @Test
    fun urlValidator_sanitizesSlugsAndValidatesDocumentIds() {
        assertEquals("disney-hotstar", UrlValidator.sanitizeSlug("Disney+ Hotstar", "site"))
        assertEquals("nptel", UrlValidator.sanitizeSlug("  NPTEL  ", "site"))
        assertTrue(UrlValidator.sanitizeSlug("!", "cat").startsWith("cat-"))

        assertTrue(UrlValidator.isValidDocumentId("disney-hotstar"))
        assertTrue(UrlValidator.isValidDocumentId("user_UID_123"))
        assertFalse(UrlValidator.isValidDocumentId(""))
        assertFalse(UrlValidator.isValidDocumentId("../secret"))
        assertFalse(UrlValidator.isValidDocumentId("has space"))
        assertFalse(UrlValidator.isValidDocumentId("a".repeat(129)))
    }

    @Test
    fun seedData_containsAllEightCategoriesAndUniqueValidOfficialUrls() {
        assertEquals(8, SeedData.defaultCategories.size)
        assertEquals(
            listOf("Movies", "Anime", "Manga", "Games", "Applications", "Websites", "Education", "Technology"),
            SeedData.defaultCategories.map { it.name }
        )
        val slugs = SeedData.defaultCategories.map { it.slug }.toSet()
        val generatedSiteIds = mutableSetOf<String>()
        SeedData.defaultWebsites.forEach { site ->
            assertTrue("Missing category ${site.categorySlug}", site.categorySlug in slugs)
            assertTrue("Invalid URL ${site.url}", UrlValidator.isSafeOpenableHttps(site.url))
            assertTrue("Name out of bounds: ${site.name}", site.name.length in 2..60)
            assertTrue("Description out of bounds: ${site.name}", site.description.length in 8..240)
            val id = UrlValidator.sanitizeSlug(site.name, "site")
            assertTrue("Duplicate site slug $id", generatedSiteIds.add(id))
            assertTrue("Invalid site doc id $id", UrlValidator.isValidDocumentId(id))
        }
    }

    @Test
    fun adminRbac_resolvesRolesPermissionsAndLegacyRecordsSafely() {
        val bootstrapRole = com.example.data.firebase.AdminRole.fromAdminRecord(null, isBootstrapSuperAdmin = true)
        assertEquals(com.example.data.firebase.AdminRole.SUPER_ADMIN, bootstrapRole)
        val bootstrapPerms = com.example.data.firebase.AdminPermission.resolve(null, isBootstrapSuperAdmin = true)
        assertEquals(com.example.data.firebase.AdminPermission.entries.toSet(), bootstrapPerms)

        // Legacy /admins/{uid} doc without role/permissions -> standard ADMIN with 5 assignable perms, never MANAGE_ADMINS
        val legacyDoc = com.example.data.firebase.AdminRecordModel(
            uid = "legacy_1",
            email = "legacy@example.com",
            role = "",
            permissions = emptyList()
        )
        assertEquals(
            com.example.data.firebase.AdminRole.ADMIN,
            com.example.data.firebase.AdminRole.fromAdminRecord(legacyDoc, isBootstrapSuperAdmin = false)
        )
        val legacyPerms = com.example.data.firebase.AdminPermission.resolve(legacyDoc, isBootstrapSuperAdmin = false)
        assertEquals(com.example.data.firebase.AdminPermission.assignableNonSuperAdmin.toSet(), legacyPerms)
        assertFalse(com.example.data.firebase.AdminPermission.MANAGE_ADMINS in legacyPerms)

        // Non-Super-Admin must have MANAGE_ADMINS stripped even if present in keys
        val modDoc = com.example.data.firebase.AdminRecordModel(
            uid = "mod_1",
            email = "mod@example.com",
            role = "moderator",
            permissions = listOf("manage_content", "manage_admins", "unknown_perm")
        )
        assertEquals(
            com.example.data.firebase.AdminRole.MODERATOR,
            com.example.data.firebase.AdminRole.fromAdminRecord(modDoc, isBootstrapSuperAdmin = false)
        )
        assertEquals(
            setOf(com.example.data.firebase.AdminPermission.MANAGE_CONTENT),
            com.example.data.firebase.AdminPermission.resolve(modDoc, isBootstrapSuperAdmin = false)
        )

        // Normal user / null record / unknown role -> USER with zero permissions
        assertEquals(
            com.example.data.firebase.AdminRole.USER,
            com.example.data.firebase.AdminRole.fromAdminRecord(null, isBootstrapSuperAdmin = false)
        )
        assertTrue(com.example.data.firebase.AdminPermission.resolve(null, isBootstrapSuperAdmin = false).isEmpty())

        assertTrue(com.example.data.firebase.isBootstrapSuperAdminEmail("SAYAMLALHARVANS@GMAIL.COM"))
        assertFalse(com.example.data.firebase.isBootstrapSuperAdminEmail("other@gmail.com"))
    }

    @Test
    fun adminBackendClient_validatesBaseUrlStrictly() {
        assertEquals("", com.example.data.firebase.AdminBackendClient.validateBaseUrl(""))
        assertEquals("", com.example.data.firebase.AdminBackendClient.validateBaseUrl("http://asia-south1-demo.cloudfunctions.net/nexoraAdminApi"))
        assertEquals("", com.example.data.firebase.AdminBackendClient.validateBaseUrl("https://localhost/nexoraAdminApi"))
        assertEquals("", com.example.data.firebase.AdminBackendClient.validateBaseUrl("https://example.com/api?foo=bar"))
        assertEquals("", com.example.data.firebase.AdminBackendClient.validateBaseUrl("https://example.com/api#frag"))
        assertEquals("", com.example.data.firebase.AdminBackendClient.validateBaseUrl("example.com/api"))
        assertEquals(
            "https://asia-south1-gen-lang-client-0773615650.cloudfunctions.net/nexoraAdminApi",
            com.example.data.firebase.AdminBackendClient.validateBaseUrl(
                "  https://asia-south1-gen-lang-client-0773615650.cloudfunctions.net/nexoraAdminApi/  "
            )
        )
    }

    @Test
    fun githubReleaseUrlValidator_acceptsOnlyDirectGithubReleaseApks() {
        val validTagged = "https://github.com/sayam/nexora/releases/download/v1.1.0/nexora-v1.1.0.apk"
        val validLatest = "https://github.com/sayam/nexora/releases/latest/download/nexora-release.apk"
        assertTrue(com.example.data.firebase.GithubReleaseUrlValidator.validateDownloadUrl(validTagged).isSuccess)
        assertTrue(com.example.data.firebase.GithubReleaseUrlValidator.validateDownloadUrl("  $validLatest  ").isSuccess)
        assertEquals("sayam/nexora", com.example.data.firebase.GithubReleaseUrlValidator.extractRepoSlug(validTagged))
        assertEquals("nexora-v1.1.0.apk", com.example.data.firebase.GithubReleaseUrlValidator.extractApkFileName(validTagged))

        val rejected = listOf(
            "",
            "http://github.com/sayam/nexora/releases/download/v1.1.0/nexora.apk",
            "https://evil.com/sayam/nexora/releases/download/v1.1.0/nexora.apk",
            "https://github.com.evil.com/sayam/nexora/releases/download/v1.1.0/nexora.apk",
            "https://github.com/sayam/nexora/releases/download/v1.1.0/nexora.zip",
            "https://github.com/sayam/nexora/releases/download/v1.1.0/nexora.apk?token=123",
            "https://github.com/sayam/nexora/releases/download/v1.1.0/nexora.apk#frag",
            "https://github.com/sayam/nexora/releases/download/v1.1.0/../secret.apk",
            "https://github.com/sayam/nexora/releases/download/v1.1.0/%2e%2e/secret.apk",
            "https://github.com/sayam/nexora/blob/main/nexora.apk",
            "https://user:pass@github.com/sayam/nexora/releases/download/v1.1.0/nexora.apk"
        )
        rejected.forEach { bad ->
            assertFalse("Expected rejection for $bad", com.example.data.firebase.GithubReleaseUrlValidator.isValid(bad))
        }
    }

    @Test
    fun appUpdateModels_validateVersionsTypesAndNewerCheck() {
        assertEquals("1.2.0", com.example.data.firebase.GithubReleaseUrlValidator.normalizeVersionName("  v1.2.0 "))
        assertTrue(com.example.data.firebase.GithubReleaseUrlValidator.validateVersionName("V2.0.1-beta+4").isSuccess)
        assertTrue(com.example.data.firebase.GithubReleaseUrlValidator.validateVersionName("").isFailure)
        assertTrue(com.example.data.firebase.GithubReleaseUrlValidator.validateVersionName("1.0/bad").isFailure)

        assertEquals(com.example.data.firebase.UpdateType.NORMAL, com.example.data.firebase.UpdateType.fromKey(null))
        assertEquals(com.example.data.firebase.UpdateType.IMPORTANT, com.example.data.firebase.UpdateType.fromKey("IMPORTANT"))
        assertEquals(com.example.data.firebase.UpdateType.CRITICAL, com.example.data.firebase.UpdateType.fromKey("critical"))

        val validUrl = "https://github.com/sayam/nexora/releases/download/v1.2.0/nexora-v1.2.0.apk"
        val newerActive = com.example.data.firebase.AppUpdateModel(
            versionName = "v1.2.0",
            versionCode = 2,
            downloadUrl = validUrl,
            isActive = true
        )
        assertEquals("v1.2.0", newerActive.formattedVersion)
        assertTrue(com.example.data.firebase.GithubReleaseUrlValidator.isNewerThanInstalled(newerActive, 1))
        assertFalse(com.example.data.firebase.GithubReleaseUrlValidator.isNewerThanInstalled(newerActive, 2))
        assertFalse(com.example.data.firebase.GithubReleaseUrlValidator.isNewerThanInstalled(newerActive.copy(isActive = false), 1))
        assertFalse(com.example.data.firebase.GithubReleaseUrlValidator.isNewerThanInstalled(newerActive.copy(downloadUrl = "https://evil.com/a.apk"), 1))
    }

    @Test
    fun notificationHelper_hashesFcmTokenDeterministically() {
        val hashA = com.example.data.notifications.NexoraNotificationHelper.hashToken("sample-fcm-token-1234567890")
        val hashB = com.example.data.notifications.NexoraNotificationHelper.hashToken("sample-fcm-token-1234567890")
        val hashC = com.example.data.notifications.NexoraNotificationHelper.hashToken("sample-fcm-token-0987654321")
        assertEquals(64, hashA.length)
        assertTrue(hashA.matches(Regex("^[0-9a-f]{64}$")))
        assertEquals(hashA, hashB)
        assertFalse(hashA == hashC)
    }
}
