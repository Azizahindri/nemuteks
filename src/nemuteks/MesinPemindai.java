package nemuteks;

import java.io.File;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

public class MesinPemindai {

    public static final long BATAS_TUNGGU_MS = 300000;
    private static final long JEDA_PER_SITUS_MS = 500;
    public static final File FOLDER_OUTPUT = new File("output");

    public static class Hasil {
        public final String kataKunci;
        public final List<HasilScrape> semua;
        public final List<HasilScrape> relevan;
        public final File fileLaporan;
        public final String teksLaporan;
        public final Date waktu;
        public final long durasiMs;
        public final int jumlahThread;

        public Hasil(String kataKunci, List<HasilScrape> semua,
                     File fileLaporan, String teksLaporan,
                     Date waktu, long durasiMs, int jumlahThread) {

            this.kataKunci = kataKunci;
            this.semua = semua;
            this.fileLaporan = fileLaporan;
            this.teksLaporan = teksLaporan;
            this.waktu = waktu;
            this.durasiMs = durasiMs;
            this.jumlahThread = jumlahThread;

            List<HasilScrape> urut = new ArrayList<>();

            for (HasilScrape h : semua) {
                if (h.isRelevan()) urut.add(h);
            }

            Collections.sort(urut, new Comparator<HasilScrape>() {
                public int compare(HasilScrape a, HasilScrape b) {
                    return Integer.compare(b.getFrekuensi(), a.getFrekuensi());
                }
            });

            this.relevan = urut;
        }

        public int jumlahGagal() {
            int jumlah = 0;

            for (HasilScrape h : semua) {
                if (!h.isBerhasil()) jumlah++;
            }

            return jumlah;
        }
    }

    public static boolean isLokal(String sumber) {
        return sumber.matches("^[A-Za-z]:[\\\\/].*")
                || sumber.startsWith("\\\\")
                || sumber.startsWith("/")
                || new File(sumber).isFile();
    }

    public static List<String> validasiUrl(List<String> masukan) {
        List<String> hasil = new ArrayList<>();

        for (String sumber : masukan) {
            sumber = sumber.trim();

            if (sumber.length() >= 2
                    && sumber.startsWith("\"")
                    && sumber.endsWith("\"")) {
                sumber = sumber.substring(1, sumber.length() - 1).trim();
            }

            if (sumber.isEmpty() || sumber.startsWith("#")) continue;

            if (sumber.toLowerCase().startsWith("file:")) {
                try {
                    sumber = new File(
                            new java.net.URI(sumber.replace(" ", "%20"))
                    ).getPath();
                } catch (Exception ignored) { }
            }

            if (!isLokal(sumber)
                    && !sumber.startsWith("http://")
                    && !sumber.startsWith("https://")) {
                sumber = "https://" + sumber;
            }

            if (!hasil.contains(sumber)) hasil.add(sumber);
        }

        return hasil;
    }

    public static ExecutorService buatPool(int jumlahThread) {
        return Executors.newFixedThreadPool(
                jumlahThread,
                new ThreadFactory() {
                    private int nomor = 1;

                    public synchronized Thread newThread(Runnable tugas) {
                        Thread thread = new Thread(
                                tugas, "Thread-" + nomor++
                        );
                        thread.setDaemon(true);
                        return thread;
                    }
                }
        );
    }

    public static Hasil jalankan(
            String kataKunci,
            List<String> daftarUrl,
            int maksThread,
            PemindaiListener listener) throws Exception {

        return jalankan(
                kataKunci, daftarUrl, maksThread,
                ReportWriter.Format.PDF, listener
        );
    }

    public static Hasil jalankan(
            String kataKunci,
            List<String> daftarUrl,
            int maksThread,
            ReportWriter.Format format,
            PemindaiListener listener) throws Exception {

        if (daftarUrl == null || daftarUrl.isEmpty()) {
            throw new IllegalArgumentException("Daftar sumber masih kosong.");
        }

        int jumlahThread = Math.max(
                1, Math.min(maksThread, daftarUrl.size())
        );

        ExecutorService pool = buatPool(jumlahThread);

        try {
            return jalankan(
                    kataKunci, daftarUrl, pool, jumlahThread,
                    null, null, format, listener
            );
        } finally {
            pool.shutdownNow();
        }
    }

    public static Hasil jalankan(
            String kataKunci,
            List<String> daftarUrl,
            ExecutorService pool,
            int jumlahThread,
            Map<String, byte[]> berkas,
            String namaPengguna,
            ReportWriter.Format format,
            PemindaiListener listener) throws Exception {

        Date waktuMulai = new Date();
        long mulai = System.currentTimeMillis();

        PenampungHasil penampung =
                new PenampungHasil(daftarUrl.size(), listener);

        penampung.log(
                "Memindai " + daftarUrl.size()
                + " sumber dengan " + jumlahThread
                + " thread paralel."
        );

        Map<String, Integer> urutanSitus = new HashMap<>();

        for (String url : daftarUrl) {
            long jeda = 0;

            if (!isLokal(url)
                    && (berkas == null || !berkas.containsKey(url))) {

                String host;

                try {
                    host = new java.net.URL(url)
                            .getHost().toLowerCase();
                } catch (Exception e) {
                    host = url;
                }

                Integer urutan = urutanSitus.get(host);
                urutan = urutan == null ? 0 : urutan + 1;

                urutanSitus.put(host, urutan);
                jeda = Math.min(urutan * JEDA_PER_SITUS_MS, 5000);
            }

            pool.execute(new ScraperTask(
                    url,
                    kataKunci,
                    penampung,
                    jeda,
                    berkas == null ? null : berkas.get(url),
                    berkas != null
            ));
        }

        boolean selesai = penampung.tungguSemuaSelesai(
                BATAS_TUNGGU_MS
        );

        List<HasilScrape> semuaHasil = penampung.ambilSemua();

        if (!selesai) {
            Set<String> sudahDiproses = new HashSet<>();

            for (HasilScrape h : semuaHasil) {
                sudahDiproses.add(h.getUrl());
            }

            for (String url : daftarUrl) {
                if (!sudahDiproses.contains(url)) {
                    HasilScrape gagal = new HasilScrape(url);
                    gagal.setError("Waktu pemindaian habis.");
                    semuaHasil.add(gagal);
                }
            }
        }

        long durasi = System.currentTimeMillis() - mulai;

        String isiLaporan = ReportWriter.buatIsi(
                semuaHasil, kataKunci, waktuMulai
        );

        File laporan = ReportWriter.tulisIsi(
                isiLaporan,
                FOLDER_OUTPUT,
                namaPengguna,
                waktuMulai,
                format
        );

        penampung.log("Laporan disimpan: " + laporan.getPath());

        return new Hasil(
                kataKunci,
                semuaHasil,
                laporan,
                isiLaporan,
                waktuMulai,
                durasi,
                jumlahThread
        );
    }
}