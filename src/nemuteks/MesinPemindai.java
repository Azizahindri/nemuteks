package nemuteks;

import java.io.File;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Mesin utama NemuTeks: menjalankan pemindaian multithread lalu menulis laporan.
 * Dipakai bersama oleh versi konsol (Main) dan versi GUI (NemuTeksApp).
 */
public class MesinPemindai {

    public static final long BATAS_TUNGGU_MS = 300000;   // 5 menit untuk seluruh pemindaian
    private static final long JEDA_PER_SITUS_MS = 500;   // jarak mulai antar-permintaan ke situs yang sama
    public static final File FOLDER_OUTPUT = new File("output");

    /** Ringkasan satu kali proses pemindaian. */
    public static class Hasil {
        public final String kataKunci;
        public final List<HasilScrape> semua;
        public final List<HasilScrape> relevan;   // sudah diurutkan (ranking)
        public final File fileLaporan;
        public final Date waktu;
        public final long durasiMs;
        public final int jumlahThread;

        public Hasil(String kataKunci, List<HasilScrape> semua, File fileLaporan, Date waktu,
              long durasiMs, int jumlahThread) {
            this.kataKunci = kataKunci;
            this.semua = semua;
            this.fileLaporan = fileLaporan;
            this.waktu = waktu;
            this.durasiMs = durasiMs;
            this.jumlahThread = jumlahThread;
            List<HasilScrape> r = new ArrayList<HasilScrape>();
            for (HasilScrape h : semua) if (h.isRelevan()) r.add(h);
            Collections.sort(r, new Comparator<HasilScrape>() {
                public int compare(HasilScrape a, HasilScrape b) { return b.getFrekuensi() - a.getFrekuensi(); }
            });
            this.relevan = r;
        }

        public int jumlahGagal() {
            int n = 0;
            for (HasilScrape h : semua) if (!h.isBerhasil()) n++;
            return n;
        }
    }

    /** Apakah sumber ini file di komputer (bukan URL)? */
    public static boolean isLokal(String s) {
        return s.matches("^[A-Za-z]:[\\\\/].*")       // C:\... atau C:/...
            || s.startsWith("\\\\")                       // \\server\share
            || s.startsWith("/")                            // /home/... (Linux/macOS)
            || new File(s).isFile();
    }

    /**
     * Merapikan input: buang baris kosong/komentar/duplikat dan tanda kutip,
     * ubah file:/// menjadi path biasa, tambah https:// jika URL lupa diberi protokol.
     */
    public static List<String> validasiUrl(List<String> masukan) {
        List<String> valid = new ArrayList<String>();
        for (String u : masukan) {
            u = u.trim();
            if (u.length() >= 2 && u.startsWith("\"") && u.endsWith("\"")) u = u.substring(1, u.length() - 1).trim();
            if (u.isEmpty() || u.startsWith("#")) continue;
            if (u.toLowerCase().startsWith("file:")) {
                try { u = new File(new java.net.URI(u.replace(" ", "%20"))).getPath(); } catch (Exception ignored) { }
            }
            if (!isLokal(u) && !u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
            if (!valid.contains(u)) valid.add(u);
        }
        return valid;
    }

    /** Membuat thread pool berukuran tetap dengan nama thread "Thread-1", "Thread-2", ... */
    public static ExecutorService buatPool(int jumlahThread) {
        return Executors.newFixedThreadPool(jumlahThread, new ThreadFactory() {
            private int n = 1;
            public synchronized Thread newThread(Runnable r) {
                Thread t = new Thread(r, "Thread-" + (n++));
                t.setDaemon(true);
                return t;
            }
        });
    }

    /**
     * Menjalankan pemindaian (mode LOKAL). Method ini MEMBLOKIR sampai selesai,
     * jadi di GUI harus dipanggil dari thread latar, bukan dari Event Dispatch Thread.
     */
    public static Hasil jalankan(String kataKunci, List<String> daftarUrl, int maksThread,
                                 PemindaiListener listener) throws Exception {
        int jumlahThread = Math.max(1, Math.min(maksThread, daftarUrl.size()));
        ExecutorService pool = buatPool(jumlahThread);
        try {
            return jalankan(kataKunci, daftarUrl, pool, jumlahThread, null, null, listener);
        } finally {
            pool.shutdownNow();
        }
    }

    /**
     * Versi lengkap, dipakai juga oleh SERVER.
     *
     * @param pool          thread pool yang dipakai (di server: satu pool dipakai bersama semua klien)
     * @param berkas        file kiriman klien yang disimpan di memori (kunci = path asli di laptop klien).
     *                      null = mode lokal; tidak null = mode server (file di disk server tidak boleh dibaca)
     * @param namaPengguna  dipakai di nama file laporan agar laporan tiap pengguna terpisah, boleh null
     */
    public static Hasil jalankan(String kataKunci, List<String> daftarUrl, ExecutorService pool, int jumlahThread,
                                 Map<String, byte[]> berkas, String namaPengguna,
                                 PemindaiListener listener) throws Exception {
        Date waktuMulai = new Date();
        long t0 = System.currentTimeMillis();

        // Satu-satunya objek bersama (synchronized + wait/notifyAll)
        PenampungHasil penampung = new PenampungHasil(daftarUrl.size(), listener);
        penampung.log("Memindai " + daftarUrl.size() + " sumber dengan " + jumlahThread + " thread paralel");
        // Sumber dari situs yang sama diberi jeda mulai bertahap (0 s, 0,5 s, 1 s, ...),
        // supaya tidak dianggap serangan/bot. Dihitung di sini, sebelum thread jalan,
        // jadi tidak butuh lock tambahan.
        Map<String, Integer> urutanPerSitus = new HashMap<String, Integer>();
        for (String url : daftarUrl) {
            long jeda = 0;
            if (!isLokal(url) && (berkas == null || !berkas.containsKey(url))) {
                String host;
                try { host = new java.net.URL(url).getHost().toLowerCase(); } catch (Exception e) { host = url; }
                Integer ke = urutanPerSitus.get(host);
                ke = ke == null ? 0 : ke + 1;
                urutanPerSitus.put(host, ke);
                jeda = Math.min(ke * JEDA_PER_SITUS_MS, 5000);
            }
            pool.execute(new ScraperTask(url, kataKunci, penampung, jeda,
                    berkas == null ? null : berkas.get(url), berkas != null));
        }

        // Thread koordinator menunggu (wait) sampai semua pemindai memanggil notifyAll()
        boolean semuaSelesai = penampung.tungguSemuaSelesai(BATAS_TUNGGU_MS);

        List<HasilScrape> semuaHasil = penampung.ambilSemua();
        if (!semuaSelesai) {
            Set<String> sudah = new HashSet<String>();
            for (HasilScrape h : semuaHasil) sudah.add(h.getUrl());
            for (String url : daftarUrl) {
                if (!sudah.contains(url)) {
                    HasilScrape gagal = new HasilScrape(url);
                    gagal.setError("Timeout (melebihi " + BATAS_TUNGGU_MS / 1000 + " detik)");
                    semuaHasil.add(gagal);
                }
            }
        }
        long durasi = System.currentTimeMillis() - t0;

        File laporan = ReportWriter.tulis(semuaHasil, kataKunci, waktuMulai, FOLDER_OUTPUT, namaPengguna);
        penampung.log("Laporan disimpan: " + laporan.getPath());
        return new Hasil(kataKunci, semuaHasil, laporan, waktuMulai, durasi, jumlahThread);
    }
}
