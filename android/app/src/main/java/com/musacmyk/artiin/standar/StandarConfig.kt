package com.musacmyk.artiin.standar

/**
 * Everything app-specific for the standard features (notifications, support, attribution) lives here.
 * To reuse the `standar` package in another app, copy the folder and change only this file.
 */
object StandarConfig {
    const val APP_ID = "artiin"
    const val APP_NAME = "Artiin"
    const val OWNER = "musa-cmyk"
    const val REPO = "artiin"

    // Attribution: the single source for "made by" text (also required by NOTICE, GPL-3.0 §7b).
    const val AUTHOR = "musa-cmyk"
    const val BRAND = "Ruang Digital"
    const val BRAND_URL = "https://ruangdigital-id.vercel.app/"
    const val ATTRIBUTION = "Dibuat oleh $AUTHOR · $BRAND"
    const val BYLINE = "by $AUTHOR · $BRAND"

    const val REPO_URL = "https://github.com/$OWNER/$REPO"
    const val LICENSE_URL = "$REPO_URL/blob/main/LICENSE"
    const val NOTICE_URL = "$REPO_URL/blob/main/NOTICE"
    const val RELEASES_URL = "$REPO_URL/releases/latest"
    const val ISSUES_URL = "$REPO_URL/issues"
    const val INFO_URL = "https://raw.githubusercontent.com/$OWNER/$REPO/main/meta/info.json"
    const val RELEASES_API = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"

    /** Check for news at most this often (the bell's "Periksa sekarang" always checks). */
    const val CHECK_INTERVAL_MS = 6 * 3600_000L
    const val TIMEOUT_MS = 8_000

    // Support (used when meta/info.json can't be reached).
    const val DEFAULT_SAWERIA = "https://saweria.co/pixeldev"
    const val DEFAULT_DONATION_MESSAGE =
        "Artiin gratis, tanpa iklan, dan open source. Kalau aplikasi ini membantu, dukung pengembangannya " +
            "supaya bisa terus diperbaiki dan diperbarui."
    const val DONATION_NOTE = "Dukungan ini untuk pengembangan aplikasi. Semua fitur tetap gratis."

    /** The gentle support prompt appears once after this many successful translations. */
    const val NUDGE_AFTER = 10
    const val NUDGE_LATER_DAYS = 30
    const val NUDGE_TITLE = "Sudah $NUDGE_AFTER terjemahan berhasil 🎉"

    const val DESCRIPTION = "Penerjemah dokumen, komik, gambar, dan teks yang bekerja offline. Gratis, tanpa iklan, open source."
    const val PRIVACY_NOTE = "Penerjemahan berjalan di HP Anda. Isi dokumen dan teks tidak dikirim ke mana pun. " +
        "Internet hanya dipakai untuk mengunduh paket bahasa (dari server Google) dan memeriksa pembaruan (dari GitHub). " +
        "Pustaka ML Kit dari Google dapat mengirim statistik teknis anonim, tanpa isi teks Anda."
    const val THIRD_PARTY = "Komponen pihak ketiga: Google ML Kit Translation, Language ID & Text Recognition (ketentuan ML Kit, " +
        "dipakai dengan izin tambahan di NOTICE), PdfBox-Android (Apache-2.0), jsoup (MIT), " +
        "Jetpack Compose & AndroidX (Apache-2.0), Kotlin Coroutines (Apache-2.0)."
}
