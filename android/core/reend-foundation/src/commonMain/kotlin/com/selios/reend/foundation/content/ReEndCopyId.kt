package com.selios.reend.foundation.content

/**
 * Catálogo canónico ID (Bahasa Indonesia).
 *
 * Paridad exacta de claves con [ReEndCopyEn]. Los términos de marca
 * (`Endministrator`, `EF-SYS`, `Deploy`, `Execute`, `Initialize`, `Scan`) y los códigos
 * de error se mantienen sin traducir (§1.4 y §7.4).
 */
object ReEndCopyId : ReEndCopy {

    override val language: ReEndLanguage = ReEndLanguage.Indonesian

    override val actions: ReEndActionCopy = ReEndActionCopy(
        loading = "MEMUAT",
        copy = "Salin",
        copied = "Tersalin!",
        retry = "Coba Lagi",
        cancel = "BATAL",
        delete = "HAPUS",
        close = "Tutup",
        search = "Cari",
        previous = "Sebelumnya",
        next = "Selanjutnya",
        reset = "Atur Ulang",
        clearFilter = "Hapus filter",
        skipToMain = "Langsung ke konten utama",
        backToHome = "Kembali ke Beranda",
        openDocs = "BUKA DOCS",
        goToDocs = "KE DOCS ◆",
        returnHome = "KEMBALI KE BERANDA ◆",
        submitReport = "KIRIM LAPORAN",
        saveChanges = "SIMPAN PERUBAHAN",
        deleteItem = "HAPUS ITEM",
        deleteRecord = "HAPUS REKAMAN",
        goBack = "KEMBALI",
        viewDetails = "LIHAT DETAIL",
        createProject = "BUAT PROYEK",
        deployPackage = "DEPLOY PAKET",
        externalLink = "↗ GITHUB",
    )

    override val navigation: ReEndNavigationCopy = ReEndNavigationCopy(
        home = "HOME",
        docs = "DOCS",
        blog = "BLOG",
        about = "ABOUT",
        components = "KOMPONEN",
        tokens = "TOKENS",
        patterns = "POLA",
        github = "GITHUB",
    )

    override val errors: ReEndErrorCopy = ReEndErrorCopy(
        requiredTemplate = "[FIELD] wajib diisi.",
        invalidEmail = "Masukkan alamat email yang valid.",
        passwordTooShort = "Kata sandi harus minimal 8 karakter.",
        rateLimitedTemplate = "Terlalu banyak permintaan. Coba lagi dalam [X] detik.",
        networkError = "Koneksi terputus. Periksa status jaringan Anda.",
        serverError = "Gangguan sistem. Tim kami telah diberitahu.",
        permissionDenied = "Akses dibatasi. Tingkat izin tidak mencukupi.",
        fileTooLargeTemplate = "File melebihi batas [X] MB. Kompres atau pilih file lebih kecil.",
        notFound = "Target tidak ditemukan. Verifikasi ID dan coba lagi.",
        mismatch = "Konfirmasi tidak cocok. Masukkan ulang untuk memverifikasi.",
        operationFailed = "Operasi gagal. Coba lagi.",
        sessionExpired = "Sesi berakhir. Autentikasi ulang.",
        sectionError = "Terjadi kesalahan saat merender section ini.",
        notFoundLabel = "EF-SYS // ERROR",
        notFoundTitle = "404",
        notFoundDescription = "Halaman tidak ditemukan",
    )

    override val placeholders: ReEndPlaceholderCopy = ReEndPlaceholderCopy(
        email = ReEndPlaceholderFieldCopy(
            label = "EMAIL",
            placeholder = "endministrator@endfield.icu",
        ),
        username = ReEndPlaceholderFieldCopy(
            label = "NAMA PENGGUNA",
            placeholder = "Masukkan callsign Anda...",
        ),
        password = ReEndPlaceholderFieldCopy(
            label = "KATA SANDI",
            placeholder = "••••••••",
        ),
        search = ReEndPlaceholderFieldCopy(
            label = "PENCARIAN",
            placeholder = "Cari dokumentasi...",
        ),
        url = ReEndPlaceholderFieldCopy(
            label = "URL",
            placeholder = "https://example.com",
        ),
        message = ReEndPlaceholderFieldCopy(
            label = "PESAN",
            placeholder = "Ketik pesan Anda di sini...",
        ),
        code = ReEndPlaceholderFieldCopy(
            label = "KODE",
            placeholder = "// Masukkan kode di sini...",
        ),
        file = ReEndPlaceholderFieldCopy(
            label = "FILE",
            placeholder = "Seret file ke sini atau klik untuk unggah",
        ),
        date = ReEndPlaceholderFieldCopy(
            label = "TANGGAL",
            placeholder = "YYYY.MM.DD",
        ),
        tags = ReEndPlaceholderFieldCopy(
            label = "TAG",
            placeholder = "Tambah tag...",
        ),
        searchComponents = "Cari komponen...",
        filter = "Filter...",
    )

    override val voice: ReEndVoiceCopy = ReEndVoiceCopy(
        hero = "SISTEMATISASIKAN ALUR KERJA ANDA.",
        error = "Koneksi terputus. Periksa jaringan Anda.",
        success = "Operasi selesai.",
        warning = "Pemeliharaan dijadwalkan. Simpan pekerjaan Anda.",
        cta = "INITIALIZE DEPLOYMENT",
        user = "Endministrator",
        system = "Endfield System",
        systemShort = "EF-SYS",
        operations = listOf("Deploy", "Execute", "Initialize", "Scan"),
    )

    override val relative: ReEndRelativeCopy = ReEndRelativeCopy(
        justNow = "baru saja",
        minuteAgo = "1 menit yang lalu",
        minutesAgo = "[X] menit yang lalu",
        hourAgo = "1 jam yang lalu",
        hoursAgo = "[X] jam yang lalu",
        dayAgo = "1 hari yang lalu",
        daysAgo = "[X] hari yang lalu",
        weekAgo = "1 minggu yang lalu",
        weeksAgo = "[X] minggu yang lalu",
        monthAgo = "1 bulan yang lalu",
        monthsAgo = "[X] bulan yang lalu",
        yearAgo = "1 tahun yang lalu",
        yearsAgo = "[X] tahun yang lalu",
    )
}
