package nemuteks.jaringan;

import java.io.*;
import java.util.*;
import java.util.concurrent.BlockingQueue;

/**
 * SATU-SATUNYA objek bersama di SERVER: isi Komunitas + daftar pengguna yang sedang online.
 *
 * Semua method memakai "synchronized" pada objek ini (satu monitor/lock), karena dibuka
 * bersamaan oleh banyak thread PenanganKlien (satu thread per pengguna).
 *
 * Kenapa aman dari deadlock?
 *  - Hanya ada satu lock milik kita di server (objek ini), jadi tidak mungkin terjadi
 *    "circular wait" antara dua lock.
 *  - Saat menyiarkan notifikasi, objek ini TIDAK menulis ke socket (yang bisa macet kalau
 *    jaringan pengguna lambat). Pesan hanya dimasukkan ke antrean milik tiap pengguna
 *    dengan offer() yang tidak pernah menunggu. Thread pengirim masing-masing pengguna
 *    yang kemudian menulisnya ke socket, di luar lock ini.
 */
public class RuangKomunitas {

    /** Data satu pengguna yang sedang tersambung. */
    public static class Sesi {
        public final int id;
        public final String nama;
        final BlockingQueue<byte[]> antrean;   // pesan yang menunggu dikirim ke pengguna ini

        Sesi(int id, String nama, BlockingQueue<byte[]> antrean) {
            this.id = id;
            this.nama = nama;
            this.antrean = antrean;
        }
    }

    private final List<EntriKomunitas> daftarEntri = new ArrayList<EntriKomunitas>();
    private final Map<Integer, Sesi> sesiAktif = new LinkedHashMap<Integer, Sesi>();
    private final File folder;
    private int idBerikutnya = 1;

    public RuangKomunitas(File folder) {
        this.folder = folder;
    }

    // ------------------------------------------------------------------
    //  Pengguna masuk / keluar
    // ------------------------------------------------------------------

    /**
     * Mendaftarkan pengguna baru. Nama dibuat unik bila sudah dipakai, mis. "andi (2)".
     * Urutan pesan untuk pengguna baru dijamin: SAMBUT -> DAFTAR -> ONLINE,
     * karena semuanya dimasukkan ke antrean di dalam lock yang sama.
     */
    public synchronized Sesi masuk(int idSesi, String namaDiminta, BlockingQueue<byte[]> antrean) throws IOException {
        String dasar = namaDiminta == null || namaDiminta.trim().isEmpty() ? "tamu" : namaDiminta.trim();
        if (dasar.length() > 30) dasar = dasar.substring(0, 30);
        String nama = dasar;
        for (int i = 2; namaDipakai(nama); i++) nama = dasar + " (" + i + ")";
        Sesi s = new Sesi(idSesi, nama, antrean);
        antrean.offer(new Protokol.Frame(Protokol.SAMBUT).angka(idSesi).teks(nama).angka(daftarEntri.size()).selesai());
        antrean.offer(frameDaftar());
        sesiAktif.put(idSesi, s);
        siarkan(frameOnline());
        return s;
    }

    public synchronized void keluar(Sesi s) {
        if (s != null && sesiAktif.remove(s.id) != null) siarkan(frameOnline());
    }

    public synchronized int jumlahOnline() { return sesiAktif.size(); }
    public synchronized int jumlahEntri()  { return daftarEntri.size(); }

    private boolean namaDipakai(String nama) {
        for (Sesi s : sesiAktif.values()) if (s.nama.equalsIgnoreCase(nama)) return true;
        return false;
    }

    // ------------------------------------------------------------------
    //  Isi Komunitas
    // ------------------------------------------------------------------

    /** Menyimpan hasil yang dibagikan, lalu memberi tahu SEMUA pengguna yang online. */
    public synchronized EntriKomunitas bagikan(EntriKomunitas e, String pembagi) throws IOException {
        e.id = idBerikutnya++;
        e.pembagi = pembagi;
        e.waktuBagi = System.currentTimeMillis();
        simpanKeFile(e);
        daftarEntri.add(e);
        Protokol.Frame f = new Protokol.Frame(Protokol.ENTRI_BARU);
        Protokol.tulisRingkas(f.out, e.ringkas());
        siarkan(f.selesai());
        return e;
    }

    public synchronized EntriKomunitas ambil(int id) {
        for (EntriKomunitas e : daftarEntri) if (e.id == id) return e;
        return null;
    }

    /** Frame DAFTAR: semua entri dalam bentuk ringkas, yang terbaru di atas. */
    public synchronized byte[] frameDaftar() throws IOException {
        Protokol.Frame f = new Protokol.Frame(Protokol.DAFTAR);
        f.out.writeInt(daftarEntri.size());
        for (int i = daftarEntri.size() - 1; i >= 0; i--) Protokol.tulisRingkas(f.out, daftarEntri.get(i).ringkas());
        return f.selesai();
    }

    private byte[] frameOnline() {
        try {
            Protokol.Frame f = new Protokol.Frame(Protokol.ONLINE);
            f.out.writeInt(sesiAktif.size());
            for (Sesi s : sesiAktif.values()) Protokol.tulisTeks(f.out, s.nama);
            return f.selesai();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Memasukkan pesan ke antrean semua pengguna. offer() tidak pernah menunggu. */
    private void siarkan(byte[] frame) {
        for (Sesi s : sesiAktif.values()) s.antrean.offer(frame);
    }

    // ------------------------------------------------------------------
    //  Penyimpanan permanen (Stream ke file)
    // ------------------------------------------------------------------

    private void simpanKeFile(EntriKomunitas e) throws IOException {
        if (!folder.exists()) folder.mkdirs();
        File f = new File(folder, String.format("entri_%04d.ntk", e.id));
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f)))) {
            out.writeUTF(Protokol.VERSI);
            Protokol.tulisEntri(out, e);
        }
    }

    /** Memuat entri yang tersimpan saat server dinyalakan. Mengembalikan jumlah entri yang dimuat. */
    public synchronized int muatDariFile() {
        File[] files = folder.listFiles(new FilenameFilter() {
            public boolean accept(File d, String n) { return n.startsWith("entri_") && n.endsWith(".ntk"); }
        });
        if (files == null) return 0;
        Arrays.sort(files);
        for (File f : files) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f)))) {
                if (!Protokol.VERSI.equals(in.readUTF())) continue;
                EntriKomunitas e = Protokol.bacaEntri(in);
                daftarEntri.add(e);
                idBerikutnya = Math.max(idBerikutnya, e.id + 1);
            } catch (IOException ex) {
                System.out.println("  (lewati file rusak: " + f.getName() + ")");
            }
        }
        return daftarEntri.size();
    }
}
