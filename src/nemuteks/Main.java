package nemuteks;

import java.io.*;
import java.nio.charset.Charset;
import java.util.*;

public class Main {

    private static final int MAKS_THREAD = 5;

    public static void main(String[] args) throws Exception {
        System.setProperty(
                "org.apache.commons.logging.Log",
                "org.apache.commons.logging.impl.NoOpLog"
        );

        if (args.length > 0 && args[0].equalsIgnoreCase("--server")) {
            int port = args.length > 1
                    ? Integer.parseInt(args[1])
                    : nemuteks.jaringan.Protokol.PORT_BAWAAN;

            new nemuteks.jaringan.ServerNemuTeks(
                    port, new File("komunitas")
            ).jalankan();

        } else if (args.length > 0 && args[0].equalsIgnoreCase("--cli")) {
            jalankanKonsol(Arrays.copyOfRange(args, 1, args.length));

        } else {
            nemuteks.gui.NemuTeksApp.buka();
        }
    }

    private static void jalankanKonsol(String[] args) throws Exception {
        Scanner input = new Scanner(System.in, "UTF-8");

        System.out.println("======================================");
        System.out.println("       NemuTeks - Web Scraper");
        System.out.println("======================================");

        String kataKunci;
        List<String> daftarUrl;
        ReportWriter.Format format;

        if (args.length >= 2) {
            kataKunci = args[0].trim();
            daftarUrl = bacaFileUrl(new File(args[1]));

            format = args.length >= 3
                    && args[2].equalsIgnoreCase("docx")
                    ? ReportWriter.Format.DOCX
                    : ReportWriter.Format.PDF;

        } else {
            System.out.print("Kata kunci: ");
            kataKunci = input.nextLine().trim();

            System.out.println("Masukkan URL atau path file.");
            System.out.println("Satu sumber per baris. ENTER kosong untuk selesai.");

            daftarUrl = new ArrayList<>();

            while (true) {
                System.out.print("Sumber: ");

                String sumber = input.nextLine().trim();

                if (sumber.isEmpty()) break;

                if (sumber.toLowerCase().endsWith(".txt")
                        && !sumber.startsWith("http")
                        && new File(sumber).isFile()) {
                    daftarUrl.addAll(bacaFileUrl(new File(sumber)));
                    break;
                }

                daftarUrl.add(sumber);
            }

            System.out.print("Format laporan [PDF/DOCX]: ");
            String pilihan = input.nextLine().trim();

            format = pilihan.equalsIgnoreCase("docx")
                    ? ReportWriter.Format.DOCX
                    : ReportWriter.Format.PDF;
        }

        daftarUrl = MesinPemindai.validasiUrl(daftarUrl);

        if (kataKunci.isEmpty() || daftarUrl.isEmpty()) {
            System.out.println("Kata kunci dan sumber wajib diisi.");
            return;
        }

        System.out.println();
        System.out.println("Memulai pemindaian...");

        MesinPemindai.Hasil hasil = MesinPemindai.jalankan(
                kataKunci,
                daftarUrl,
                MAKS_THREAD,
                format,
                new PemindaiListener() {

                    public void onLog(String pesan) {
                        System.out.println(pesan);
                    }

                    public void onMulai(String url, String thread) {
                        System.out.println(
                                "[" + thread + "] Memindai: " + url
                        );
                    }

                    public void onSelesai(
                            HasilScrape h, int selesai, int total) {

                        System.out.println(
                                "[" + h.getNamaThread() + "] "
                                + selesai + "/" + total
                                + " selesai: " + h.getUrl()
                        );
                    }
                }
        );

        System.out.println();
        System.out.println("============== SELESAI ==============");
        System.out.println("Total sumber : " + hasil.semua.size());
        System.out.println("Relevan      : " + hasil.relevan.size());
        System.out.println("Durasi       : " + hasil.durasiMs + " ms");
        System.out.println("Laporan      : " + hasil.fileLaporan.getPath());
        System.out.println("=====================================");
    }

    public static List<String> bacaFileUrl(File file) throws Exception {
        List<String> hasil = new ArrayList<>();

        try (BufferedReader pembaca = new BufferedReader(
                new InputStreamReader(
                        new FileInputStream(file),
                        Charset.forName("UTF-8")
                ))) {

            String baris;

            while ((baris = pembaca.readLine()) != null) {
                baris = baris.trim();

                if (!baris.isEmpty() && !baris.startsWith("#")) {
                    hasil.add(baris);
                }
            }
        }

        return hasil;
    }
}