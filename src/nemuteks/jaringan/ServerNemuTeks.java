package nemuteks.jaringan;

import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * SERVER Komunitas NemuTeks.
 *
 * Alur thread:
 *  - Thread main         : ServerSocket.accept() terus-menerus menunggu pengguna baru.
 *  - Thread "Klien-N"    : satu per pengguna, membaca permintaan pengguna tersebut.
 *  - Thread "Pengirim-N" : satu per pengguna, mengambil pesan dari antrean lalu menulisnya ke socket.
 *
 * Data bersama hanya ada di RuangKomunitas (satu objek synchronized).
 */
public class ServerNemuTeks {

    private static final long BATAS_DIAM_MS = 30 * 60 * 1000;  // putuskan pengguna yang diam 30 menit
    private static final byte[] BERHENTI = new byte[0];          // penanda untuk menghentikan thread pengirim

    private final int port;
    private final RuangKomunitas ruang;
    private final AtomicInteger nomorKlien = new AtomicInteger();

    public ServerNemuTeks(int port, File folderData) {
        this.port = port;
        this.ruang = new RuangKomunitas(folderData);
    }

    public void jalankan() throws IOException {
        int dimuat = ruang.muatDariFile();
        ServerSocket serverSocket = new ServerSocket(port);   // ---- SERVER SOCKET ----
        cetakSambutan(dimuat);

        while (true) {
            Socket socket = serverSocket.accept();            // menunggu pengguna baru tersambung
            int no = nomorKlien.incrementAndGet();
            Thread t = new Thread(new PenanganKlien(socket, no), "Klien-" + no);
            t.start();                                         // satu thread untuk satu pengguna
        }
    }

    // ------------------------------------------------------------------

    /** Melayani satu pengguna dari tersambung sampai keluar. */
    private class PenanganKlien implements Runnable {
        private final Socket socket;
        private final int no;
        private final BlockingQueue<byte[]> antrean = new LinkedBlockingQueue<byte[]>();
        private RuangKomunitas.Sesi sesi;

        PenanganKlien(Socket socket, int no) {
            this.socket = socket;
            this.no = no;
        }

        @Override
        public void run() {
            String alamat = socket.getInetAddress().getHostAddress();
            Thread pengirim = null;
            try {
                socket.setSoTimeout((int) BATAS_DIAM_MS);
                final DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
                final DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));

                // Thread pengirim: satu-satunya yang menulis ke socket pengguna ini
                pengirim = new Thread(() -> {
                    try {
                        while (true) {
                            byte[] frame = antrean.take();
                            if (frame == BERHENTI) break;
                            Protokol.kirimFrame(out, frame);
                        }
                    } catch (Exception ignored) {
                        // koneksi putus: thread penerima akan ikut berhenti
                    }
                }, "Pengirim-" + no);
                pengirim.setDaemon(true);
                pengirim.start();

                // ---- Pesan pertama wajib HALO ----
                DataInputStream halo = Protokol.buka(Protokol.bacaFrame(in));
                if (halo.readByte() != Protokol.HALO || !Protokol.VERSI.equals(Protokol.bacaTeks(halo))) {
                    antrean.offer(Protokol.frameTeks(Protokol.GALAT, "Versi aplikasi tidak cocok dengan server"));
                    return;
                }
                String namaDiminta = Protokol.bacaTeks(halo);
                sesi = ruang.masuk(no, namaDiminta, antrean);   // sekaligus mengirim SAMBUT, DAFTAR, ONLINE
                log(sesi.nama + " tersambung dari " + alamat + "  (online: " + ruang.jumlahOnline() + ")");

