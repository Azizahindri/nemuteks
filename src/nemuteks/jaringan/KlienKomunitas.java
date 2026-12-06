package nemuteks.jaringan;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sisi APLIKASI (klien) untuk tersambung ke Server Komunitas.
 *
 * Alur thread di klien:
 *  - Thread "Penerima"  : terus membaca pesan dari server (termasuk notifikasi yang datang
 *                         tanpa diminta) lalu meneruskannya ke Pendengar.
 *  - Thread "Pengirim"  : satu-satunya yang menulis ke socket. Permintaan dari tampilan
 *                         dimasukkan ke sini, jadi tampilan tidak pernah macet menunggu jaringan.
 */
public class KlienKomunitas implements Closeable {

    /** Kejadian dari server. Dipanggil dari thread Penerima (GUI wajib memakai invokeLater). */
    public interface Pendengar {
        void daftar(List<EntriKomunitas.Ringkas> daftar);
        void entri(EntriKomunitas entri);
        void entriBaru(EntriKomunitas.Ringkas entri);
        void online(List<String> nama);
        void dibagikan(int id);
        void galat(String pesan);
        void terputus(String alasan);
    }

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final ExecutorService pengirim;
    private volatile boolean ditutup = false;

    public final String host;
    public final int port;
    public final int idSesi;
    public final String nama;        // nama yang dipakai server (bisa berbeda bila nama sudah dipakai)
    public final int jumlahEntri;

    private KlienKomunitas(Socket socket, DataInputStream in, DataOutputStream out, String host, int port,
                           int idSesi, String nama, int jumlahEntri) {
        this.socket = socket;
        this.in = in;
        this.out = out;
        this.host = host;
        this.port = port;
        this.idSesi = idSesi;
        this.nama = nama;
        this.jumlahEntri = jumlahEntri;
        this.pengirim = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "Pengirim");
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Menyambung ke server, mengirim HALO, menunggu SAMBUT, lalu menyalakan thread Penerima.
     * Dipanggil dari thread latar (bukan dari tampilan), karena bisa menunggu beberapa detik.
     */
    public static KlienKomunitas sambung(String host, int port, String nama, Pendengar pendengar) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), 6000);   // ---- SOCKET ke server ----
            socket.setSoTimeout(8000);
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));

            Protokol.kirimFrame(out, new Protokol.Frame(Protokol.HALO).teks(Protokol.VERSI).teks(nama).selesai());

            DataInputStream d = Protokol.buka(Protokol.bacaFrame(in));
            byte tipe = d.readByte();
            if (tipe == Protokol.GALAT) throw new IOException(Protokol.bacaTeks(d));
            if (tipe != Protokol.SAMBUT) throw new IOException("Balasan server tidak dikenal");
            int idSesi = d.readInt();
            String namaDipakai = Protokol.bacaTeks(d);
            int jumlahEntri = d.readInt();

            socket.setSoTimeout(0);   // setelah tersambung, menunggu notifikasi tanpa batas waktu
            KlienKomunitas k = new KlienKomunitas(socket, in, out, host, port, idSesi, namaDipakai, jumlahEntri);
            k.mulaiPenerima(pendengar);
            return k;
        } catch (IOException e) {
            try { socket.close(); } catch (IOException ignored) { }
            throw e;
        }
    }

    private void mulaiPenerima(final Pendengar p) {
        Thread penerima = new Thread(() -> {
            String alasan = "Koneksi ke server terputus";
            try {
                while (!ditutup) {
                    DataInputStream d = Protokol.buka(Protokol.bacaFrame(in));
                    byte tipe = d.readByte();
                    switch (tipe) {
                        case Protokol.DAFTAR: {
                            int n = d.readInt();
                            List<EntriKomunitas.Ringkas> daftar = new ArrayList<EntriKomunitas.Ringkas>();
                            for (int i = 0; i < n; i++) daftar.add(Protokol.bacaRingkas(d));
                            p.daftar(daftar);
                            break;
                        }
                        case Protokol.ENTRI:      p.entri(Protokol.bacaEntri(d)); break;
                        case Protokol.ENTRI_BARU: p.entriBaru(Protokol.bacaRingkas(d)); break;
                        case Protokol.ONLINE:     p.online(Protokol.bacaDaftarNama(d)); break;
                        case Protokol.BAGIKAN_OK: p.dibagikan(d.readInt()); break;
                        case Protokol.GALAT:      p.galat(Protokol.bacaTeks(d)); break;
                        default: break;   // pesan dari versi server yang lebih baru: abaikan
                    }
                }
            } catch (IOException e) {
                if (ditutup) alasan = null;
            } finally {
                if (alasan != null && !ditutup) p.terputus(alasan);   // tidak dilaporkan bila kita sendiri yang menutup
                pengirim.shutdownNow();
            }
        }, "Penerima");
        penerima.setDaemon(true);
        penerima.start();
    }

    // ------------------------------------------------------------------
    //  Permintaan ke server (dikirim lewat thread Pengirim)
    // ------------------------------------------------------------------

    public void mintaDaftar()      { kirim(Protokol.MINTA_DAFTAR, null, 0); }
    public void mintaEntri(int id) { kirim(Protokol.MINTA_ENTRI, null, id); }

    public void bagikan(final EntriKomunitas e) {
        jalankan(() -> {
            Protokol.Frame f = new Protokol.Frame(Protokol.BAGIKAN);
            Protokol.tulisEntri(f.out, e);
            Protokol.kirimFrame(out, f.selesai());
        });
    }

    private void kirim(final byte tipe, final String teks, final int angka) {
        jalankan(() -> {
            Protokol.Frame f = new Protokol.Frame(tipe);
            if (tipe == Protokol.MINTA_ENTRI) f.angka(angka);
            if (teks != null) f.teks(teks);
            Protokol.kirimFrame(out, f.selesai());
        });
    }

    private interface Tugas { void lakukan() throws IOException; }

    private void jalankan(final Tugas t) {
        if (ditutup || pengirim.isShutdown()) return;
        pengirim.execute(() -> {
            try { t.lakukan(); } catch (IOException ignored) { /* Penerima akan melaporkan terputus */ }
        });
    }

    public boolean tersambung() {
        return !ditutup && !socket.isClosed() && !pengirim.isShutdown();
    }

    /** Pamit ke server lalu menutup koneksi. */
    @Override
    public void close() {
        if (ditutup) return;
        ditutup = true;
        try {
            pengirim.submit(() -> {
                try { Protokol.kirimFrame(out, new Protokol.Frame(Protokol.KELUAR).selesai()); } catch (IOException ignored) { }
                return null;
            }).get(1500, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (Exception ignored) { }
        pengirim.shutdownNow();
        try { socket.close(); } catch (IOException ignored) { }
    }
}
