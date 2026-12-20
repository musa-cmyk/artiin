package com.musacmyk.artiin.dokumen

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Writes a simple, editable Word document: one paragraph per item, page breaks between groups. */
object DocxBaru {
    data class Paragraf(val teks: String, val asli: Boolean = false, val halamanBaru: Boolean = false)

    fun tulis(out: OutputStream, paragraf: List<Paragraf>, rtl: Boolean) {
        val body = StringBuilder()
        for (p in paragraf) {
            if (p.halamanBaru) body.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
            body.append("<w:p><w:pPr>").append(if (rtl && !p.asli) "<w:bidi/>" else "")
                .append("<w:spacing w:after=\"").append(if (p.asli) "40" else "160").append("\"/></w:pPr><w:r><w:rPr>")
                .append(if (p.asli) "<w:i/><w:color w:val=\"777777\"/><w:sz w:val=\"19\"/>" else "<w:sz w:val=\"22\"/>")
                .append(if (rtl && !p.asli) "<w:rtl/>" else "")
                .append("</w:rPr><w:t xml:space=\"preserve\">").append(esc(p.teks)).append("</w:t></w:r></w:p>")
        }
        val document = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>" + body +
            "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" " +
            "w:left=\"1134\" w:header=\"708\" w:footer=\"708\" w:gutter=\"0\"/></w:sectPr></w:body></w:document>"
        val types = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>" +
            "</Types>"
        val rels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>" +
            "</Relationships>"
        ZipOutputStream(out).use { zip ->
            for ((name, isi) in listOf("[Content_Types].xml" to types, "_rels/.rels" to rels, "word/document.xml" to document)) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(isi.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    /** XML-escapes text and drops control characters Word refuses. */
    private fun esc(s: String) = buildString {
        for (c in s) when {
            c == '&' -> append("&amp;")
            c == '<' -> append("&lt;")
            c == '>' -> append("&gt;")
            c == '"' -> append("&quot;")
            c < ' ' && c != '\t' -> append(' ')
            else -> append(c)
        }
    }
}
