package nemuteks;
public interface PemindaiListener {

    // pesan log umum
    void onLog(String pesan);

    // Sebuah thread mulai memindai sebuah URL
    void onMulai(String url, String namaThread);

    // Sebuah URL selesai diproses (berhasil atau gagal
    void onSelesai(HasilScrape hasil, int jumlahSelesai, int total);
}
