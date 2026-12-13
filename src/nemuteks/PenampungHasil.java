package nemuteks;

import java.util.ArrayList;
import java.util.List;

// satu satunya obj bersama
public class PenampungHasil {

    private final List<HasilScrape> daftarHasil = new ArrayList<HasilScrape>();
    private final int totalTugas;
    private final PemindaiListener listener;
    private int jumlahSelesai = 0;

    public PenampungHasil(int totalTugas, PemindaiListener listener) {
        this.totalTugas = totalTugas;
        this.listener = listener;
    }

    public synchronized void mulai(String url, String namaThread) {
        listener.onMulai(url, namaThread);
    }

    public synchronized void setor(HasilScrape hasil) {
        daftarHasil.add(hasil);
        jumlahSelesai++;
        listener.onSelesai(hasil, jumlahSelesai, totalTugas);
        notifyAll(); 
    }

    public synchronized boolean tungguSemuaSelesai(long timeoutMs) throws InterruptedException {
        long batas = System.currentTimeMillis() + timeoutMs;
        while (jumlahSelesai < totalTugas) {          
            long sisa = batas - System.currentTimeMillis();
            if (sisa <= 0) return false;              
            wait(sisa);                               
        }
        return true;
    }

    public synchronized void log(String pesan) {
        listener.onLog(pesan);
    }

    public synchronized List<HasilScrape> ambilSemua() {
        return new ArrayList<HasilScrape>(daftarHasil);
    }
}
