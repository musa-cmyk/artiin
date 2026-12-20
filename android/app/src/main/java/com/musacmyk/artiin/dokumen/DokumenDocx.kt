package com.musacmyk.artiin.dokumen

import com.musacmyk.artiin.lang.Bahasa
import com.musacmyk.artiin.lang.DaftarBahasa
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Entities
import org.jsoup.parser.Parser
import java.io.ByteArrayInputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Reads every entry of a ZIP (DOCX/EPUB) into memory, keeping their order. */
internal fun bacaZip(bytes: ByteArray, jenis: String): LinkedHashMap<String, ByteArray> {
    val isi = LinkedHashMap<String, ByteArray>()
    try {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (!e.isDirectory) isi[e.name] = zip.readBytes()
            }
        }
    } catch (e: Exception) {
        throw GalatDokumen("File $jenis ini rusak atau tidak bisa dibaca.")
    }
    if (isi.isEmpty()) throw GalatDokumen("File $jenis ini kosong atau rusak.")
    return isi
}

internal fun parseXml(bytes: ByteArray): Document = Jsoup.parse(String(bytes, Charsets.UTF_8), "", Parser.xmlParser()).apply {
    outputSettings().prettyPrint(false).syntax(Document.OutputSettings.Syntax.xml)
        .escapeMode(Entities.EscapeMode.xhtml).charset(Charsets.UTF_8)
}

internal fun Document.keBytes(): ByteArray = outerHtml().toByteArray(Charsets.UTF_8)

/**
 * Word document, translated in place: each paragraph's text goes into its first text run, so
 * styles, tables, images, headers and footers stay as they were. Formatting that changed inside
 * a paragraph (one bold word, say) follows the first run.
 */
class DokumenDocx(override val nama: String, private val bytes: ByteArray) : DokumenTerjemah {
    override val jenis = Jenis.DOCX
    override val catatan = "Tata letak, tabel, dan gambar tetap. Format di tengah kalimat (misalnya satu kata tebal) " +
        "mengikuti awal paragrafnya."
    override val segmen: List<Segmen>
    private val bagian: List<String>

    init {
        val isi = bacaZip(bytes, "Word")
        if ("word/document.xml" !in isi) throw GalatDokumen("Ini bukan file Word (.docx) yang valid.")
        bagian = isi.keys.filter { n ->
            n == "word/document.xml" || n == "word/footnotes.xml" || n == "word/endnotes.xml" ||
                Regex("word/(header|footer)\\d*\\.xml").matches(n)
        }.sortedBy { if (it == "word/document.xml") 0 else 1 }
        val seg = ArrayList<Segmen>()
        for (n in bagian) {
            paragraf(parseXml(isi.getValue(n))).forEach { (_, teks) -> seg += Segmen(seg.size, teks) }
        }
        segmen = seg
    }

    override fun tulis(out: OutputStream, terjemahan: Map<Int, String>, ke: String, opsi: OpsiSimpan) {
        val isi = bacaZip(bytes, "Word")
        val rtl = Bahasa(ke, DaftarBahasa.nama(ke)).rtl
        var id = 0
        for (n in bagian) {
            val doc = parseXml(isi.getValue(n))
            for ((p, _) in paragraf(doc)) {
                val hasil = terjemahan[id++] ?: continue
                val runs = teksRun(p)
                runs.first().text(hasil).attr("xml:space", "preserve")
                runs.drop(1).forEach { it.text("") }
                aturArah(p, rtl)
            }
            isi[n] = doc.keBytes()
        }
        ZipOutputStream(out).use { zip ->
            for ((name, data) in isi) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
    }

    private fun paragraf(doc: Document): List<Pair<Element, String>> =
        doc.getElementsByTag("w:p").mapNotNull { p ->
            val runs = teksRun(p)
            val teks = runs.joinToString("") { it.wholeText() }
            if (runs.isEmpty() || teks.isBlank()) null else p to teks
        }

    /** The paragraph's own <w:t> runs, leaving out those of text boxes nested inside it. */
    private fun teksRun(p: Element): List<Element> = p.getElementsByTag("w:t").filter { t ->
        var e = t.parent()
        while (e != null && e.tagName() != "w:p") e = e.parent()
        e === p
    }

    /** Right-to-left paragraphs and runs for Arabic, Persian, Hebrew and Urdu; left-to-right otherwise. */
    private fun aturArah(p: Element, rtl: Boolean) {
        val pPr = anak(p, "w:pPr", buat = rtl) ?: return
        val bidi = pPr.children().firstOrNull { it.tagName() == "w:bidi" }
        if (rtl && bidi == null) sisip(pPr, "w:bidi", SETELAH_BIDI) else if (!rtl) bidi?.remove()
        for (r in p.getElementsByTag("w:r")) {
            if (r.children().none { it.tagName() == "w:t" }) continue
            val rPr = anak(r, "w:rPr", buat = rtl) ?: continue
            val flag = rPr.children().firstOrNull { it.tagName() == "w:rtl" }
            if (rtl && flag == null) sisip(rPr, "w:rtl", SETELAH_RTL) else if (!rtl) flag?.remove()
        }
    }

    /** Word checks child order, so the new element goes before the first sibling that must follow it. */
    private fun sisip(parent: Element, tag: String, setelah: Set<String>) {
        val next = parent.children().firstOrNull { it.tagName() in setelah }
        if (next == null) parent.appendElement(tag) else next.before(Element(tag))
    }

    /** The properties element, which Word requires to be the first child. */
    private fun anak(parent: Element, tag: String, buat: Boolean): Element? {
        parent.children().firstOrNull { it.tagName() == tag }?.let { return it }
        if (!buat) return null
        return parent.prependElement(tag)
    }

    companion object {
        private val SETELAH_BIDI = setOf(
            "w:adjustRightInd", "w:snapToGrid", "w:spacing", "w:ind", "w:contextualSpacing", "w:mirrorIndents",
            "w:suppressOverlap", "w:jc", "w:textDirection", "w:textAlignment", "w:textboxTightWrap", "w:outlineLvl",
            "w:divId", "w:cnfStyle", "w:rPr", "w:sectPr", "w:pPrChange",
        )
        private val SETELAH_RTL = setOf("w:cs", "w:em", "w:lang", "w:eastAsianLayout", "w:specVanish", "w:oMath", "w:rPrChange")
    }
}
