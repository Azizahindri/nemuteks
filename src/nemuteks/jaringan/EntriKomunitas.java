package nemuteks.jaringan;

import nemuteks.HasilScrape;

import java.util.ArrayList;
import java.util.List;

/**
 * Satu hasil pindai yang dibagikan seorang pengguna ke Komunitas.
 */
public class EntriKomunitas {

    public int id;                     // diberikan server
    public String pembagi = "";        // nama pengguna yang membagikan (diisi server)
    public long waktuBagi;             // diisi server
    public String kataKunci = "";
    public String catatan = "";
    public long waktuPindai;
    public long durasiMs;
    public int jumlahThread;
    public List<HasilScrape> semua = new ArrayList<HasilScrape>();
    public String laporan = "";        // isi file laporan .txt

    public int jumlahRelevan() {
        int n = 0;
        for (HasilScrape h : semua) if (h.isRelevan()) n++;
        return n;
    }

    /** Ringkasan entri untuk daftar di halaman Komunitas (tanpa isi lengkap). */
    public Ringkas ringkas() {
        Ringkas r = new Ringkas();
        r.id = id;
        r.pembagi = pembagi;
        r.waktuBagi = waktuBagi;
        r.kataKunci = kataKunci;
        r.catatan = catatan;
        r.jumlahDipindai = semua.size();
        r.jumlahRelevan = jumlahRelevan();
        HasilScrape teratas = null;
        for (HasilScrape h : semua) {
            if (h.isRelevan() && (teratas == null || h.getFrekuensi() > teratas.getFrekuensi())) teratas = h;
        }
        r.judulTeratas = teratas == null ? "" : teratas.getJudul();
        return r;
    }

    public static class Ringkas {
        public int id;
        public String pembagi = "";
        public long waktuBagi;
        public String kataKunci = "";
        public String catatan = "";
        public int jumlahDipindai;
        public int jumlahRelevan;
        public String judulTeratas = "";
    }
}
