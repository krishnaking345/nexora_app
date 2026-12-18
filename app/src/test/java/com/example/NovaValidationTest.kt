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
}