                // ---- Melayani permintaan sampai pengguna keluar ----
                while (true) {
                    DataInputStream d = Protokol.buka(Protokol.bacaFrame(in));
                    byte tipe = d.readByte();
                    if (tipe == Protokol.KELUAR) break;

                    switch (tipe) {
                        case Protokol.MINTA_DAFTAR:
                            antrean.offer(ruang.frameDaftar());
                            break;

                        case Protokol.MINTA_ENTRI: {
                            int id = d.readInt();
                            final EntriKomunitas e = ruang.ambil(id);
                            if (e == null) {
                                antrean.offer(Protokol.frameTeks(Protokol.GALAT, "Entri #" + id + " tidak ditemukan"));
                            } else {
                                Protokol.Frame f = new Protokol.Frame(Protokol.ENTRI);
                                Protokol.tulisEntri(f.out, e);
                                antrean.offer(f.selesai());
                            }
                            break;
                        }

                        case Protokol.BAGIKAN: {
                            EntriKomunitas e = Protokol.bacaEntri(d);
                            String salah = periksa(e);
                            if (salah != null) {
                                antrean.offer(Protokol.frameTeks(Protokol.GALAT, salah));
                                break;
                            }
                            e = ruang.bagikan(e, sesi.nama);
                            antrean.offer(new Protokol.Frame(Protokol.BAGIKAN_OK).angka(e.id).selesai());
                            log(sesi.nama + " membagikan \"" + e.kataKunci + "\"  ("
                                    + e.jumlahRelevan() + " dari " + e.semua.size() + " sumber relevan)  -> entri #" + e.id);
                            break;
                        }

                        default:
                            antrean.offer(Protokol.frameTeks(Protokol.GALAT, "Perintah tidak dikenal: " + tipe));
                    }
                }
            } catch (EOFException | SocketException e) {
                // pengguna menutup aplikasi atau koneksi putus
            } catch (SocketTimeoutException e) {
                log("klien #" + no + " diputus karena tidak aktif");
            } catch (Exception e) {
                log("klien #" + no + " error: " + e);
            } finally {
                ruang.keluar(sesi);
                antrean.offer(BERHENTI);
                if (pengirim != null) {
                    try { pengirim.join(2000); } catch (InterruptedException ignored) { }
                }
                try { socket.close(); } catch (IOException ignored) { }
                if (sesi != null) log(sesi.nama + " keluar  (online: " + ruang.jumlahOnline() + ")");
            }
        }

        private String periksa(EntriKomunitas e) {
            if (e.kataKunci == null || e.kataKunci.trim().isEmpty()) return "Kata kunci kosong";
            if (e.semua.isEmpty()) return "Tidak ada hasil untuk dibagikan";
            if (e.jumlahRelevan() == 0) return "Hanya hasil yang punya sumber relevan yang bisa dibagikan";
            if (e.catatan != null && e.catatan.length() > 500) return "Catatan terlalu panjang (maks 500 karakter)";
            return null;
        }
    }

    // ------------------------------------------------------------------

    private static final SimpleDateFormat JAM = new SimpleDateFormat("HH:mm:ss");

    static void log(String pesan) {
        String jam;
        synchronized (JAM) { jam = JAM.format(new Date()); }   // SimpleDateFormat tidak thread-safe
        System.out.println(jam + "  " + pesan);
    }

    private void cetakSambutan(int dimuat) {
        System.out.println("==========================================================");
        System.out.println("  NemuTeks - Server Komunitas");
        System.out.println("==========================================================");
        System.out.println("  Port            : " + port);
        System.out.println("  Entri tersimpan : " + dimuat);
        System.out.println("  Alamat untuk aplikasi pengguna:");
        for (String ip : alamatLokal()) System.out.println("     " + ip + ":" + port);
        System.out.println("     localhost:" + port + "   (dari laptop ini sendiri)");
        System.out.println("  Tekan Ctrl+C untuk mematikan server.");
        System.out.println("==========================================================");
    }

    /** Alamat IPv4 laptop ini di jaringan (Wi-Fi/LAN), supaya pengguna lain tahu harus menyambung ke mana. */
    static List<String> alamatLokal() {
        List<String> hasil = new ArrayList<String>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address) hasil.add(a.getHostAddress());
                }
            }
        } catch (SocketException ignored) { }
        return hasil;
    }
}
