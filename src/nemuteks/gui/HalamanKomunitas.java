package nemuteks.gui;

import nemuteks.jaringan.EntriKomunitas;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import javax.swing.Timer;

/**
 * Halaman Komunitas: hasil pindai yang dibagikan semua pengguna, pengguna yang online,
 * dan detail setiap entri.
 */
public class HalamanKomunitas extends JPanel {

    /** Aksi yang dijalankan jendela utama. */
    public interface Aksi {
        void hubungkan();
        void muatUlang();
        void bukaEntri(int id);
        void simpanLaporan(EntriKomunitas e);
    }

    private static final Locale ID = new Locale("id", "ID");

    private final Aksi aksi;
    private final CardLayout kartuIsi = new CardLayout();
    private final JPanel isi = new JPanel(kartuIsi);
    private final Ui.DaftarVertikal daftarEntri = new Ui.DaftarVertikal();
    private final JPanel daftarOnline = new JPanel();
    private final JLabel lblOnline = Ui.label("Online", Tema.SANS_SEMIBOLD.deriveFont(14f), Tema.TINTA);
    private final Ui.FieldTeks cari = new Ui.FieldTeks("Cari kata kunci, nama, atau judul…", Tema.TINTA, Tema.PLACEHOLDER);
    private final JComponent bilahCari;
    private final Ui.DaftarVertikal detail = new Ui.DaftarVertikal();
    private final JLabel lblSub;

    private List<EntriKomunitas.Ringkas> semua = new ArrayList<EntriKomunitas.Ringkas>();
    private final Set<Integer> baru = new HashSet<Integer>();
    private String namaSaya = "";
    private int entriDibuka = -1;

