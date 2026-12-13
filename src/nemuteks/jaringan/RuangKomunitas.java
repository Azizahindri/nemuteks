package nemuteks.jaringan;

import java.io.*;
import java.util.*;
import java.util.concurrent.BlockingQueue;

public class RuangKomunitas {

    // Data satu pengguna yang sedang tersambung. 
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

    private void siarkan(byte[] frame) {
        for (Sesi s : sesiAktif.values()) s.antrean.offer(frame);
    }

    private void simpanKeFile(EntriKomunitas e) throws IOException {
        if (!folder.exists()) folder.mkdirs();
        File f = new File(folder, String.format("entri_%04d.ntk", e.id));
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f)))) {
            out.writeUTF(Protokol.VERSI);
            Protokol.tulisEntri(out, e);
        }
    }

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
