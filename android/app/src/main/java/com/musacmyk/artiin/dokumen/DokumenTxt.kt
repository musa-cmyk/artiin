package com.musacmyk.artiin.dokumen

import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Plain text. When the file separates paragraphs with blank lines (most books), consecutive lines
 * are one paragraph; otherwise every line is its own paragraph. Line breaks are kept as they were.
 */
class DokumenTxt(override val nama: String, bytes: ByteArray) : DokumenTerjemah {
    override val jenis = Jenis.TXT
    override val bisaDwibahasa = true
    override val catatan: String? = null

    /** Each block is either a paragraph (segment id) or a run of blank lines. */
    private sealed interface Blok
    private data class Paragraf(val id: Int) : Blok
    private data class Kosong(val teks: String) : Blok

    private val blok = ArrayList<Blok>()
    override val segmen: List<Segmen>

    init {
        val teks = dekode(bytes).removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val baris = teks.split('\n')
        val pakaiBarisKosong = baris.count { it.isBlank() } >= maxOf(2, baris.size / 20)
        val seg = ArrayList<Segmen>()
        val buf = ArrayList<String>()
        fun tutupParagraf() {
            if (buf.isEmpty()) return
            seg += Segmen(seg.size, buf.joinToString(" ") { it.trim() })
            blok += Paragraf(seg.size - 1)
            buf.clear()
        }
        for (b in baris) {
            if (b.isBlank()) {
                tutupParagraf()
                blok += Kosong(b)
            } else if (pakaiBarisKosong) buf += b
            else { buf += b; tutupParagraf() }
        }
        tutupParagraf()
        segmen = seg
    }

    override fun tulis(out: OutputStream, terjemahan: Map<Int, String>, ke: String, opsi: OpsiSimpan) {
        val sb = StringBuilder()
        blok.forEachIndexed { i, b ->
            when (b) {
                is Kosong -> sb.append(b.teks)
                is Paragraf -> {
                    val asli = segmen[b.id].asli
                    val hasil = terjemahan[b.id] ?: asli
                    if (opsi.dwibahasa) sb.append(asli).append('\n')
                    sb.append(hasil)
                }
            }
            if (i < blok.lastIndex) sb.append('\n')
        }
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    companion object {
        fun dekode(bytes: ByteArray): String {
            if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) return String(bytes, Charsets.UTF_16LE).drop(1)
            if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) return String(bytes, Charsets.UTF_16BE).drop(1)
            return try {
                Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
            } catch (e: CharacterCodingException) {
                String(bytes, Charset.forName("windows-1252"))
            }
        }
    }
}
