package nemuteks;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Menulis laporan ringkasan ke file .txt menggunakan BufferedWriter.
 */
public class ReportWriter {

    private static final int LEBAR = 68;
    private static final String GARIS_TEBAL = ulang('=', LEBAR);
    private static final String GARIS_TIPIS = ulang('-', LEBAR);
    private static final Locale ID = new Locale("id", "ID");

    public static File tulis(List<HasilScrape> semua, String kataKunci, Date waktu, File folder) throws Exception {
        return tulis(semua, kataKunci, waktu, folder, null);
    }

    /**
     * Nama file dibuat unik: laporan_[nama_]YYYYMMDD_HHMMSS.txt, ditambah _2, _3, ... jika sudah ada.
     * createNewFile() bersifat atomik, jadi dua thread/klien yang menulis di detik yang sama
     * tidak akan menimpa file satu sama lain.
     */
    public static File buatFileUnik(File folder, String namaPengguna, Date waktu) throws java.io.IOException {
        String awalan = "laporan_";
        if (namaPengguna != null && !namaPengguna.trim().isEmpty()) {
            String aman = namaPengguna.trim().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
            if (!aman.isEmpty()) awalan += aman + "_";
        }
        String dasar = awalan + new SimpleDateFormat("yyyyMMdd_HHmmss").format(waktu);
        File f = new File(folder, dasar + ".txt");
        for (int i = 2; !f.createNewFile(); i++) {
            f = new File(folder, dasar + "_" + i + ".txt");
        }
        return f;
    }

    public static File tulis(List<HasilScrape> semua, String kataKunci, Date waktu, File folder,
                             String namaPengguna) throws Exception {
        List<HasilScrape> relevan = new ArrayList<HasilScrape>();
        List<HasilScrape> tidakRelevan = new ArrayList<HasilScrape>();
        List<HasilScrape> gagal = new ArrayList<HasilScrape>();
        for (HasilScrape h : semua) {
            if (!h.isBerhasil()) gagal.add(h);
            else if (h.isRelevan()) relevan.add(h);
            else tidakRelevan.add(h);
        }
        // Ranking: frekuensi terbanyak di atas
        Collections.sort(relevan, new Comparator<HasilScrape>() {
            public int compare(HasilScrape a, HasilScrape b) { return b.getFrekuensi() - a.getFrekuensi(); }
        });

        if (!folder.exists()) folder.mkdirs();
        File file = buatFileUnik(folder, namaPengguna, waktu);
        NumberFormat angka = NumberFormat.getIntegerInstance(ID);

        try (BufferedWriter w = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), Charset.forName("UTF-8")))) {

            w.write(GARIS_TEBAL); w.newLine();
            w.write(tengah("LAPORAN HASIL AGREGASI & PENCARIAN WEB")); w.newLine();
            w.write(GARIS_TEBAL); w.newLine();
            w.write("Kata Kunci Dicari : \"" + kataKunci + "\""); w.newLine();
            w.write("Waktu Eksekusi    : " + formatWaktu(waktu)); w.newLine();
            w.write("Total Dipindai    : " + semua.size() + " sumber (URL/file)"); w.newLine();
            w.write("Sumber Relevan    : " + relevan.size() + " sumber (Ditemukan kecocokan)"); w.newLine();
            if (!gagal.isEmpty()) {
                w.write("Sumber Gagal      : " + gagal.size() + " sumber"); w.newLine();
            }
            w.write(GARIS_TEBAL); w.newLine();
            w.newLine();

            if (relevan.isEmpty()) {
                w.write("Tidak ada sumber yang memuat kata kunci \"" + kataKunci + "\"."); w.newLine();
                w.newLine();
            }

            int no = 1;
            for (HasilScrape h : relevan) {
                String label = "[" + no + "] RANKING #" + no + (no == 1 ? " (Paling Relevan)" : "");
                w.write(label); w.newLine();
                w.write("• Judul Halaman : " + h.getJudul()); w.newLine();
                w.write((h.isLokal() ? "• File Sumber   : " : "• URL Sumber    : ") + h.getUrl()); w.newLine();
                w.write("• Jenis         : " + h.getJenis()
                        + (h.getHalaman() > 0 ? " (" + h.getHalaman() + " halaman)" : "")); w.newLine();
                w.write("• Frekuensi     : Ditemukan " + h.getFrekuensi() + " kali"); w.newLine();
                w.write("• Ukuran Teks   : " + angka.format(h.getUkuranTeks())
                        + " karakter " + ("HTML".equals(h.getJenis()) ? "(bersih dari tag HTML)" : "(hasil ekstraksi teks)")); w.newLine();
                w.write(bungkus("• Cuplikan Teks : ", "\"" + h.getCuplikan() + "\"")); w.newLine();
                w.write(bungkus("• Ringkasan Isi : ", h.getRingkasan())); w.newLine();
                w.write(GARIS_TIPIS); w.newLine();
                w.newLine();
                no++;
            }

            if (!tidakRelevan.isEmpty()) {
                w.write("SUMBER TIDAK RELEVAN (kata kunci tidak ditemukan):"); w.newLine();
                for (HasilScrape h : tidakRelevan) {
                    w.write("  x " + h.getUrl()); w.newLine();
                }
                w.newLine();
            }
            if (!gagal.isEmpty()) {
                w.write("SUMBER GAGAL DIBACA:"); w.newLine();
                for (HasilScrape h : gagal) {
                    w.write("  ! " + h.getUrl() + "  (" + h.getError() + ")"); w.newLine();
                }
                w.newLine();
            }

            w.write(GARIS_TEBAL); w.newLine();
            w.write(tengah("Dibuat otomatis oleh NemuTeks")); w.newLine();
            w.write(GARIS_TEBAL); w.newLine();
        }
        return file;
    }

    private static String formatWaktu(Date waktu) {
        String tgl = new SimpleDateFormat("d MMMM yyyy, HH:mm", ID).format(waktu);
        int offsetJam = TimeZone.getDefault().getOffset(waktu.getTime()) / 3600000;
        String zona;
        switch (offsetJam) {
            case 7:  zona = "WIB";  break;
            case 8:  zona = "WITA"; break;
            case 9:  zona = "WIT";  break;
            default: zona = TimeZone.getDefault().getID();
        }
        return tgl + " " + zona;
    }

    /** Membungkus teks panjang agar baris berikutnya menjorok sejajar label. */
    private static String bungkus(String label, String teks) {
        String indent = ulang(' ', label.length());
        StringBuilder sb = new StringBuilder(label);
        int panjangBaris = label.length();
        for (String kata : teks.split(" ")) {
            if (panjangBaris + kata.length() + 1 > LEBAR + 4 && panjangBaris > label.length()) {
                sb.append('\n').append(indent);
                panjangBaris = indent.length();
            } else if (panjangBaris > label.length()) {
                sb.append(' ');
                panjangBaris++;
            }
            sb.append(kata);
            panjangBaris += kata.length();
        }
        return sb.toString().replace("\n", System.lineSeparator());
    }

    private static String tengah(String s) {
        int kiri = Math.max(0, (LEBAR - s.length()) / 2);
        return ulang(' ', kiri) + s;
    }

    private static String ulang(char c, int n) {
        char[] arr = new char[n];
        Arrays.fill(arr, c);
        return new String(arr);
    }
}
