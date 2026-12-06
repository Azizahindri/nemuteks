package nemuteks;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.*;

/**
 * Titik masuk (SATU-SATUNYA method main) aplikasi NemuTeks.
 *
 * Cara pakai:
 *   1) GUI (default)          : java -cp bin nemuteks.Main
 *   2) Konsol interaktif      : java -cp bin nemuteks.Main --cli
 *   3) Konsol dari file URL   : java -cp bin nemuteks.Main --cli "Kecerdasan Buatan" urls.txt
 *   4) Server Komunitas       : java -cp bin nemuteks.Main --server [port]
 *
 * Konsep yang dipakai:
 *   - Multithreading : ExecutorService, 1 tugas per URL (maks 5 thread)  -> MesinPemindai, ScraperTask
 *   - Socket         : HTTP GET ditulis manual di atas java.net.Socket   -> HttpSocketClient
 *   - Stream         : BufferedReader/BufferedWriter/BufferedInputStream -> HttpSocketClient, ReportWriter
 *   - Sinkronisasi   : synchronized + wait()/notifyAll() pada SATU objek -> PenampungHasil
 */
public class Main {

    private static final int MAKS_THREAD = 5;

    public static void main(String[] args) throws Exception {
        // Matikan log internal library PDFBox agar terminal tetap bersih
        System.setProperty("org.apache.commons.logging.Log", "org.apache.commons.logging.impl.NoOpLog");
        if (args.length > 0 && args[0].equalsIgnoreCase("--server")) {
            // Server Komunitas: java -cp ... nemuteks.Main --server [port]
            int port = args.length > 1 ? Integer.parseInt(args[1]) : nemuteks.jaringan.Protokol.PORT_BAWAAN;
            new nemuteks.jaringan.ServerNemuTeks(port, new File("komunitas")).jalankan();
        } else if (args.length > 0 && args[0].equalsIgnoreCase("--cli")) {
            jalankanKonsol(Arrays.copyOfRange(args, 1, args.length));
        } else {
            nemuteks.gui.NemuTeksApp.buka();   // tanpa argumen -> buka jendela GUI
        }
    }

    /** Versi konsol (CLI). */
    private static void jalankanKonsol(String[] args) throws Exception {
        System.out.println("==================================================");
        System.out.println("  NemuTeks - Multi-Threaded Web Scraper & Search  ");
        System.out.println("==================================================");

        String kataKunci;
        List<String> daftarUrl;

        if (args.length >= 2) {
            kataKunci = args[0].trim();
            daftarUrl = bacaFileUrl(new File(args[1]));
        } else {
            Scanner in = new Scanner(System.in, "UTF-8");
            System.out.print("Masukkan kata kunci : ");
            kataKunci = in.hasNextLine() ? in.nextLine().trim() : "";

            System.out.println("Masukkan URL atau path file (PDF/TXT/HTML) satu per baris, ENTER kosong untuk selesai.");
            System.out.println("Atau ketik nama file .txt berisi daftar sumber, mis. urls.txt.");
            daftarUrl = new ArrayList<String>();
            while (true) {
                System.out.print("Sumber #" + (daftarUrl.size() + 1) + " : ");
                if (!in.hasNextLine()) break;
                String baris = in.nextLine().trim();
                if (baris.isEmpty()) break;
                if (baris.toLowerCase().endsWith(".txt") && !baris.startsWith("http") && new File(baris).isFile()) {
                    daftarUrl.addAll(bacaFileUrl(new File(baris)));
                    break;
                }
                daftarUrl.add(baris);
            }
        }

        daftarUrl = MesinPemindai.validasiUrl(daftarUrl);
        if (kataKunci.isEmpty() || daftarUrl.isEmpty()) {
            System.out.println("\nKata kunci dan minimal 1 URL/file wajib diisi. Program berhenti.");
            return;
        }
        System.out.println();

        MesinPemindai.Hasil hasil = MesinPemindai.jalankan(kataKunci, daftarUrl, MAKS_THREAD,
                new PemindaiListener() {
                    public void onLog(String pesan) {
                        System.out.println(pesan + "\n");
                    }
                    public void onMulai(String url, String thread) {
                        System.out.println("  [" + thread + "] Mulai memindai : " + url);
                    }
                    public void onSelesai(HasilScrape h, int selesai, int total) {
                        System.out.println("  [" + h.getNamaThread() + "] Selesai (" + h.getDurasiMs() + " ms) : "
                                + h.getUrl() + (h.isBerhasil() ? " -> " + h.getFrekuensi() + " kecocokan" : " -> GAGAL"));
                        System.out.println("  [Penampung] Progres: " + selesai + "/" + total + " URL selesai");
                    }
                });

        System.out.println("================ SELESAI ================");
        System.out.println("Total waktu      : " + hasil.durasiMs + " ms");
        System.out.println("Sumber dipindai  : " + hasil.semua.size());
        System.out.println("Sumber relevan   : " + hasil.relevan.size());
        System.out.println("Laporan disimpan : " + hasil.fileLaporan.getPath());
        System.out.println("=========================================");
    }

    public static List<String> bacaFileUrl(File file) throws Exception {
        List<String> hasil = new ArrayList<String>();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), Charset.forName("UTF-8")))) {
            String baris;
            while ((baris = r.readLine()) != null) {
                baris = baris.trim();
                if (!baris.isEmpty() && !baris.startsWith("#")) hasil.add(baris);
            }
        }
        return hasil;
    }
}