    public HalamanKomunitas(Aksi aksi) {
        super(new BorderLayout(0, 18));
        this.aksi = aksi;
        setOpaque(false);
        setBorder(new EmptyBorder(26, 32, 22, 32));

        // ---------- Kepala ----------
        JPanel kepala = new JPanel(new BorderLayout(20, 0));
        kepala.setOpaque(false);
        JPanel judul = new JPanel();
        judul.setOpaque(false);
        judul.setLayout(new BoxLayout(judul, BoxLayout.Y_AXIS));
        judul.add(Ui.label("Komunitas", Tema.SANS_SEMIBOLD.deriveFont(26f), Tema.TINTA));
        judul.add(Box.createVerticalStrut(2));
        lblSub = Ui.label("Hasil pindai yang dibagikan pengguna lain. Pakai sebagai referensi tanpa memindai ulang.",
                Tema.SANS.deriveFont(14f), Tema.REDUP);
        judul.add(lblSub);
        kepala.add(judul, BorderLayout.CENTER);

        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        kanan.setOpaque(false);
        cari.setFont(Tema.SANS.deriveFont(14f));
        Ui.Bingkai bCari = new Ui.Bingkai(cari, Tema.KARTU, Tema.SAMPING_GARIS, Tema.AKSEN,
                new Insets(0, 12, 0, 12)).pantau(cari);
        bCari.setPreferredSize(new Dimension(300, 38));
        bilahCari = bCari;
        Ui.Tombol muat = new Ui.Tombol("Muat ulang", Ui.Gaya.TERANG_GARIS);
        muat.addActionListener(e -> aksi.muatUlang());
        kanan.add(bCari);
        kanan.add(muat);
        kepala.add(kanan, BorderLayout.EAST);
        add(kepala, BorderLayout.NORTH);
        cari.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e)  { gambarDaftar(); }
            public void removeUpdate(DocumentEvent e)  { gambarDaftar(); }
            public void changedUpdate(DocumentEvent e) { gambarDaftar(); }
        });

        // ---------- Isi: offline / daftar / detail ----------
        isi.setOpaque(false);
        isi.add(buatOffline(), "offline");
        isi.add(buatDaftar(), "daftar");
        isi.add(buatDetail(), "detail");
        add(isi, BorderLayout.CENTER);
        setTersambung(false, "");

        new Timer(60000, e -> gambarDaftar()).start();   // perbarui "x menit lalu"
    }

    // =====================================================================
    //  API untuk jendela utama (selalu dipanggil di EDT)
    // =====================================================================

    public void setTersambung(boolean ya, String nama) {
        namaSaya = nama == null ? "" : nama;
        bilahCari.setVisible(ya);
        if (!ya) {
            semua.clear();
            baru.clear();
            daftarOnline.removeAll();
            kartuIsi.show(isi, "offline");
        } else {
            kartuIsi.show(isi, "daftar");
        }
        revalidate();
        repaint();
    }

    public void setDaftar(List<EntriKomunitas.Ringkas> daftar) {
        semua = new ArrayList<EntriKomunitas.Ringkas>(daftar);
        gambarDaftar();
    }

    public void tambahEntriBaru(EntriKomunitas.Ringkas r) {
        for (EntriKomunitas.Ringkas x : semua) if (x.id == r.id) return;
        semua.add(0, r);
        if (!r.pembagi.equals(namaSaya)) baru.add(r.id);
        gambarDaftar();
    }

    public void setOnline(List<String> nama) {
        daftarOnline.removeAll();
        lblOnline.setText("Online · " + nama.size());
        for (String n : nama) daftarOnline.add(barisOnline(n, n.equals(namaSaya)));
        daftarOnline.revalidate();
        daftarOnline.repaint();
    }

    public void tampilkanEntri(EntriKomunitas e) {
        if (e.id != entriDibuka) return;   // pengguna sudah pindah ke entri lain
        baru.remove(e.id);
        isiDetail(e);
    }

    public void kembaliKeDaftar() {
        entriDibuka = -1;
        kartuIsi.show(isi, "daftar");
        bilahCari.setVisible(true);
        gambarDaftar();
    }

    // =====================================================================
    //  Tampilan
    // =====================================================================

    private JComponent buatOffline() {
        JPanel luar = new JPanel(new GridBagLayout());
        luar.setOpaque(false);
        Ui.PanelBulat k = new Ui.PanelBulat(null, Tema.KARTU, Tema.GARIS, 12);
        k.setLayout(new BoxLayout(k, BoxLayout.Y_AXIS));
        k.setBorder(new EmptyBorder(30, 34, 30, 34));
        JLabel j = Ui.label("Kamu belum tersambung ke server Komunitas", Tema.SANS_SEMIBOLD.deriveFont(18f), Tema.TINTA);
        j.setAlignmentX(Component.LEFT_ALIGNMENT);
        k.add(j);
        k.add(Box.createVerticalStrut(8));
        JLabel t = Ui.label(Dialog.html("Komunitas memungkinkan kamu membagikan hasil pindai yang bagus dan melihat "
                + "hasil dari teman satu kelompok. Salah satu laptop menjalankan run-server.bat, lalu yang lain "
                + "menyambung ke alamat laptop tersebut.", 440), Tema.SANS.deriveFont(14f), Tema.TINTA_2);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        k.add(t);
        k.add(Box.createVerticalStrut(20));
        Ui.Tombol b = new Ui.Tombol("Hubungkan ke server", Ui.Gaya.PRIMER).ikon(Ui.PANAH, true);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.addActionListener(e -> aksi.hubungkan());
        k.add(b);
        luar.add(k);
        return luar;
    }

    private JComponent buatDaftar() {
        JPanel p = new JPanel(new BorderLayout(20, 0));
        p.setOpaque(false);

        daftarEntri.setBorder(new EmptyBorder(0, 0, 10, 12));
        JScrollPane sp = new JScrollPane(daftarEntri);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        Ui.scrollTipis(sp, Tema.REDUP);
        p.add(sp, BorderLayout.CENTER);

        Ui.PanelBulat panelOnline = new Ui.PanelBulat(new BorderLayout(0, 10), Tema.KARTU, Tema.GARIS, 10);
        panelOnline.setBorder(new EmptyBorder(16, 18, 16, 18));
        panelOnline.setPreferredSize(new Dimension(230, 100));
        panelOnline.add(lblOnline, BorderLayout.NORTH);
        daftarOnline.setOpaque(false);
        daftarOnline.setLayout(new BoxLayout(daftarOnline, BoxLayout.Y_AXIS));
        JPanel atas = new JPanel(new BorderLayout());
        atas.setOpaque(false);
        atas.add(daftarOnline, BorderLayout.NORTH);
        JScrollPane spo = new JScrollPane(atas);
        spo.setOpaque(false);
        spo.getViewport().setOpaque(false);
        Ui.scrollTipis(spo, Tema.REDUP);
        panelOnline.add(spo, BorderLayout.CENTER);
        JPanel kolomKanan = new JPanel(new BorderLayout());
        kolomKanan.setOpaque(false);
        kolomKanan.add(panelOnline, BorderLayout.NORTH);
        panelOnline.setPreferredSize(new Dimension(230, 320));
        p.add(kolomKanan, BorderLayout.EAST);
        return p;
    }

    private JComponent buatDetail() {
        detail.setBorder(new EmptyBorder(0, 0, 10, 12));
        JScrollPane sp = new JScrollPane(detail);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        Ui.scrollTipis(sp, Tema.REDUP);
        return sp;
    }

    private void gambarDaftar() {
        if (entriDibuka >= 0) return;
        daftarEntri.removeAll();
        String q = cari.getText().trim().toLowerCase();
        int n = 0;
        for (EntriKomunitas.Ringkas r : semua) {
            if (!q.isEmpty() && !(r.kataKunci + " " + r.pembagi + " " + r.judulTeratas + " " + r.catatan)
                    .toLowerCase().contains(q)) continue;
            daftarEntri.add(new KartuEntri(r));
            daftarEntri.add(Box.createVerticalStrut(10));
            n++;
        }
        if (n == 0) {
            Ui.PanelBulat k = new Ui.PanelBulat(new BorderLayout(0, 6), Tema.KARTU, Tema.GARIS, 10);
            k.setBorder(new EmptyBorder(22, 24, 22, 24));
            k.setAlignmentX(Component.LEFT_ALIGNMENT);
            k.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
            if (semua.isEmpty()) {
                k.add(Ui.label("Belum ada hasil yang dibagikan", Tema.SANS_SEMIBOLD.deriveFont(16f), Tema.TINTA), BorderLayout.NORTH);
                k.add(Ui.label("Jadilah yang pertama: pindai sesuatu di halaman Pindai, lalu klik Bagikan ke Komunitas.",
                        Tema.SANS.deriveFont(14f), Tema.TINTA_2), BorderLayout.CENTER);
            } else {
                k.add(Ui.label("Tidak ada yang cocok dengan “" + cari.getText().trim() + "”",
                        Tema.SANS_SEMIBOLD.deriveFont(16f), Tema.TINTA), BorderLayout.NORTH);
            }
            daftarEntri.add(k);
        }
        daftarEntri.revalidate();
        daftarEntri.repaint();
    }

    private void bukaDetail(EntriKomunitas.Ringkas r) {
        entriDibuka = r.id;
        bilahCari.setVisible(false);
        detail.removeAll();
        detail.add(tombolKembali());
        detail.add(Box.createVerticalStrut(14));
        JLabel muat = Ui.label("Memuat hasil “" + r.kataKunci + "” dari server…", Tema.SANS.deriveFont(14f), Tema.REDUP);
        muat.setAlignmentX(Component.LEFT_ALIGNMENT);
        detail.add(muat);
        detail.revalidate();
        detail.repaint();
        kartuIsi.show(isi, "detail");
        aksi.bukaEntri(r.id);
    }

    private void isiDetail(final EntriKomunitas e) {
        Ui.DaftarVertikal hasil = new Ui.DaftarVertikal();
        TampilanHasil.isi(hasil, e.kataKunci, e.semua);

        detail.removeAll();
        detail.add(tombolKembali());
        detail.add(Box.createVerticalStrut(12));

        JPanel kepala = new JPanel(new BorderLayout(16, 0));
        kepala.setOpaque(false);
        kepala.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel teks = new JPanel();
        teks.setOpaque(false);
        teks.setLayout(new BoxLayout(teks, BoxLayout.Y_AXIS));
        teks.add(Ui.label("“" + e.kataKunci + "”", Tema.SANS_SEMIBOLD.deriveFont(24f), Tema.TINTA));
        teks.add(Box.createVerticalStrut(4));
        teks.add(Ui.label("Dibagikan oleh " + e.pembagi + "  ·  " + waktuLengkap(e.waktuBagi) + "  ·  "
                + e.jumlahRelevan() + " relevan dari " + e.semua.size() + " sumber  ·  dipindai "
                + String.format(ID, "%.1f detik", e.durasiMs / 1000.0), Tema.SANS.deriveFont(13.5f), Tema.REDUP));
        kepala.add(teks, BorderLayout.CENTER);
        Ui.Tombol simpan = new Ui.Tombol("Simpan laporan", Ui.Gaya.TERANG_GARIS).ikon(Ui.BERKAS, false);
        simpan.addActionListener(ev -> aksi.simpanLaporan(e));
        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        kanan.setOpaque(false);
        kanan.add(simpan);
        kepala.add(kanan, BorderLayout.EAST);
        kepala.setMaximumSize(new Dimension(Integer.MAX_VALUE, kepala.getPreferredSize().height));
        detail.add(kepala);
        detail.add(Box.createVerticalStrut(14));

        if (e.catatan != null && !e.catatan.trim().isEmpty()) {
            Ui.PanelBulat cat = new Ui.PanelBulat(new BorderLayout(0, 4), Tema.AKSEN_MUDA, null, 10) {
                public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
            };
            cat.setBorder(new EmptyBorder(12, 16, 12, 16));
            cat.setAlignmentX(Component.LEFT_ALIGNMENT);
            cat.add(Ui.label("Catatan dari " + e.pembagi, Tema.SANS_MEDIUM.deriveFont(12.5f), Tema.AKSEN), BorderLayout.NORTH);
            cat.add(KartuHasil.teksBungkus(e.catatan, Tema.SANS.deriveFont(14.5f), Tema.TINTA), BorderLayout.CENTER);
            detail.add(cat);
            detail.add(Box.createVerticalStrut(16));
        }

        for (Component c : hasil.getComponents()) {
            if (c instanceof JComponent) ((JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);
            detail.add(c);
        }
        detail.revalidate();
        detail.repaint();
        SwingUtilities.invokeLater(() -> {
            detail.revalidate();
            detail.scrollRectToVisible(new Rectangle(0, 0, 1, 1));
        });
    }

    private JComponent tombolKembali() {
        Ui.Tombol b = new Ui.Tombol("←  Kembali ke Komunitas", Ui.Gaya.TERANG_TEKS);
        b.setBorder(new EmptyBorder(0, 0, 0, 0));
        b.addActionListener(e -> kembaliKeDaftar());
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        p.add(b);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        return p;
    }

    private JComponent barisOnline(String nama, boolean saya) {
        JPanel b = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = Tema.halus(g);
                g2.setColor(Tema.HIJAU);
                g2.fill(new Ellipse2D.Float(1, getHeight() / 2f - 4, 8, 8));
                g2.dispose();
            }
        };
        b.setOpaque(false);
        b.setBorder(new EmptyBorder(0, 18, 0, 0));
        b.setPreferredSize(new Dimension(180, 30));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.add(Ui.label(nama, Tema.SANS.deriveFont(14f), Tema.TINTA), BorderLayout.CENTER);
        if (saya) b.add(Ui.label("kamu", Tema.SANS.deriveFont(12.5f), Tema.REDUP), BorderLayout.EAST);
        return b;
    }

    // ------------------------------------------------------------------

    /** Kartu satu entri di daftar Komunitas. Diklik untuk membuka detail. */
    private class KartuEntri extends Ui.PanelBulat {
        KartuEntri(final EntriKomunitas.Ringkas r) {
            super(null, Tema.KARTU, Tema.GARIS, 10);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(new EmptyBorder(16, 20, 16, 20));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JPanel atas = new JPanel(new BorderLayout(10, 0));
            atas.setOpaque(false);
            atas.add(Ui.label("“" + r.kataKunci + "”", Tema.SANS_SEMIBOLD.deriveFont(16.5f), Tema.TINTA), BorderLayout.CENTER);
            if (baru.contains(r.id)) {
                atas.add(new Ui.Chip("Baru", Tema.AKSEN, Color.WHITE, Tema.SANS_MEDIUM.deriveFont(12f)), BorderLayout.EAST);
            }
            atas.setAlignmentX(Component.LEFT_ALIGNMENT);
            atas.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
            add(atas);
            add(Box.createVerticalStrut(3));
            JLabel meta = Ui.label("oleh " + r.pembagi + (r.pembagi.equals(namaSaya) ? " (kamu)" : "")
                    + "  ·  " + waktuRelatif(r.waktuBagi), Tema.SANS.deriveFont(13f), Tema.REDUP);
            meta.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(meta);
            add(Box.createVerticalStrut(10));

            JPanel chip = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            chip.setOpaque(false);
            chip.setAlignmentX(Component.LEFT_ALIGNMENT);
            Font f = Tema.SANS_MEDIUM.deriveFont(12.5f);
            chip.add(new Ui.Chip(r.jumlahRelevan + " relevan dari " + r.jumlahDipindai + " sumber", Tema.AKSEN_MUDA, Tema.AKSEN, f));
            if (!r.judulTeratas.isEmpty()) {
                chip.add(Box.createHorizontalStrut(6));
                String j = r.judulTeratas.length() > 60 ? r.judulTeratas.substring(0, 59) + "…" : r.judulTeratas;
                chip.add(new Ui.Chip("Teratas: " + j, Tema.GARIS_HALUS, Tema.TINTA_2, f));
            }
            chip.setMaximumSize(new Dimension(Integer.MAX_VALUE, chip.getPreferredSize().height));
            add(chip);

            if (r.catatan != null && !r.catatan.trim().isEmpty()) {
                add(Box.createVerticalStrut(10));
                String c = r.catatan.trim();
                if (c.length() > 160) c = c.substring(0, 159) + "…";
                add(KartuHasil.teksBungkus("“" + c + "”", Tema.SANS.deriveFont(14f), Tema.TINTA_2));
            }

            MouseAdapter ma = new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { setWarna(Tema.KARTU, Tema.AKSEN); }
                public void mouseExited(MouseEvent e) {
                    if (!contains(SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), KartuEntri.this)))
                        setWarna(Tema.KARTU, Tema.GARIS);
                }
                public void mouseClicked(MouseEvent e) { bukaDetail(r); }
            };
            pasangMouse(this, ma);
        }

        private void pasangMouse(Component c, MouseAdapter ma) {
            c.addMouseListener(ma);
            if (c instanceof Container) for (Component anak : ((Container) c).getComponents()) pasangMouse(anak, ma);
        }

        @Override public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    // ------------------------------------------------------------------

    static String waktuRelatif(long t) {
        long detik = (System.currentTimeMillis() - t) / 1000;
        if (detik < 60) return "baru saja";
        if (detik < 3600) return (detik / 60) + " menit lalu";
        if (detik < 86400) return (detik / 3600) + " jam lalu";
        return waktuLengkap(t);
    }

    static String waktuLengkap(long t) {
        return new SimpleDateFormat("d MMM yyyy, HH:mm", ID).format(new Date(t));
    }
}
