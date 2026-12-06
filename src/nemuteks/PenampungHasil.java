package nemuteks;

import java.util.ArrayList;
import java.util.List;

/**
 * SATU-SATUNYA objek bersama (shared resource) di program ini.
 *
 * Semua thread pemindai menyetor hasilnya ke sini, dan thread koordinator
 * menunggu di sini sampai semua pemindai selesai.
 *
 * Sinkronisasi:
 *  - Semua method memakai "synchronized" pada objek yang sama (satu monitor/lock),
 *    jadi hanya satu thread yang boleh mengubah data pada satu waktu.
 *  - Thread koordinator memanggil wait() selama hasil belum lengkap.
 *  - Setiap thread pemindai memanggil notifyAll() setelah menyetor hasil,
 *    sehingga koordinator bangun dan mengecek ulang kondisinya.
 *
 * Kenapa tidak mungkin deadlock?
 *  Deadlock butuh minimal DUA lock yang saling ditunggu (A pegang lock-1 menunggu
 *  lock-2, B pegang lock-2 menunggu lock-1). Program ini sengaja distruktur agar
 *  hanya ada SATU lock (objek ini), sehingga syarat "circular wait" tidak pernah
 *  bisa terjadi. Listener GUI juga tidak mengambil lock (hanya invokeLater).
 *  Selain itu wait() melepas lock saat menunggu, dan ada batas waktu (timeout).
 */
public class PenampungHasil {

    private final List<HasilScrape> daftarHasil = new ArrayList<HasilScrape>();
    private final int totalTugas;
    private final PemindaiListener listener;
    private int jumlahSelesai = 0;

    public PenampungHasil(int totalTugas, PemindaiListener listener) {
        this.totalTugas = totalTugas;
        this.listener = listener;
    }

    /** Dicatat oleh thread pemindai saat mulai memproses sebuah URL. */
    public synchronized void mulai(String url, String namaThread) {
        listener.onMulai(url, namaThread);
    }

    /** Dipanggil oleh thread pemindai (PRODUCER) setelah satu URL selesai. */
    public synchronized void setor(HasilScrape hasil) {
        daftarHasil.add(hasil);
        jumlahSelesai++;
        listener.onSelesai(hasil, jumlahSelesai, totalTugas);
        notifyAll(); // bangunkan thread yang sedang wait()
    }

    /**
     * Dipanggil oleh thread koordinator (CONSUMER). Menunggu sampai semua URL
     * selesai atau batas waktu habis. Mengembalikan true jika semua selesai.
     */
    public synchronized boolean tungguSemuaSelesai(long timeoutMs) throws InterruptedException {
        long batas = System.currentTimeMillis() + timeoutMs;
        while (jumlahSelesai < totalTugas) {          // selalu cek ulang dalam loop
            long sisa = batas - System.currentTimeMillis();
            if (sisa <= 0) return false;              // timeout, jangan menunggu selamanya
            wait(sisa);                               // melepas lock selama menunggu
        }
        return true;
    }

    /** Log berurutan agar output antar-thread tidak bertumpuk. */
    public synchronized void log(String pesan) {
        listener.onLog(pesan);
    }

    /** Salinan hasil, supaya data asli tidak diubah dari luar tanpa lock. */
    public synchronized List<HasilScrape> ambilSemua() {
        return new ArrayList<HasilScrape>(daftarHasil);
    }
}
