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
}
