package nemuteks.jaringan;

import nemuteks.HasilScrape;

import java.io.*;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/**
 * Protokol komunikasi buatan sendiri antara APLIKASI NemuTeks (klien) dan SERVER Komunitas.
 *
 * Setiap pesan dikirim sebagai satu "frame":   [int panjang][byte tipe][isi ...]
 * ditulis dengan DataOutputStream dan dibaca dengan DataInputStream.
 * Teks dikirim sebagai [int panjang byte][byte UTF-8], supaya tidak dibatasi 64 KB.
 *
 * Alur:
 *   Klien  -> Server : HALO (versi, nama)
 *   Server -> Klien  : SAMBUT, lalu DAFTAR (isi Komunitas) dan ONLINE (siapa saja yang tersambung)
 *   Klien  -> Server : MINTA_DAFTAR / MINTA_ENTRI / BAGIKAN / KELUAR
 *   Server -> Klien  : DAFTAR / ENTRI / BAGIKAN_OK / GALAT
 *   Server -> SEMUA  : ENTRI_BARU dan ONLINE  (dikirim server tanpa diminta = notifikasi langsung)
 */
public final class Protokol {

    private Protokol() { }

    public static final String VERSI = "NEMUTEKS-KOMUNITAS/1";
    public static final int PORT_BAWAAN = 5050;
    public static final int MAKS_FRAME = 8 * 1024 * 1024;   // 8 MB per pesan

    // ---------- Klien -> Server ----------
    public static final byte HALO         = 1;
    public static final byte MINTA_DAFTAR = 2;
    public static final byte MINTA_ENTRI  = 3;
    public static final byte BAGIKAN      = 4;
    public static final byte KELUAR       = 5;

    // ---------- Server -> Klien ----------
    public static final byte SAMBUT     = 10;
    public static final byte DAFTAR     = 11;
    public static final byte ENTRI      = 12;
    public static final byte ENTRI_BARU = 13;
    public static final byte ONLINE     = 14;
    public static final byte BAGIKAN_OK = 15;
    public static final byte GALAT      = 16;

    private static final Charset UTF8 = Charset.forName("UTF-8");

    // ------------------------------------------------------------------
    //  Frame
    // ------------------------------------------------------------------

    /** Penyusun isi satu frame di memori sebelum dikirim. */
    public static class Frame {
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        public final DataOutputStream out = new DataOutputStream(buffer);

        public Frame(byte tipe) throws IOException { out.writeByte(tipe); }

        public Frame teks(String s) throws IOException { tulisTeks(out, s); return this; }
        public Frame angka(int n) throws IOException   { out.writeInt(n); return this; }

        public byte[] selesai() throws IOException {
            out.flush();
            return buffer.toByteArray();
        }
    }

    public static void kirimFrame(DataOutputStream out, byte[] isi) throws IOException {
        out.writeInt(isi.length);
        out.write(isi);
        out.flush();
    }

    public static byte[] bacaFrame(DataInputStream in) throws IOException {
        int panjang = in.readInt();
        if (panjang <= 0 || panjang > MAKS_FRAME) throw new IOException("Ukuran pesan tidak valid: " + panjang);
        byte[] isi = new byte[panjang];
        in.readFully(isi);
        return isi;
    }

    public static DataInputStream buka(byte[] frame) {
        return new DataInputStream(new ByteArrayInputStream(frame));
    }

    /** Frame berisi satu pesan teks, mis. GALAT. */
    public static byte[] frameTeks(byte tipe, String pesan) {
        try { return new Frame(tipe).teks(pesan).selesai(); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }

    // ------------------------------------------------------------------
    //  Teks
    // ------------------------------------------------------------------

    public static void tulisTeks(DataOutputStream out, String s) throws IOException {
        if (s == null) { out.writeInt(-1); return; }
        byte[] b = s.getBytes(UTF8);
        out.writeInt(b.length);
        out.write(b);
    }

    public static String bacaTeks(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n < 0) return null;
        if (n > MAKS_FRAME) throw new IOException("Teks terlalu panjang");
        byte[] b = new byte[n];
        in.readFully(b);
        return new String(b, UTF8);
    }

