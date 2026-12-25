package com.musacmyk.artiin.komik

/** A line of text as the reader found it, in page pixels. */
data class BarisTeks(val kiri: Int, val atas: Int, val kanan: Int, val bawah: Int, val teks: String) {
    val lebar get() = kanan - kiri
    val tinggi get() = bawah - atas
    /** Taller than wide with several characters: vertical writing (manga). */
    val tegak get() = teks.trim().length >= 2 && tinggi > lebar * 1.6f
}

enum class Aksara(val label: String) { LATIN("Latin"), MANDARIN("Mandarin"), JEPANG("Jepang"), KOREA("Korea"), DEVANAGARI("Devanagari") }

/** Pure text logic for pictures (no Android classes), so it can be unit-tested. */
object SusunTeks {
    private fun kana(c: Char) = c in '\u3041'..'\u309F' || c in '\u30A1'..'\u30FA'
    private fun han(c: Char) = c in '\u4E00'..'\u9FFF' || c in '\u3400'..'\u4DBF' || c == '々'
    private fun hangul(c: Char) = c in '\uAC00'..'\uD7A3' || c in '\u1100'..'\u11FF'
    private fun devanagari(c: Char) = c in '\u0900'..'\u097F'

    /** Does [c] belong to the script [a]? */
    fun milik(c: Char, a: Aksara): Boolean = when (a) {
        Aksara.JEPANG -> kana(c) || han(c)
        Aksara.MANDARIN -> han(c)
        Aksara.KOREA -> hangul(c)
        Aksara.DEVANAGARI -> devanagari(c)
        Aksara.LATIN -> c.isLetter() && !kana(c) && !han(c) && !hangul(c) && !devanagari(c)
    }

    /**
     * Which script a page is written in, given what each reader made of it. Every reader also
     * produces some junk on foreign scripts, so each is scored only on its own characters; one
     * Asian character carries about as much text as 2–3 Latin letters.
     */
    fun pilihAksara(bacaan: Map<Aksara, String>): Aksara {
        val jp = bacaan[Aksara.JEPANG].orEmpty()
        val jmlKana = jp.count(::kana)
        val jmlJepang = jp.count { milik(it, Aksara.JEPANG) }
        val skor = HashMap<Aksara, Float>()
        skor[Aksara.LATIN] = bacaan[Aksara.LATIN].orEmpty().count { milik(it, Aksara.LATIN) }.toFloat()
        // Real Japanese always has a fair share of kana; Chinese text has none.
        if (jmlKana >= 2 && jmlKana >= jmlJepang * 0.12f) skor[Aksara.JEPANG] = jmlJepang * 2.5f
        else skor[Aksara.MANDARIN] = bacaan[Aksara.MANDARIN].orEmpty().count(::han) * 2.5f
        skor[Aksara.KOREA] = bacaan[Aksara.KOREA].orEmpty().count(::hangul) * 2.5f
        skor[Aksara.DEVANAGARI] = bacaan[Aksara.DEVANAGARI].orEmpty().count(::devanagari) * 1.2f
        return skor.maxByOrNull { it.value }?.takeIf { it.value > 0f }?.key ?: Aksara.LATIN
    }

    /** The language a script stands for by itself; null for Latin and Devanagari (several languages). */
    fun bahasa(a: Aksara): String? = when (a) {
        Aksara.JEPANG -> "ja"
        Aksara.MANDARIN -> "zh"
        Aksara.KOREA -> "ko"
        else -> null
    }

    private val AKHIR_KALIMAT = setOf('.', '!', '?', ':', '。', '．', '！', '？', '：', '…')

    private class Kelompok(val baris: MutableList<BarisTeks>) {
        var kiri = baris.minOf { it.kiri }; var atas = baris.minOf { it.atas }
        var kanan = baris.maxOf { it.kanan }; var bawah = baris.maxOf { it.bawah }
        val tegak = baris.sumOf { if (it.tegak) it.teks.length else -it.teks.length } > 0
        /** Size of one character row: line height, or column width for vertical text. */
        val ukuran get() = baris.map { if (tegak) it.lebar else it.tinggi }.average().toFloat().coerceAtLeast(8f)

        fun serap(o: Kelompok) {
            baris += o.baris
            kiri = minOf(kiri, o.kiri); atas = minOf(atas, o.atas); kanan = maxOf(kanan, o.kanan); bawah = maxOf(bawah, o.bawah)
        }

        fun satuBalon(o: Kelompok): Boolean {
            if (tegak != o.tegak) return false
            val kecil = minOf(ukuran, o.ukuran)
            if (maxOf(ukuran, o.ukuran) > kecil * 1.7f) return false // heading next to body text
            val sela = if (tegak) maxOf(kiri, o.kiri) - minOf(kanan, o.kanan) else maxOf(atas, o.atas) - minOf(bawah, o.bawah)
            val tumpang = if (tegak) minOf(bawah, o.bawah) - maxOf(atas, o.atas) else minOf(kanan, o.kanan) - maxOf(kiri, o.kiri)
            val pendek = (if (tegak) minOf(bawah - atas, o.bawah - o.atas) else minOf(kanan - kiri, o.kanan - o.kiri)).coerceAtLeast(1)
            if (tumpang <= pendek * 0.3f) return false
            return sela <= kecil * 0.8f || satuParagraf(o)
        }

