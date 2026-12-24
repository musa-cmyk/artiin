package com.musacmyk.artiin

import com.musacmyk.artiin.dokumen.DocxBaru
import com.musacmyk.artiin.dokumen.DokumenDocx
import com.musacmyk.artiin.dokumen.DokumenEpub
import com.musacmyk.artiin.dokumen.DokumenTxt
import com.musacmyk.artiin.dokumen.OpsiSimpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class DokumenTest {
    private fun zip(vararg isi: Pair<String, String>) = ByteArrayOutputStream().also { o ->
        ZipOutputStream(o).use { z -> isi.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
    }.toByteArray()

    private fun ambil(b: ByteArray, nama: String): String = ZipInputStream(ByteArrayInputStream(b)).use { z ->
        generateSequence { z.nextEntry }.first { it.name == nama }
        String(z.readBytes())
    }

    @Test fun txtMenjagaParagraf() {
        val d = DokumenTxt("a.txt", "Satu baris\nlanjutan.\n\nDua.\n\nTiga.".toByteArray())
        assertEquals(listOf("Satu baris lanjutan.", "Dua.", "Tiga."), d.segmen.map { it.asli })
        val o = ByteArrayOutputStream()
        d.tulis(o, mapOf(0 to "One.", 1 to "Two."), "en", OpsiSimpan())
        assertEquals("One.\n\nTwo.\n\nTiga.", o.toString("UTF-8"))
    }

    @Test fun docxDiterjemahkanDiTempat() {
        val asli = ByteArrayOutputStream().also { DocxBaru.tulis(it, listOf(DocxBaru.Paragraf("Halo & apa"), DocxBaru.Paragraf("Kabar")), rtl = false) }.toByteArray()
        val d = DokumenDocx("a.docx", asli)
        assertEquals(listOf("Halo & apa", "Kabar"), d.segmen.map { it.asli })
        val o = ByteArrayOutputStream()
        d.tulis(o, mapOf(0 to "مرحبا <b>", 1 to "خبر"), "ar", OpsiSimpan())
        assertEquals(listOf("مرحبا <b>", "خبر"), DokumenDocx("b.docx", o.toByteArray()).segmen.map { it.asli })
        val xml = ambil(o.toByteArray(), "word/document.xml")
        assertTrue(xml, xml.contains("<w:bidi") && xml.contains("<w:rtl") && xml.startsWith("<?xml"))
        // Word requires w:bidi before w:spacing.
        assertTrue(xml.indexOf("<w:bidi") < xml.indexOf("<w:spacing"))
    }

    @Test fun epubMenjagaBabDanMimetype() {
        val asli = zip(
            "mimetype" to "application/epub+zip",
            "META-INF/container.xml" to "<container><rootfiles><rootfile full-path=\"O/c.opf\"/></rootfiles></container>",
            "O/c.opf" to "<package xmlns:dc=\"x\"><metadata><dc:language>en</dc:language></metadata><manifest>" +
                "<item id=\"a\" href=\"1.xhtml\" media-type=\"application/xhtml+xml\"/></manifest><spine><itemref idref=\"a\"/></spine></package>",
            "O/1.xhtml" to "<html><head><title>t</title></head><body><h1>Title</h1><div><p>Hello <b>world</b></p><img src=\"x.png\"/></div></body></html>",
        )
        val d = DokumenEpub("a.epub", asli)
        assertEquals(listOf("Title", "Hello world"), d.segmen.map { it.asli })
        val o = ByteArrayOutputStream()
        d.tulis(o, mapOf(0 to "Judul", 1 to "Halo dunia"), "id", OpsiSimpan())
        val bab = ambil(o.toByteArray(), "O/1.xhtml")
        assertTrue(bab, bab.contains("<p>Halo dunia</p>") && bab.contains("x.png"))
        assertTrue(ambil(o.toByteArray(), "O/c.opf").contains("<dc:language>id</dc:language>"))
        assertEquals("mimetype", ZipInputStream(ByteArrayInputStream(o.toByteArray())).use { it.nextEntry.name })
    }
}
