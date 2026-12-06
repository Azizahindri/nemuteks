package nemuteks;

import java.util.*;

/**
 * Pembuat "Ringkasan Isi" dengan metode EKSTRAKTIF.
 *
 * Program tidak mengarang kalimat baru, melainkan MEMILIH 2-3 kalimat asli
 * dari halaman yang paling mewakili isi halaman DAN paling terkait kata kunci.
 *
 * Langkah:
 *  1. Jika meta description ada dan memuat kata kunci -> langsung dipakai.
 *  2. Pecah teks bersih menjadi kalimat.
 *  3. Hitung frekuensi kata penting (tanpa stopword) di seluruh halaman.
 *  4. Beri skor tiap kalimat:
 *       +3  jika kalimat memuat kata kunci
 *       +1  untuk setiap kata penting yang sering muncul (>= 3x) di halaman
 *       +1  jika kalimat berada di 20% awal halaman
 *  5. Ambil 3 kalimat skor tertinggi, susun ulang sesuai urutan asli.
 */
public class Summarizer {

    private static final int JUMLAH_KALIMAT = 3;
    private static final int MAKS_KARAKTER = 300;

    private static final Set<String> STOPWORDS = new HashSet<String>(Arrays.asList(
        // Indonesia
        "yang", "dan", "di", "ke", "dari", "ini", "itu", "untuk", "dengan", "pada", "adalah",
        "dalam", "akan", "juga", "atau", "tidak", "sebagai", "oleh", "karena", "bisa", "dapat",
        "ada", "lebih", "telah", "sudah", "para", "agar", "saat", "serta", "kini", "secara",
        "bahwa", "namun", "tersebut", "mereka", "kami", "kita", "saya", "anda", "ia", "dia",
        "hingga", "antara", "jika", "maka", "seperti", "masih", "hanya", "banyak", "setiap",
        "yaitu", "yakni", "pun", "lalu", "kemudian", "mulai", "sangat", "semakin", "tentang",
        // Inggris
        "the", "and", "of", "to", "in", "a", "an", "is", "are", "for", "on", "with", "as",
        "by", "it", "this", "that", "be", "or", "from", "at", "was", "were", "has", "have"
    ));

    public static String buatRingkasan(String teks, String metaDeskripsi, String kataKunci) {

        // Langkah 1: meta description yang relevan
        if (metaDeskripsi.length() >= 50 && PencariKata.ada(metaDeskripsi, kataKunci)) {
            return potong(metaDeskripsi);
        }

        // Langkah 2: pecah menjadi kalimat
        List<String> kalimat = pecahKalimat(teks);
        if (kalimat.isEmpty()) {
            return metaDeskripsi.isEmpty() ? "(Teks halaman terlalu pendek untuk diringkas)" : potong(metaDeskripsi);
        }

        // Langkah 3: frekuensi kata penting
        Map<String, Integer> frek = new HashMap<String, Integer>();
        for (String k : kalimat) {
            for (String kata : tokenisasi(k)) {
                Integer f = frek.get(kata);
                frek.put(kata, f == null ? 1 : f + 1);
            }
        }

        // Langkah 4: skor tiap kalimat
        final double[] skor = new double[kalimat.size()];
        for (int i = 0; i < kalimat.size(); i++) {
            String k = kalimat.get(i);
            double s = 0;
            if (PencariKata.ada(k, kataKunci)) s += 3;
            Set<String> unik = new HashSet<String>(tokenisasi(k));
            for (String kata : unik) {
                Integer f = frek.get(kata);
                if (f != null && f >= 3) s += 1;
            }
            if (i < kalimat.size() * 0.2) s += 1;
            skor[i] = s;
        }

        // Langkah 5: ambil kalimat terbaik, urutkan kembali sesuai posisi asli
        List<Integer> indeks = new ArrayList<Integer>();
        for (int i = 0; i < kalimat.size(); i++) indeks.add(i);
        Collections.sort(indeks, new Comparator<Integer>() {
            public int compare(Integer a, Integer b) { return Double.compare(skor[b], skor[a]); }
        });
        List<Integer> terpilih = new ArrayList<Integer>(indeks.subList(0, Math.min(JUMLAH_KALIMAT, indeks.size())));
        Collections.sort(terpilih);

        StringBuilder sb = new StringBuilder();
        for (int i : terpilih) sb.append(kalimat.get(i)).append(' ');
        return potong(sb.toString().trim());
    }

    /** Memecah teks menjadi kalimat dengan panjang wajar (40-400 karakter). */
    private static List<String> pecahKalimat(String teks) {
        List<String> hasil = new ArrayList<String>();
        for (String baris : teks.split("\n")) {
            for (String k : baris.split("(?<=[.!?])\\s+")) {
                k = k.trim();
                if (k.length() >= 40 && k.length() <= 400 && k.split("\\s+").length >= 6) {
                    hasil.add(k);
                }
            }
        }
        // Judul & heading biasanya tidak diakhiri tanda baca. Lewati jika kalimat utuh masih cukup.
        List<String> utuh = new ArrayList<String>();
        for (String k : hasil) if (k.matches(".*[.!?][\"'\u201D)]?$")) utuh.add(k);
        return utuh.size() >= 2 ? utuh : hasil;
    }

    private static List<String> tokenisasi(String kalimat) {
        List<String> kata = new ArrayList<String>();
        for (String w : kalimat.toLowerCase().split("[^\\p{L}\\p{N}]+")) {
            if (w.length() > 2 && !STOPWORDS.contains(w)) kata.add(w);
        }
        return kata;
    }

    private static String potong(String s) {
        if (s.length() <= MAKS_KARAKTER) return s;
        int batas = s.lastIndexOf(' ', MAKS_KARAKTER);
        return s.substring(0, batas > 0 ? batas : MAKS_KARAKTER) + "...";
    }
}
