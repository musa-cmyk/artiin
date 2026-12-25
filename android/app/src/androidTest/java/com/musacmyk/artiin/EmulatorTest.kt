package com.musacmyk.artiin

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.musacmyk.artiin.komik.KerjaKomik
import com.musacmyk.artiin.komik.Kotak
import com.musacmyk.artiin.komik.Aksara
import com.musacmyk.artiin.komik.Ocr
import com.musacmyk.artiin.komik.SusunTeks
import com.musacmyk.artiin.komik.PenataTeks
import com.musacmyk.artiin.komik.RiwayatKomik
import com.musacmyk.artiin.lang.PaketBahasa
import com.musacmyk.artiin.layar.LayananLayar
import com.musacmyk.artiin.uji.UjiActivity
import com.musacmyk.artiin.web.WebKerja
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class EmulatorTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val hp = UiDevice.getInstance(instr)

    @Before fun siap() {
        hp.executeShellCommand("mkdir -p /sdcard/Download/uji")
        ctx.getSharedPreferences("artiin", Context.MODE_PRIVATE).edit().remove("dari").putString("ke", "id").commit()
    }

    @After fun beres() {
        ctx.stopService(Intent(ctx, LayananLayar::class.java))
        hp.pressHome()
    }

    private fun potret(nama: String) = hp.executeShellCommand("screencap -p /sdcard/Download/uji/$nama.png")

    private fun simpanGambar(b: Bitmap, nama: String) {
        val f = File(ctx.getExternalFilesDir(null), "$nama.png").apply { outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        hp.executeShellCommand("cp ${f.path} /sdcard/Download/uji/$nama.png")
    }

    private fun paket(vararg kode: String) = runBlocking {
        PaketBahasa.muatUlang()
        withTimeout(30_000) { PaketBahasa.state.first { it.dimuat } }
        kode.forEach { PaketBahasa.unduh(it, wifiSaja = false) }
        withTimeout(240_000) { PaketBahasa.state.first { s -> kode.all { it in s.terpasang } || s.gagal.isNotEmpty() } }
        assertTrue("paket gagal: ${PaketBahasa.state.value.gagal}", kode.all { PaketBahasa.terpasang(it) })
    }

    private fun gambarTeks(vararg baris: String, ukuran: Float = 44f): Bitmap {
        val b = Bitmap.createBitmap(1080, 160 + baris.size * 90, Bitmap.Config.ARGB_8888)
        val c = Canvas(b).apply { drawColor(Color.WHITE) }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = ukuran; color = Color.BLACK }
        baris.forEachIndexed { i, t -> c.drawText(t, 60f, 120f + i * 90f, p) }
        return b
    }

    /** A manga-like bubble with columns from right to left. */
    private fun gambarTegak(vararg kolom: String): Bitmap {
        val b = Bitmap.createBitmap(1000, 900, Bitmap.Config.ARGB_8888)
        val c = Canvas(b).apply { drawColor(Color.rgb(190, 190, 190)) }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        c.drawOval(250f, 80f, 750f, 820f, p)
        p.color = Color.BLACK; p.textSize = 56f; p.typeface = Typeface.DEFAULT_BOLD
        kolom.forEachIndexed { k, t -> t.forEachIndexed { i, h -> c.drawText(h.toString(), 560f - k * 78f, 250f + i * 62f, p) } }
        return b
    }

    @Test fun a_deteksiOtomatisMembacaSemuaAksara() = runBlocking {
        val jepang = Ocr.baca(gambarTeks("今日はとても良い天気ですね。", "公園で友達と遊びました。"), null)
        assertEquals("ja", jepang.bahasa)
        assertTrue(jepang.toString(), jepang.kotak.joinToString("") { it.asli }.contains("天気"))
        val korea = Ocr.baca(gambarTeks("오늘은 날씨가 정말 좋아요.", "친구와 공원에서 놀았어요."), null)
        assertEquals("ko", korea.bahasa)
        val mandarin = Ocr.baca(gambarTeks("今天的天气非常好。", "我和朋友们在公园里玩。"), null)
        assertEquals("zh", mandarin.bahasa)
        val inggris = Ocr.baca(gambarTeks("The weather is very nice today.", "I played with my friends."), null)
        assertNull(inggris.bahasa)
        assertTrue(inggris.toString(), inggris.kotak.joinToString(" ") { it.asli }.contains("weather"))
    }

    /** An article page: a title and paragraphs, in the given text size and line spacing. */
    private fun gambarArtikel(judul: String, paragraf: List<String>, ukuran: Float, jarak: Float): Bitmap {
        val b = Bitmap.createBitmap(1080, 2000, Bitmap.Config.ARGB_8888)
        val c = Canvas(b).apply { drawColor(Color.WHITE); translate(58f, 80f) }
        fun tulis(t: String, u: Float, j: Float, tebal: Boolean) {
            val p = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = u; color = Color.rgb(22, 24, 29); if (tebal) typeface = Typeface.DEFAULT_BOLD }
            val l = android.text.StaticLayout.Builder.obtain(t, 0, t.length, p, 960).setIncludePad(false)
                .setLineSpacing(u * j - p.fontSpacing, 1f).build()
            l.draw(c); c.translate(0f, l.height + u * 1.15f)
        }
        tulis(judul, ukuran * 1.6f, 1.3f, true)
        paragraf.forEach { tulis(it, ukuran, jarak, false) }
        return b
    }

    @Test fun a_paragrafTetapUtuhPadaBanyakUkuran() = runBlocking {
        val jp = listOf("太陽が海を温めます。水は空に上がって、雲になります。", "雲が冷えると、雨が降ります。雨は山に落ちて、川になります。", "川の水は海に戻ります。そして、水の旅がまた始まります。")
        val en = listOf("The sun warms the sea and the water slowly rises into the sky, where it turns into soft clouds.", "When the clouds grow cold it starts to rain. The rain falls on the mountains and becomes a river.")
        val salah = ArrayList<String>()
        for (u in UKURAN) for (j in JARAK) for (a in listOf(Aksara.JEPANG, Aksara.LATIN)) {
            val isi = if (a == Aksara.JEPANG) jp else en
            val blok = Ocr.bacaBlok(gambarArtikel(if (a == Aksara.JEPANG) "水の旅" else "The Journey of Water Around Us", isi, u, j), a)
            val n = SusunTeks.susun(blok, a).size
            if (n != isi.size + 1) salah += "$a $u $j: $n kotak, " + blok.joinToString(" || ") { b -> b.joinToString(" + ") { "${it.kiri},${it.atas},${it.kanan},${it.bawah} ${it.teks.take(4)}~${it.teks.takeLast(3)}" } }
        }
        salah.forEach { println("UJI pecah $it") }
        assertEquals("${salah.size} susunan pecah atau menyatu", 0, salah.size)
    }

    @Test fun a_isiHalamanTidakTembusKeKepala() {
        // Android 13+ asks for this on first start, and the question would cover the app
        hp.executeShellCommand("pm grant ${ctx.packageName} android.permission.POST_NOTIFICATIONS")
        ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        hp.wait(Until.findObject(By.text("Bahasa")), 20_000).click()
        val menu = hp.wait(Until.findObject(By.desc("Menu")), 10_000).visibleBounds
        fun layar() = instr.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
        // The title's part of the header, below the clock
        fun kepala(l: Bitmap) = Bitmap.createBitmap(l, 0, menu.top, l.width / 2, menu.height())
        fun isi(l: Bitmap) = Bitmap.createBitmap(l, 0, l.height / 3, l.width, l.height / 3)
        fun tenang(): Bitmap { // the list may still be loading, or scrolling
            var l = layar()
            repeat(20) { Thread.sleep(1000); val b = layar(); if (isi(b).sameAs(isi(l))) return b; l = b }
            return l
        }
        val sebelum = tenang()
        hp.swipe(hp.displayWidth / 2, hp.displayHeight * 7 / 10, hp.displayWidth / 2, hp.displayHeight * 4 / 10, 40)
        val sesudah = tenang()
        simpanGambar(sesudah, "kepala_digulir")
        assertTrue("halaman tidak bergulir", !isi(sebelum).sameAs(isi(sesudah)))
        assertTrue("isi halaman terlihat di belakang judul", kepala(sebelum).sameAs(kepala(sesudah)))
    }

    @Test fun b_tulisanTegakManga() = runBlocking {
        val bmp = gambarTegak("今日はとても", "良い天気です")
        val r = Ocr.baca(bmp, null)
        println("UJI tegak: $r")
        PenataTeks.gambar(bmp, r.kotak.map { it.copy(terjemahan = "Hari ini cuacanya sangat bagus") })
        simpanGambar(bmp, "manga_tegak")
        assertEquals("ja", r.bahasa)
        assertTrue(r.toString(), r.kotak.joinToString("") { it.asli }.contains("天気"))
    }

    @Test fun c_terjemahLayarTidakMenutupiLayar() {
        paket("ja", "id")
        izin()
        bukaLayar("日本の桜は春に咲きます。\n\n多くの人が公園で花見を楽しみます。", terlindungi = false)
        potret("layar_1_asli")
        tombol().click()
        assertTrue("hasil tidak muncul", hp.wait(Until.hasObject(HASIL), 30_000))
        Thread.sleep(800)
        potret("layar_2_terjemahan")
        // The screen behind must stay visible: this used to be one opaque picture.
        assertTrue("layar tertutup hitam: ${terang()}", terang() > 0.5f)
        // Second tap closes the result, and does not start another one.
        tombol().click()
        assertTrue("hasil tidak tertutup", hp.wait(Until.gone(HASIL), 5_000))
        Thread.sleep(2500)
        assertNull(hp.findObject(HASIL))
        potret("layar_3_ditutup")
        // And it can be used again.
        tombol().click()
        assertTrue("hasil kedua tidak muncul", hp.wait(Until.hasObject(HASIL), 30_000))
        Thread.sleep(500)
        assertTrue(terang() > 0.5f)
    }

    /** The sample article in a browser view, translated with the floating button like a user would. */
    @Test fun c_paragrafArtikelTidakTerpotong() {
        paket("ja", "id")
        izin()
        bukaLayar("", terlindungi = false, html = instr.context.assets.open("artikel.html").use { it.readBytes().decodeToString() })
        tombol().click()
        assertTrue("hasil tidak muncul", hp.wait(Until.hasObject(HASIL), 30_000))
        Thread.sleep(800)
        potret("artikel")
        println("UJI artikel: ${LayananLayar.teksTerakhir}")
        assertTrue(LayananLayar.teksTerakhir.toString(), LayananLayar.teksTerakhir.any { "落ちて" in it })
        assertEquals(4, LayananLayar.teksTerakhir.size) // the title and three paragraphs
    }

    @Test fun d_aplikasiTerlindungiTidakMembuatLayarHitam() {
        paket("ja", "id")
        izin()
        bukaLayar("日本の桜は春に咲きます。", terlindungi = true)
        repeat(2) {
            tombol().click()
            Thread.sleep(6000)
            potret("terlindungi_$it")
            assertNull("hasil hitam muncul", hp.findObject(HASIL))
            assertNotNull(hp.findObject(TOMBOL))
        }
    }

    @Test fun e_riwayatKomikBisaDilanjutkan() = runBlocking {
        paket("ja", "id")
        val f = File(ctx.cacheDir, "hal1.png").apply { outputStream().use { gambarTeks("今日はとても良い天気ですね。").compress(Bitmap.CompressFormat.PNG, 100, it) } }
        KerjaKomik.buka(ctx, listOf(Uri.fromFile(f)))
        withTimeout(20_000) { KerjaKomik.state.first { it.sumber != null } }
        val app = hp.executeShellCommand("am start -W -n ${ctx.packageName}/.uji.UjiActivity --es teks uji") // foreground, so the service may start
        println(app)
        KerjaKomik.mulai(ctx, null, "id", null)
        withTimeout(90_000) { KerjaKomik.state.first { (it.hasil.isNotEmpty() || it.galat != null) && !it.berjalan } }
        val s = KerjaKomik.state.value
        assertNull(s.galat, s.galat)
        KerjaKomik.ubahKotak(0, 1, "Koreksi saya", true)
        Thread.sleep(500)
        KerjaKomik.tutup()
        val e = RiwayatKomik.daftar.value.first()
        assertTrue(e.tuntas && e.dari == "ja" && e.ke == "id")
        KerjaKomik.bukaRiwayat(e)
        withTimeout(20_000) { KerjaKomik.state.first { it.sumber != null } }
        assertEquals("Koreksi saya", KerjaKomik.state.value.halaman.getValue(0).first().terjemahan)
        assertNotNull(KerjaKomik.pratinjau(0, 700, nomor = true)?.also { simpanGambar(it, "komik_riwayat") })
        KerjaKomik.tutup()
        RiwayatKomik.hapus(e.id)
    }

    @Test fun f_tabWebMenerjemahkanTeksDanGambar() {
        paket("ja", "id")
        val png = ByteArrayOutputStream().also { gambarTeks("今日はとても良い天気ですね。").compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val html = "<html><head><meta charset='utf-8'></head><body><p id='p'>日本の桜は春に咲きます。</p><img src='/g.png' width='900'>" +
            "<script>document.title = typeof ArtiinBridge</script></body></html>"
        val srv = ServerSocket(0, 20, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!srv.isClosed) runCatching {
                srv.accept().use { s ->
                    val jalur = s.getInputStream().bufferedReader().let { r -> r.readLine().also { while (r.readLine().isNotEmpty()) Unit } }
                    val (tipe, isi) = if ("g.png" in jalur) "image/png" to png else "text/html" to html.toByteArray()
                    s.getOutputStream().apply { write("HTTP/1.1 200 OK\r\nContent-Type: $tipe\r\nContent-Length: ${isi.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(isi); flush() }
                }
            }
        }
        instr.runOnMainSync {
            WebKerja.webView(ctx).layout(0, 0, 1000, 1600)
            WebKerja.buka("http://127.0.0.1:${srv.localPort}/")
        }
        runBlocking {
            withTimeout(30_000) { WebKerja.state.first { it.judul == "undefined" && it.muat == 100 } } // no bridge visible to the site
            Thread.sleep(1500)
            instr.runOnMainSync { WebKerja.terjemahTeks(ctx, null, "id") }
            withTimeout(60_000) { WebKerja.state.first { !it.berjalan } }
            assertNull(WebKerja.state.value.galat, WebKerja.state.value.galat)
            assertEquals("ja", WebKerja.state.value.dari)
            assertTrue(WebKerja.state.value.teksSelesai > 0)
            instr.runOnMainSync { WebKerja.terjemahGambar(ctx, null, "id") }
            withTimeout(60_000) { WebKerja.state.first { !it.berjalan } }
            assertEquals(WebKerja.state.value.toString(), 1, WebKerja.state.value.gambarSelesai)
        }
        srv.close()
    }

    // ------------------------------------------------------------ helpers for Terjemah layar
    private fun izin() {
        for (op in listOf("SYSTEM_ALERT_WINDOW", "PROJECT_MEDIA")) hp.executeShellCommand("appops set ${ctx.packageName} $op allow")
    }

    private fun bukaLayar(teks: String, terlindungi: Boolean, html: String? = null) {
        ctx.startActivity(Intent(ctx, UjiActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra("teks", teks).putExtra("html", html).putExtra("terlindungi", terlindungi).putExtra("rekam", true))
        if (!hp.wait(Until.hasObject(TOMBOL), 15_000)) { potret("gagal_mulai"); throw AssertionError("tombol mengambang tidak muncul") }
        Thread.sleep(1500)
    }

    private fun tombol() = hp.wait(Until.findObject(TOMBOL), 5_000)

    /** Average brightness of the screen, 0 (black) to 1. */
    private fun terang(): Float {
        val b = instr.uiAutomation.takeScreenshot().copy(Bitmap.Config.ARGB_8888, false)
        val kecil = Bitmap.createScaledBitmap(b, 40, 80, true)
        var n = 0f
        for (y in 0 until 80) for (x in 0 until 40) kecil.getPixel(x, y).let { n += (Color.red(it) + Color.green(it) + Color.blue(it)) / 765f }
        return n / 3200
    }

    private companion object {
        val UKURAN = listOf(38f, 42f, 46f, 50f, 54f, 58f)
        val JARAK = listOf(1.5f, 1.6f, 1.7f, 1.8f, 1.9f)
        val TOMBOL = By.desc("Terjemahkan layar")!!
        val HASIL = By.descStartsWith("Hasil terjemahan layar")!!
    }
}
