package nemuteks;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pencocokan kata kunci sebagai KATA UTUH, tidak peka huruf besar/kecil.
 *
 *  - "buatan" cocok dengan "Buatan," atau "(buatan)", tetapi TIDAK dengan "buatannya".
 *  - Frasa "Kecerdasan Buatan" tetap cocok walau di teks dipisah spasi ganda
 *    atau pergantian baris ("Kecerdasan\nBuatan").
 *
 * Dipakai bersama oleh penghitung frekuensi, cuplikan, ringkasan, dan stabilo di GUI,
 * supaya aturannya konsisten di semua tempat.
 */
public final class PencariKata {

    private PencariKata() { }

    /**
     * Membuat pola regex: kata kunci tidak boleh diapit huruf/angka lain,
     * dan spasi di antara kata boleh lebih dari satu (termasuk baris baru).
     */
    public static Pattern pola(String kataKunci) {
        String[] kata = kataKunci.trim().split("\\s+");
        StringBuilder sb = new StringBuilder("(?<![\\p{L}\\p{N}])");   // sebelum: bukan huruf/angka
        for (int i = 0; i < kata.length; i++) {
            if (i > 0) sb.append("[\\s\\u00A0]+");                    // jarak antar-kata dalam frasa
            sb.append(Pattern.quote(kata[i]));
        }
        sb.append("(?![\\p{L}\\p{N}])");                                // sesudah: bukan huruf/angka
        return Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    /** Jumlah kemunculan kata kunci di dalam teks. */
    public static int hitung(String teks, String kataKunci) {
        if (kataKunci.trim().isEmpty()) return 0;
        Matcher m = pola(kataKunci).matcher(teks);
        int jumlah = 0;
        while (m.find()) jumlah++;
        return jumlah;
    }

    /** Apakah kata kunci muncul minimal sekali. */
    public static boolean ada(String teks, String kataKunci) {
        return !kataKunci.trim().isEmpty() && pola(kataKunci).matcher(teks).find();
    }
}
