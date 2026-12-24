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

    @Test fun hurufKapitalKomikDirapikan() {
        val blok = listOf(listOf(BarisTeks(0, 0, 200, 30, "WHAT ARE YOU"), BarisTeks(0, 34, 200, 64, "DOING? I AM HERE")))
        assertEquals("What are you doing? I am here", SusunTeks.susun(blok, Aksara.LATIN).single().asli)
    }
}
