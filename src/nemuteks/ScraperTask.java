package nemuteks;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

/**
 * Tugas yang dijalankan oleh SATU thread untuk SATU sumber (PRODUCER).
 * Sumber bisa berupa URL (diunduh lewat Socket) atau file di komputer (dibaca lewat FileInputStream).
 *
 * Alur: ambil isi -> ubah jadi teks (HTML/PDF/TXT)
 *       -> hitung kata kunci -> buat cuplikan & ringkasan
 *       -> setor hasil ke PenampungHasil (objek bersama yang synchronized).
 *
 * Catatan: thread ini TIDAK memegang lock apa pun selama mengunduh/memproses.
 * Lock hanya dipakai sebentar saat setor() dan log(), jadi thread lain tidak
 * tertahan lama.
 */
public class ScraperTask implements Runnable {

    private static final int PANJANG_CUPLIKAN = 60;

    private final String url;
    private final String kataKunci;
    private final PenampungHasil penampung;
    private final long jedaAwalMs;   // jeda sebelum mulai, agar tidak menyerbu situs yang sama bersamaan
    private final byte[] dataUnggahan; // isi file yang dikirim klien lewat socket (mode server), boleh null
    private final boolean modeServer;  // di server, file di disk server TIDAK boleh dibaca atas permintaan klien

    private static final int MAKS_PERCOBAAN = 3;            // 1 percobaan awal + 2 kali coba ulang
    private static final long[] JEDA_ULANG_MS = { 2000, 5000 };

    public ScraperTask(String url, String kataKunci, PenampungHasil penampung) {
        this(url, kataKunci, penampung, 0);
    }

    public ScraperTask(String url, String kataKunci, PenampungHasil penampung, long jedaAwalMs) {
        this(url, kataKunci, penampung, jedaAwalMs, null, false);
    }

    public ScraperTask(String url, String kataKunci, PenampungHasil penampung, long jedaAwalMs,
                       byte[] dataUnggahan, boolean modeServer) {
        this.url = url;
        this.kataKunci = kataKunci;
        this.penampung = penampung;
        this.jedaAwalMs = jedaAwalMs;
        this.dataUnggahan = dataUnggahan;
        this.modeServer = modeServer;
    }

    /**
     * Mengunduh dengan coba ulang otomatis untuk gangguan SEMENTARA
     * (waktu habis, koneksi terputus, server sibuk 5xx/429).
     * Error permanen (404, 403, domain salah) tidak diulang.
     */
    private HttpSocketClient.Unduhan ambilDenganCobaUlang(String alamat, String thread) throws Exception {
        for (int percobaan = 1; ; percobaan++) {
            try {
                return HttpSocketClient.ambil(alamat);
            } catch (Exception e) {
                if (percobaan >= MAKS_PERCOBAAN || !gangguanSementara(e)) throw e;
                long jeda = JEDA_ULANG_MS[percobaan - 1];
                penampung.log("[" + thread + "] " + pesanRamah(e) + " -> coba ulang ke-" + percobaan
                        + " dalam " + jeda / 1000 + " detik: " + alamat);
                Thread.sleep(jeda);
            }
        }
    }

    static boolean gangguanSementara(Exception e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        return e instanceof java.net.SocketTimeoutException
            || e instanceof java.net.SocketException            // koneksi terputus/di-reset
            || (e instanceof java.io.IOException && m.contains("tidak mengirim respons"))
            || m.matches("HTTP (5\\d\\d|429|408)");
    }

