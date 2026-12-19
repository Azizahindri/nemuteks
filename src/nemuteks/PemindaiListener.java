package nemuteks;
public interface PemindaiListener {

    void onLog(String pesan);

    void onMulai(String url, String namaThread);

    void onSelesai(HasilScrape hasil, int jumlahSelesai, int total);
}
