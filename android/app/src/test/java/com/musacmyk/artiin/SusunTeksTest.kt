package com.musacmyk.artiin

import com.musacmyk.artiin.komik.Aksara
import com.musacmyk.artiin.komik.BarisTeks
import com.musacmyk.artiin.komik.SusunTeks
import org.junit.Assert.assertEquals
import org.junit.Test

class SusunTeksTest {
    @Test fun aksaraDikenaliDariBacaan() {
        val jepang = "今日はとても良い天気ですね"
        assertEquals(Aksara.JEPANG, SusunTeks.pilihAksara(mapOf(Aksara.LATIN to "SBSTO RUVXs", Aksara.JEPANG to jepang, Aksara.MANDARIN to "今日良天气")))
        assertEquals(Aksara.MANDARIN, SusunTeks.pilihAksara(mapOf(Aksara.LATIN to "XF", Aksara.JEPANG to "今天天氣很好", Aksara.MANDARIN to "今天天气很好")))
        assertEquals(Aksara.KOREA, SusunTeks.pilihAksara(mapOf(Aksara.LATIN to "OLE", Aksara.KOREA to "오늘은 날씨가 좋아요", Aksara.JEPANG to "이")))
        assertEquals(Aksara.LATIN, SusunTeks.pilihAksara(mapOf(Aksara.LATIN to "The weather is nice today", Aksara.JEPANG to "The weather is nice todayー")))
        assertEquals(Aksara.LATIN, SusunTeks.pilihAksara(emptyMap()))
    }

    @Test fun kolomTegakDibacaDariKanan() {
        val blok = listOf(listOf(BarisTeks(100, 50, 130, 250, "元気ですか")), listOf(BarisTeks(140, 50, 170, 250, "こんにちは")))
        val k = SusunTeks.susun(blok, Aksara.JEPANG)
        assertEquals(1, k.size)
        assertEquals("こんにちは元気ですか", k[0].asli)
        assertEquals(30f, k[0].tinggiBaris, 0.1f)
    }

    @Test fun balonTerpisahTidakDigabungDanUrutanMangaDariKanan() {
        val blok = listOf(listOf(BarisTeks(10, 100, 200, 130, "ひだりです")), listOf(BarisTeks(600, 100, 800, 130, "みぎですよ")))
        assertEquals(listOf("みぎですよ", "ひだりです"), SusunTeks.susun(blok, Aksara.JEPANG).map { it.asli })
    }

    @Test fun teksLatinDiSekitarArtikelJepangDibiarkan() {
        val blok = listOf(listOf(BarisTeks(0, 0, 200, 30, "Telkomsel 4G")), listOf(BarisTeks(0, 300, 400, 330, "日本語の記事")))
        assertEquals(listOf("日本語の記事"), SusunTeks.susun(blok, Aksara.JEPANG).map { it.asli })
    }

    @Test fun paragrafBerjarakLebarTetapSatu() {
        // Line height 30, 32 between the lines: "落ちて" must not be torn apart.
        val blok = listOf(listOf(BarisTeks(60, 100, 960, 130, "雲が冷えると、雨が降ります。雨は山に落")), listOf(BarisTeks(62, 162, 480, 192, "ちて、川になります。")))
        assertEquals(listOf("雲が冷えると、雨が降ります。雨は山に落ちて、川になります。"), SusunTeks.susun(blok, Aksara.JEPANG).map { it.asli })
    }

    /** Boxes measured in the emulator: line heights differ by the letters in them, and the right edge is ragged. */
    @Test fun paragrafLatinBertepiTidakRataTetapSatu() {
        val a = listOf(BarisTeks(60, 758, 964, 810, "When the clouds grow cold it starts"), BarisTeks(58, 858, 754, 902, "to rain. The rain falls on the"))
        val b = listOf(BarisTeks(62, 960, 874, 1002, "mountains and becomes a river."))
        assertEquals(1, SusunTeks.susun(listOf(a, b), Aksara.LATIN).size)
        val f = listOf(BarisTeks(60, 610, 1010, 648, "When the clouds grow cold it starts to rain. The"), BarisTeks(62, 684, 916, 718, "rain falls on the mountains and becomes a"))
        val g = listOf(BarisTeks(60, 758, 151, 794, "river."))
        assertEquals(1, SusunTeks.susun(listOf(f, g), Aksara.LATIN).size)
        val c = listOf(BarisTeks(60, 380, 890, 416, "The sun warms the sea and the water"))
        val d = listOf(BarisTeks(60, 472, 1002, 518, "slowly rises into the sky, where it turns into"), BarisTeks(60, 566, 316, 604, "soft clouds."))
        val e = listOf(BarisTeks(60, 680, 1002, 726, "When the clouds grow cold it starts to rain."))
        assertEquals(2, SusunTeks.susun(listOf(c, d, e), Aksara.LATIN).size)
    }

    @Test fun judulDanDaftarTidakDigabung() {
        // The next word would have fitted on the first line, so these are separate items
        val daftar = listOf(listOf(BarisTeks(60, 100, 560, 140, "Class meeting on Monday")), listOf(BarisTeks(60, 180, 960, 220, "Please bring the report and the list of names")))
        assertEquals(2, SusunTeks.susun(daftar, Aksara.LATIN).size)
        val judul = listOf(listOf(BarisTeks(60, 100, 940, 172, "The Journey of Water")), listOf(BarisTeks(60, 210, 960, 250, "The sun warms the sea and the water slowly")))
        assertEquals(2, SusunTeks.susun(judul, Aksara.LATIN).size)
    }

    @Test fun paragrafBerbedaDanMenuTidakDigabung() {
        val paragraf = listOf(listOf(BarisTeks(60, 100, 960, 130, "The first paragraph ends right here.")), listOf(BarisTeks(60, 162, 900, 192, "Another one starts below it")))
        assertEquals(2, SusunTeks.susun(paragraf, Aksara.LATIN).size)
        val menu = listOf(listOf(BarisTeks(60, 100, 230, 130, "Notifications")), listOf(BarisTeks(60, 162, 200, 192, "Privacy")))
        assertEquals(2, SusunTeks.susun(menu, Aksara.LATIN).size)
    }

    @Test fun hurufKapitalKomikDirapikan() {
        val blok = listOf(listOf(BarisTeks(0, 0, 200, 30, "WHAT ARE YOU"), BarisTeks(0, 34, 200, 64, "DOING? I AM HERE")))
        assertEquals("What are you doing? I am here", SusunTeks.susun(blok, Aksara.LATIN).single().asli)
    }
}