    // ------------------------------------------------------------------
    //  Hasil per sumber (tanpa teks lengkap, cukup ukurannya)
    // ------------------------------------------------------------------

    public static void tulisHasil(DataOutputStream out, HasilScrape h) throws IOException {
        tulisTeks(out, h.getUrl());
        tulisTeks(out, h.getJudul());
        out.writeInt(h.getFrekuensi());
        out.writeInt(h.getUkuranTeks());
        tulisTeks(out, h.getCuplikan());
        tulisTeks(out, h.getRingkasan());
        tulisTeks(out, h.getNamaThread());
        out.writeLong(h.getDurasiMs());
        tulisTeks(out, h.getError());
        tulisTeks(out, h.getJenis());
        out.writeInt(h.getHalaman());
        out.writeBoolean(h.isLokal());
    }

    public static HasilScrape bacaHasil(DataInputStream in) throws IOException {
        HasilScrape h = new HasilScrape(bacaTeks(in));
        h.setJudul(bacaTeks(in));
        h.setFrekuensi(in.readInt());
        h.setUkuranTeks(in.readInt());
        h.setCuplikan(bacaTeks(in));
        h.setRingkasan(bacaTeks(in));
        h.setNamaThread(bacaTeks(in));
        h.setDurasiMs(in.readLong());
        h.setError(bacaTeks(in));
        h.setJenis(bacaTeks(in));
        h.setHalaman(in.readInt());
        h.setLokal(in.readBoolean());
        return h;
    }

    // ------------------------------------------------------------------
    //  Entri Komunitas (lengkap & ringkas)
    // ------------------------------------------------------------------

    public static void tulisEntri(DataOutputStream out, EntriKomunitas e) throws IOException {
        out.writeInt(e.id);
        tulisTeks(out, e.pembagi);
        out.writeLong(e.waktuBagi);
        tulisTeks(out, e.kataKunci);
        tulisTeks(out, e.catatan);
        out.writeLong(e.waktuPindai);
        out.writeLong(e.durasiMs);
        out.writeInt(e.jumlahThread);
        out.writeInt(e.semua.size());
        for (HasilScrape h : e.semua) tulisHasil(out, h);
        tulisTeks(out, e.laporan);
    }

    public static EntriKomunitas bacaEntri(DataInputStream in) throws IOException {
        EntriKomunitas e = new EntriKomunitas();
        e.id = in.readInt();
        e.pembagi = bacaTeks(in);
        e.waktuBagi = in.readLong();
        e.kataKunci = bacaTeks(in);
        e.catatan = bacaTeks(in);
        e.waktuPindai = in.readLong();
        e.durasiMs = in.readLong();
        e.jumlahThread = in.readInt();
        int n = in.readInt();
        if (n < 0 || n > 1000) throw new IOException("Jumlah hasil tidak valid: " + n);
        for (int i = 0; i < n; i++) e.semua.add(bacaHasil(in));
        e.laporan = bacaTeks(in);
        return e;
    }

    public static void tulisRingkas(DataOutputStream out, EntriKomunitas.Ringkas r) throws IOException {
        out.writeInt(r.id);
        tulisTeks(out, r.pembagi);
        out.writeLong(r.waktuBagi);
        tulisTeks(out, r.kataKunci);
        tulisTeks(out, r.catatan);
        out.writeInt(r.jumlahDipindai);
        out.writeInt(r.jumlahRelevan);
        tulisTeks(out, r.judulTeratas);
    }

    public static EntriKomunitas.Ringkas bacaRingkas(DataInputStream in) throws IOException {
        EntriKomunitas.Ringkas r = new EntriKomunitas.Ringkas();
        r.id = in.readInt();
        r.pembagi = bacaTeks(in);
        r.waktuBagi = in.readLong();
        r.kataKunci = bacaTeks(in);
        r.catatan = bacaTeks(in);
        r.jumlahDipindai = in.readInt();
        r.jumlahRelevan = in.readInt();
        r.judulTeratas = bacaTeks(in);
        return r;
    }

    public static List<String> bacaDaftarNama(DataInputStream in) throws IOException {
        int n = in.readInt();
        List<String> nama = new ArrayList<String>();
        for (int i = 0; i < n; i++) nama.add(bacaTeks(in));
        return nama;
    }
}