    @Override
    public void run() {
        HasilScrape hasil = new HasilScrape(url);
        String thread = Thread.currentThread().getName();
        hasil.setNamaThread(thread);
        long mulai = System.currentTimeMillis();
        penampung.mulai(url, thread);

        try {
            if (jedaAwalMs > 0) Thread.sleep(jedaAwalMs);
            byte[] data;
            String contentType = "";
            String urlAkhir = null;
            if (dataUnggahan != null) {
                // ---- File yang sudah dikirim klien lewat socket (mode server) ----
                hasil.setLokal(true);
                data = dataUnggahan;
            } else if (MesinPemindai.isLokal(url) && modeServer) {
                // Keamanan: klien tidak boleh menyuruh server membaca file di disk server
                hasil.setLokal(true);
                throw new Exception("File tidak ditemukan di laptop klien, jadi tidak ikut terkirim");
            } else if (MesinPemindai.isLokal(url)) {
                // ---- File di komputer: dibaca dengan buffered stream ----
                hasil.setLokal(true);
                File f = new File(url);
                if (!f.isFile()) throw new java.io.FileNotFoundException(url);
                try (InputStream in = new BufferedInputStream(new FileInputStream(f), 8192)) {
                    data = HttpSocketClient.bacaSemua(in);
                }
            } else {
                // ---- URL: diunduh lewat Socket ----
                // Link penampil jurnal OJS (.../article/view/..) langsung diarahkan ke file PDF-nya
                HttpSocketClient.Unduhan u = ambilDenganCobaUlang(PembacaDokumen.keLinkUnduhan(url), thread);
                data = u.data;
                contentType = u.contentType;
                urlAkhir = u.urlAkhir;
            }

            PembacaDokumen.Dokumen dok = PembacaDokumen.baca(data, contentType, url);

            // Halaman jurnal yang hanya berisi penampil/abstrak: ikuti link PDF aslinya (1 kali)
            if ("HTML".equals(dok.jenis) && dok.linkPdf != null && urlAkhir != null) {
                try {
                    String alamatPdf = new java.net.URL(new java.net.URL(urlAkhir), dok.linkPdf).toString();
                    HttpSocketClient.Unduhan pdf = ambilDenganCobaUlang(alamatPdf, thread);
                    PembacaDokumen.Dokumen dokPdf = PembacaDokumen.baca(pdf.data, pdf.contentType, alamatPdf);
                    if ("PDF".equals(dokPdf.jenis)) {
                        penampung.log("[" + thread + "] halaman penampil -> mengikuti PDF asli: " + alamatPdf);
                        dok = dokPdf;
                    }
                } catch (Exception gagalPdf) {
                    // tetap pakai teks halaman HTML-nya
                }
            }
            hasil.setJenis(dok.jenis);
            hasil.setHalaman(dok.halaman);
            hasil.setJudul(dok.judul.isEmpty() ? PembacaDokumen.namaFile(url) : dok.judul);
            hasil.setMetaDeskripsi(dok.meta);
            String teks = dok.teks;
            hasil.setTeksBersih(teks);

            int frek = hitungKemunculan(teks, kataKunci);
            hasil.setFrekuensi(frek);

            if (frek > 0) {
                hasil.setCuplikan(buatCuplikan(teks, kataKunci));
                hasil.setRingkasan(Summarizer.buatRingkasan(teks, hasil.getMetaDeskripsi(), kataKunci));
            }
        } catch (Throwable e) {   // Throwable: termasuk Error dari library, agar thread tidak mati diam-diam
            hasil.setError(pesanRamah(e));
        } finally {
            hasil.setDurasiMs(System.currentTimeMillis() - mulai);
            // Selalu setor (meski gagal) agar main tidak menunggu selamanya
            penampung.setor(hasil);
        }
    }

    /** Mengubah exception menjadi pesan yang mudah dipahami. */
    static String pesanRamah(Throwable e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        if (e instanceof NoClassDefFoundError)            return "Library di folder lib/ tidak lengkap";
        if (e instanceof OutOfMemoryError)                return "File terlalu besar untuk diproses";
        if (e instanceof java.io.FileNotFoundException)   return "File tidak ditemukan di komputer";
        if (e instanceof java.net.SocketTimeoutException) {
            return m.toLowerCase().contains("connect")
                    ? "Waktu habis saat menghubungi server (cek koneksi internet)"
                    : "Waktu habis, server terlalu lama mengirim data";
        }
        if (e instanceof InterruptedException)            return "Dibatalkan (melewati batas waktu total)";
        if (e instanceof java.net.UnknownHostException)   return "Domain tidak ditemukan / tidak ada internet";
        if (e instanceof java.net.ConnectException)       return "Koneksi ditolak server";
        if (e instanceof java.net.SocketException)        return "Koneksi terputus di tengah jalan";
        if (m.contains("tidak mengirim respons"))         return "Server memutus koneksi tanpa jawaban";
        if (e instanceof java.net.MalformedURLException)  return "Format URL tidak valid";
        if (e instanceof javax.net.ssl.SSLException)      return "Gagal membuat koneksi aman (SSL)";
        if (m.startsWith("HTTP 404")) return "HTTP 404 (halaman tidak ditemukan)";
        if (m.startsWith("HTTP 403")) return "HTTP 403 (situs menolak program; unduh manual lalu Tambah file)";
        if (m.startsWith("HTTP 429")) return "HTTP 429 (terlalu banyak permintaan, situs membatasi)";
        if (m.startsWith("HTTP 5"))   return m + " (kesalahan server)";
        if (m.matches("HTTP 4\\d\\d"))  return m + " (diblokir firewall situs; unduh manual lalu Tambah file)";
        if (e.getClass() == Exception.class) return m;
        if (e instanceof java.io.IOException && m.toLowerCase().contains("pdf")) return "PDF rusak atau tidak dapat dibaca";
        return e.getClass().getSimpleName() + ": " + m;
    }

    /** Menghitung kemunculan kata kunci sebagai kata utuh (lihat PencariKata). */
    static int hitungKemunculan(String teks, String kunci) {
        return PencariKata.hitung(teks, kunci);
    }

    /** Mengambil potongan teks di sekitar kemunculan pertama kata kunci. */
    static String buatCuplikan(String teks, String kunci) {
        String t = teks.replace('\n', ' ');
        java.util.regex.Matcher m = PencariKata.pola(kunci).matcher(t);
        if (!m.find()) return "";
        int pos = m.start();
        int panjangKunci = m.end() - m.start();
        int awal = Math.max(0, pos - PANJANG_CUPLIKAN);
        int akhir = Math.min(t.length(), pos + panjangKunci + PANJANG_CUPLIKAN);
        while (awal > 0 && t.charAt(awal - 1) != ' ') awal--;
        while (akhir < t.length() && t.charAt(akhir) != ' ') akhir++;
        String isi = t.substring(awal, akhir).trim();
        if (akhir < t.length()) isi = isi.replaceAll("[.,;:!?]+$", "") + "...";
        return (awal > 0 ? "..." : "") + isi;
    }
}
