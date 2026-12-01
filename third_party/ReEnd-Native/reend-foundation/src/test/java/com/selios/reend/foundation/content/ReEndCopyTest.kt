package com.selios.reend.foundation.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ReEndCopyTest {

    @Test
    fun `language resolves tags and legacy indonesian code`() {
        assertEquals(ReEndLanguage.English, ReEndLanguage.fromTag("en"))
        assertEquals(ReEndLanguage.English, ReEndLanguage.fromTag("en-GB"))
        assertEquals(ReEndLanguage.English, ReEndLanguage.fromTag(null))
        assertEquals(ReEndLanguage.English, ReEndLanguage.fromTag("fr-FR"))
        assertEquals(ReEndLanguage.Indonesian, ReEndLanguage.fromTag("id"))
        assertEquals(ReEndLanguage.Indonesian, ReEndLanguage.fromTag("id-ID"))
        assertEquals(ReEndLanguage.Indonesian, ReEndLanguage.fromTag("in-ID"))
        assertEquals(ReEndLanguage.Indonesian, ReEndLanguage.fromLocale(Locale.forLanguageTag("id-ID")))
    }

    @Test
    fun `copy factory returns the matching catalog`() {
        assertSame(ReEndCopyEn, ReEndCopy.English)
        assertSame(ReEndCopyId, ReEndCopy.Indonesian)
        assertSame(ReEndCopyEn, ReEndCopy.of(ReEndLanguage.English))
        assertSame(ReEndCopyId, ReEndCopy.of(ReEndLanguage.Indonesian))
        assertSame(ReEndCopyEn, ReEndCopy.of("en-US"))
        assertSame(ReEndCopyId, ReEndCopy.of("id-ID"))
    }

    @Test
    fun `action labels follow the canonical microcopy`() {
        val en = ReEndCopyEn.actions
        assertEquals("SUBMIT REPORT", en.submitReport)
        assertEquals("SAVE CHANGES", en.saveChanges)
        assertEquals("DELETE ITEM", en.deleteItem)
        assertEquals("DELETE RECORD", en.deleteRecord)
        assertEquals("GO BACK", en.goBack)
        assertEquals("VIEW DETAILS", en.viewDetails)
        assertEquals("CREATE PROJECT", en.createProject)
        assertEquals("DEPLOY PACKAGE", en.deployPackage)
        assertEquals("↗ GITHUB", en.externalLink)

        val id = ReEndCopyId.actions
        assertEquals("KIRIM LAPORAN", id.submitReport)
        assertEquals("SIMPAN PERUBAHAN", id.saveChanges)
        assertEquals("HAPUS ITEM", id.deleteItem)
        assertEquals("HAPUS REKAMAN", id.deleteRecord)
        assertEquals("KEMBALI", id.goBack)
        assertEquals("LIHAT DETAIL", id.viewDetails)
        assertEquals("BUAT PROYEK", id.createProject)
        assertEquals("DEPLOY PAKET", id.deployPackage)
        assertEquals("↗ GITHUB", id.externalLink)
    }

    @Test
    fun `navigation keeps the canonical four items in both locales`() {
        assertEquals(listOf("HOME", "DOCS", "BLOG", "ABOUT"), ReEndCopyEn.navigation.items)
        assertEquals(listOf("HOME", "DOCS", "BLOG", "ABOUT"), ReEndCopyId.navigation.items)
        assertEquals("KOMPONEN", ReEndCopyId.navigation.components)
        assertEquals("POLA", ReEndCopyId.navigation.patterns)
    }

    @Test
    fun `error templates interpolate field and values`() {
        assertEquals("EMAIL is required.", ReEndCopyEn.errors.required("EMAIL"))
        assertEquals("EMAIL wajib diisi.", ReEndCopyId.errors.required("EMAIL"))

        assertEquals(
            "Too many requests. Try again in 30 seconds.",
            ReEndCopyEn.errors.rateLimited(30),
        )
        assertEquals(
            "Terlalu banyak permintaan. Coba lagi dalam 30 detik.",
            ReEndCopyId.errors.rateLimited(30),
        )
        assertEquals(
            "File exceeds the 12.4 MB limit. Compress or choose a smaller file.",
            ReEndCopyEn.errors.fileTooLarge("12.4"),
        )
    }

    @Test
    fun `placeholders match the ten canonical fields`() {
        val en = ReEndCopyEn.placeholders
        assertEquals(10, en.fields.size)
        assertEquals("EMAIL", en.email.label)
        assertEquals("endministrator@endfield.icu", en.email.placeholder)
        assertEquals("••••••••", en.password.placeholder)
        assertEquals("Search documentation...", en.search.placeholder)
        assertEquals("YYYY.MM.DD", en.date.placeholder)
        assertEquals("Add tag...", en.tags.placeholder)

        val id = ReEndCopyId.placeholders
        assertEquals(10, id.fields.size)
        assertEquals("NAMA PENGGUNA", id.username.label)
        assertEquals("Cari dokumentasi...", id.search.placeholder)
        assertEquals("Tambah tag...", id.tags.placeholder)
    }

    @Test
    fun `voice constants are canonical`() {
        val en = ReEndCopyEn.voice
        assertEquals("SYSTEMATIZE YOUR WORKFLOW.", en.hero)
        assertEquals("Connection lost. Check your network.", en.error)
        assertEquals("Operation complete.", en.success)
        assertEquals("Maintenance scheduled. Save your work.", en.warning)
        assertEquals("INITIALIZE DEPLOYMENT", en.cta)
        assertEquals("\"Endministrator\"", en.userLabel)
        assertEquals("Endministrator", en.user)
        assertEquals("\"Endfield System\" / \"EF-SYS\"", en.systemLabel)
        assertEquals("\"Deploy\", \"Execute\", \"Initialize\", \"Scan\"", en.operationsLabel)

        val id = ReEndCopyId.voice
        assertEquals("Operasi selesai.", id.success)
        assertEquals("Pemeliharaan dijadwalkan. Simpan pekerjaan Anda.", id.warning)
        // Los términos de marca no se traducen.
        assertEquals("INITIALIZE DEPLOYMENT", id.cta)
        assertEquals(en.operations, id.operations)
    }

    @Test
    fun `relative units singularize and localize`() {
        assertEquals("just now", ReEndCopyEn.relative.justNow)
        assertEquals("1 minute ago", ReEndCopyEn.relative.minutes(1))
        assertEquals("3 hours ago", ReEndCopyEn.relative.hours(3))
        assertEquals("1 day ago", ReEndCopyEn.relative.days(1))

        assertEquals("baru saja", ReEndCopyId.relative.justNow)
        assertEquals("3 jam yang lalu", ReEndCopyId.relative.hours(3))
        assertEquals("1 menit yang lalu", ReEndCopyId.relative.minutes(1))
    }

    @Test
    fun `both catalogs share the same shape and have no blank strings`() {
        val en = ReEndCopyEn.placeholders.fields
        val id = ReEndCopyId.placeholders.fields
        assertEquals(en.size, id.size)
        assertTrue(en.zip(id).all { (left, right) -> left.label.isNotBlank() && right.label.isNotBlank() })
        assertTrue(ReEndCopyEn.navigation.items.size == ReEndCopyId.navigation.items.size)
        assertFalse(ReEndCopyEn.errors.serverError.isBlank())
        assertFalse(ReEndCopyId.errors.serverError.isBlank())
    }
}
