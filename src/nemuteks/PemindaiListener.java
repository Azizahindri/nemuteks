package nemuteks;

/**
 * Pendengar (listener) kejadian selama pemindaian.
 * Dipakai oleh tampilan konsol (Main) maupun GUI (nemuteks.gui.NemuTeksApp).
 *
 * PENTING: method ini dipanggil dari dalam blok synchronized PenampungHasil.
 * Implementasi tidak boleh memblokir atau mengambil lock lain
 * (GUI cukup memakai SwingUtilities.invokeLater, yang tidak menunggu).
 */
public interface PemindaiListener {

    /** Pesan log umum. */
    void onLog(String pesan);

    /** Sebuah thread mulai memindai sebuah URL. */
    void onMulai(String url, String namaThread);

    /** Sebuah URL selesai diproses (berhasil atau gagal). */
    void onSelesai(HasilScrape hasil, int jumlahSelesai, int total);
}