        /**
         * Lines of one paragraph with wide spacing (articles). The gap between two lines says little, since
         * "are now" is much lower than "The high", so this looks at the distance between their middles, and at
         * the text: the upper part stops mid-sentence, exactly where the next word no longer fitted. Menus,
         * lists, and separate paragraphs don't do that.
         */
        private fun satuParagraf(o: Kelompok): Boolean {
            if (tegak) return false
            val a = if (atas <= o.atas) this else o
            val b = if (a === this) o else this
            val besar = maxOf(a.ukuran, b.ukuran)
            if (besar > minOf(a.ukuran, b.ukuran) * 1.45f || kotlin.math.abs(a.kiri - b.kiri) > besar) return false
            val akhir = a.baris.maxByOrNull { it.bawah } ?: return false
            val awal = b.baris.minByOrNull { it.atas } ?: return false
            val jarak = (awal.atas + awal.bawah - akhir.atas - akhir.bawah) / 2f
            if (jarak <= 0 || jarak > besar * 2.4f || akhir.lebar < besar * 8) return false
            if (akhir.teks.trim().trimEnd('"', '”', '\'', '’', '」', '』', ')', '）').lastOrNull() in AKHIR_KALIMAT) return false
            // Asian scripts can break after any character, so there the next "word" is one character.
            val teks = awal.teks.trim()
            val kata = teks.substringBefore(' ').let { if (it.any { c -> kana(c) || han(c) }) it.take(1) else it }
            // The word and the space before it; letters differ in width, so allow half a letter height
            val lebarKata = awal.lebar * (kata.length + 1f) / maxOf(teks.length, 1)
            return akhir.kanan + lebarKata + besar * 0.5f >= maxOf(a.kanan, b.kanan)
        }
    }

    /** Merges pieces of one bubble that the reader split, drops noise, and orders them for reading. */
    fun susun(blok: List<List<BarisTeks>>, aksara: Aksara): List<Kotak> {
        val list = blok.filter { it.isNotEmpty() }.map { Kelompok(it.toMutableList()) }.toMutableList()
        var berubah = true
        while (berubah) {
            berubah = false
            cari@ for (i in list.indices) for (j in i + 1 until list.size) if (list[i].satuBalon(list[j])) {
                list[i].serap(list.removeAt(j))
                berubah = true
                break@cari
            }
        }
        val cjk = aksara == Aksara.JEPANG || aksara == Aksara.MANDARIN
        val kananKeKiri = aksara == Aksara.JEPANG
        return list.mapNotNull { k ->
            val urut = if (k.tegak) k.baris.sortedByDescending { it.kanan } else k.baris.sortedBy { it.atas }
            val teks = gabungBaris(urut.map { it.teks }, cjk)
            // Leave other scripts alone (menu labels, page numbers around an article, sound effects).
            val cukup = if (aksara == Aksara.LATIN) 2 else 1
            if (teks.count { milik(it, aksara) } < cukup || teks.count { it.isLetter() } < 2) null else k to teks
        }.sortedWith(compareBy<Pair<Kelompok, String>> { it.first.atas / 60 }
            .thenBy { if (kananKeKiri) -it.first.kanan else it.first.kiri })
            .mapIndexed { i, (k, teks) ->
                Kotak(i + 1, k.kiri.toFloat(), k.atas.toFloat(), k.kanan.toFloat(), k.bawah.toFloat(), teks, tinggiBaris = k.ukuran)
            }
    }

    private fun gabungBaris(baris: List<String>, cjk: Boolean): String {
        val sb = StringBuilder()
        for (l in baris.map { it.trim() }.filter { it.isNotEmpty() }) {
            if (sb.isNotEmpty()) {
                if (sb.last() == '-' && l.first().isLetter()) sb.setLength(sb.length - 1) else if (!cjk) sb.append(' ')
            }
            sb.append(l)
        }
        return rapikanKapital(sb.toString())
    }

    /** Comics often use ALL CAPS, which translates badly: turn it into normal sentence case. */
    private fun rapikanKapital(t: String): String {
        val huruf = t.filter { it.isLetter() }
        if (huruf.length < 4 || huruf.count { it.isUpperCase() } < huruf.length * 0.8) return t
        val sb = StringBuilder(t.lowercase())
        var awal = true
        for (i in sb.indices) {
            val c = sb[i]
            if (awal && c.isLetter()) { sb.setCharAt(i, c.uppercaseChar()); awal = false }
            if (c in ".!?") awal = true
        }
        return Regex("(?<![\\p{L}])i(?=[\\s'’,.!?]|$)").replace(sb.toString(), "I")
    }
}
