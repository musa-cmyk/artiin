package com.musacmyk.artiin.dokumen

import com.musacmyk.artiin.lang.Bahasa
import com.musacmyk.artiin.lang.DaftarBahasa
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.OutputStream
import java.net.URLDecoder
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * E-book: chapters are translated block by block (paragraphs, headings, list items, table cells)
 * in reading order. Pictures, chapters and the table of contents stay; bold or italic words inside
 * a paragraph become plain text.
 */
class DokumenEpub(override val nama: String, private val bytes: ByteArray) : DokumenTerjemah {
    override val jenis = Jenis.EPUB
    override val catatan = "Bab, gambar, dan daftar isi tetap. Huruf tebal/miring di tengah paragraf menjadi teks biasa."
    override val segmen: List<Segmen>
    private val bab: List<String>
    private val opf: String?

    init {
        val isi = bacaZip(bytes, "EPUB")
        opf = cariOpf(isi)
        bab = urutanBab(isi, opf)
        if (bab.isEmpty()) throw GalatDokumen("Isi buku EPUB ini tidak ditemukan.")
        val seg = ArrayList<Segmen>()
        for (n in bab) blokTeks(parseXml(isi.getValue(n))).forEach { (_, teks) -> seg += Segmen(seg.size, teks) }
        segmen = seg
    }

    override fun tulis(out: OutputStream, terjemahan: Map<Int, String>, ke: String, opsi: OpsiSimpan) {
        val isi = bacaZip(bytes, "EPUB")
        val rtl = Bahasa(ke, DaftarBahasa.nama(ke)).rtl
        val tegak = ke in setOf("ja", "zh", "ko")
        var id = 0
        for (n in bab) {
            val doc = parseXml(isi.getValue(n))
            for ((el, _) in blokTeks(doc)) {
                val hasil = terjemahan[id++] ?: continue
                val gambar = el.select("img, svg").filter { it.parents().none { p -> p !== el && p.tagName() == "svg" } }
                gambar.forEach { it.remove() }
                el.empty()
                el.appendText(hasil)
                gambar.forEach { el.appendChild(it) }
            }
            aturBahasa(doc, ke, rtl, tegak)
            isi[n] = doc.keBytes()
        }
        opf?.let { path ->
            isi[path]?.let { b ->
                val doc = parseXml(b)
                doc.getElementsByTag("dc:language").firstOrNull()?.text(ke)
                doc.getElementsByTag("spine").firstOrNull()?.attr("page-progression-direction", if (rtl) "rtl" else "ltr")
                isi[path] = doc.keBytes()
            }
        }
        ZipOutputStream(out).use { zip ->
            // EPUB readers require "mimetype" first and uncompressed.
            val mime = isi.remove("mimetype") ?: "application/epub+zip".toByteArray()
            zip.putNextEntry(ZipEntry("mimetype").apply {
                method = ZipEntry.STORED; size = mime.size.toLong(); compressedSize = mime.size.toLong()
                crc = CRC32().apply { update(mime) }.value
            })
            zip.write(mime)
            zip.closeEntry()
            for ((name, data) in isi) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
    }

    private fun aturBahasa(doc: Document, ke: String, rtl: Boolean, tegak: Boolean) {
        val html = doc.getElementsByTag("html").firstOrNull() ?: return
        html.attr("lang", ke).attr("xml:lang", ke)
        for (e in listOfNotNull(html, doc.getElementsByTag("body").firstOrNull())) {
            if (rtl) e.attr("dir", "rtl") else if (e.attr("dir") == "rtl") e.attr("dir", "ltr")
        }
        // Vertical Japanese/Chinese layout would set the translation sideways.
        if (!tegak) doc.getElementsByTag("head").firstOrNull()
            ?.appendElement("style")?.appendText("html,body{writing-mode:horizontal-tb !important;-epub-writing-mode:horizontal-tb !important;}")
    }

    companion object {
        private val BLOK = setOf(
            "p", "h1", "h2", "h3", "h4", "h5", "h6", "li", "dt", "dd", "blockquote", "td", "th",
            "caption", "figcaption", "div", "section", "article", "aside", "header", "footer",
        )

        /** Innermost blocks that hold text, in document order. */
        fun blokTeks(doc: Document): List<Pair<Element, String>> {
            val body = doc.getElementsByTag("body").firstOrNull() ?: return emptyList()
            val out = ArrayList<Pair<Element, String>>()
            // Returns whether e or anything inside it is a block; leaf blocks are collected in order.
            fun telusuri(e: Element): Boolean {
                var adaBlokDalam = false
                for (c in e.children()) if (telusuri(c)) adaBlokDalam = true
                val blok = e.tagName().substringAfter(':') in BLOK
                if (blok && !adaBlokDalam) e.text().takeIf { it.isNotBlank() }?.let { out += e to it }
                return blok || adaBlokDalam
            }
            telusuri(body)
            // Children are visited before their parent, but a leaf block has no block children, so
            // the collected order is already document order.
            return out
        }

        private fun cariOpf(isi: Map<String, ByteArray>): String? {
            val container = isi["META-INF/container.xml"]?.let(::parseXml)
            val path = container?.getElementsByTag("rootfile")?.firstOrNull()?.attr("full-path")?.takeIf { it.isNotBlank() }
            return path?.takeIf { it in isi } ?: isi.keys.firstOrNull { it.endsWith(".opf", true) }
        }

        private fun urutanBab(isi: Map<String, ByteArray>, opf: String?): List<String> {
            val html = { n: String -> n.endsWith(".xhtml", true) || n.endsWith(".html", true) || n.endsWith(".htm", true) }
            if (opf == null) return isi.keys.filter(html)
            val doc = isi[opf]?.let(::parseXml) ?: return isi.keys.filter(html)
            val dasar = opf.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
            val item = doc.getElementsByTag("item").associate { it.attr("id") to it }
            val urut = doc.getElementsByTag("itemref").mapNotNull { ref ->
                val entri = item[ref.attr("idref")] ?: return@mapNotNull null
                if (!entri.attr("media-type").contains("html")) return@mapNotNull null
                normal(dasar + URLDecoder.decode(entri.attr("href").substringBefore('#'), "UTF-8"))
            }.filter { it in isi }.distinct()
            return urut.ifEmpty { isi.keys.filter(html) }
        }

        /** "OEBPS/Text/../Images/a.xhtml" → "OEBPS/Images/a.xhtml". */
        private fun normal(path: String): String {
            val out = ArrayList<String>()
            for (p in path.split('/')) when (p) {
                "", "." -> Unit
                ".." -> if (out.isNotEmpty()) out.removeAt(out.lastIndex)
                else -> out += p
            }
            return out.joinToString("/")
        }
    }
}
