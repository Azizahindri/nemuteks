package nemuteks.gui;

import nemuteks.jaringan.KlienKomunitas;
import nemuteks.jaringan.Protokol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.*;
import java.util.Properties;
import java.util.function.Consumer;

/**
 * Dialog-dialog aplikasi: hubungkan ke server Komunitas dan bagikan hasil.
 */
public final class Dialog {

    private Dialog() { }

    // =====================================================================
    //  Pengaturan koneksi (disimpan ke nemuteks.properties)
    // =====================================================================
    public static class Pengaturan {
        private static final File FILE = new File("nemuteks.properties");
        public String nama = System.getProperty("user.name", "pengguna");
        public String host = "localhost";
        public int port = Protokol.PORT_BAWAAN;

        public static Pengaturan muat() {
            Pengaturan p = new Pengaturan();
            if (FILE.isFile()) {
                try (InputStream in = new BufferedInputStream(new FileInputStream(FILE))) {
                    Properties pr = new Properties();
                    pr.load(in);
                    p.nama = pr.getProperty("nama", p.nama);
                    p.host = pr.getProperty("host", p.host);
                    p.port = Integer.parseInt(pr.getProperty("port", String.valueOf(p.port)));
                } catch (Exception ignored) { }
            }
            return p;
        }

        public void simpan() {
            Properties pr = new Properties();
            pr.setProperty("nama", nama);
            pr.setProperty("host", host);
            pr.setProperty("port", String.valueOf(port));
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(FILE))) {
                pr.store(out, "Pengaturan koneksi NemuTeks");
            } catch (IOException ignored) { }
        }
    }

    // =====================================================================
    //  Dialog: hubungkan ke server
    // =====================================================================

    /**
     * Menampilkan dialog koneksi. Jika berhasil tersambung, 'berhasil' dipanggil (di EDT)
     * dengan objek klien yang sudah aktif.
     */
    public static void hubungkan(JFrame induk, final Pengaturan p, final KlienKomunitas.Pendengar pendengar,
                                 final Consumer<KlienKomunitas> berhasil) {
        final JDialog d = buatDialog(induk, "Hubungkan ke Komunitas");
        JPanel isi = isiDialog();

        isi.add(kiri(Ui.label("Hubungkan ke server Komunitas", Tema.SANS_SEMIBOLD.deriveFont(18f), Tema.TINTA)));
        isi.add(Box.createVerticalStrut(6));
        isi.add(kiri(teks("Masukkan alamat laptop yang menjalankan run-server.bat. "
                + "Kalau server berjalan di laptop ini sendiri, isi localhost.")));
        isi.add(Box.createVerticalStrut(18));

        final Ui.FieldTeks fNama = field("mis. andi", p.nama);
        final Ui.FieldTeks fHost = field("mis. 192.168.1.5", p.host);
        final Ui.FieldTeks fPort = field(String.valueOf(Protokol.PORT_BAWAAN), String.valueOf(p.port));

        isi.add(kiri(Ui.overline("Nama kamu", Tema.TINTA_2)));
        isi.add(Box.createVerticalStrut(6));
        isi.add(kiri(bingkai(fNama)));
        isi.add(Box.createVerticalStrut(14));

        JPanel baris = new JPanel(new GridBagLayout());
        baris.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0; c.anchor = GridBagConstraints.WEST; c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0; c.weightx = 1; c.insets = new Insets(0, 0, 6, 10);
        baris.add(Ui.overline("Alamat server", Tema.TINTA_2), c);
        c.gridx = 1; c.weightx = 0; c.insets = new Insets(0, 0, 6, 0);
        baris.add(Ui.overline("Port", Tema.TINTA_2), c);
        c.gridy = 1; c.gridx = 0; c.weightx = 1; c.insets = new Insets(0, 0, 0, 10);
        baris.add(bingkai(fHost), c);
        c.gridx = 1; c.weightx = 0; c.insets = new Insets(0, 0, 0, 0);
        JComponent bPort = bingkai(fPort);
        bPort.setPreferredSize(new Dimension(96, 40));
        baris.add(bPort, c);
        baris.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        isi.add(kiri(baris));
        isi.add(Box.createVerticalStrut(14));

        final JLabel status = Ui.label(" ", Tema.SANS.deriveFont(13f), Tema.MERAH);
        isi.add(kiri(status));
        isi.add(Box.createVerticalStrut(14));

        final Ui.Tombol batal = new Ui.Tombol("Batal", Ui.Gaya.TERANG_GARIS);
        final Ui.Tombol ok = new Ui.Tombol("Hubungkan", Ui.Gaya.PRIMER);
        ok.setPreferredSize(new Dimension(130, 40));
        batal.addActionListener(e -> d.dispose());
        ok.addActionListener(e -> {
            final String nama = fNama.getText().trim();
            final String host = fHost.getText().trim();
            final int port;
            try { port = Integer.parseInt(fPort.getText().trim()); }
            catch (NumberFormatException ex) { galat(status, "Port harus berupa angka, mis. 5050."); return; }
            if (nama.isEmpty()) { galat(status, "Isi nama kamu dulu."); return; }
            if (host.isEmpty()) { galat(status, "Isi alamat server."); return; }

            ok.setEnabled(false);
            ok.setText("Menghubungkan…");
            status.setForeground(Tema.REDUP);
            status.setText("Menghubungi " + host + ":" + port + " …");
            new Thread(() -> {                                  // jangan menunggu jaringan di EDT
                try {
                    final KlienKomunitas k = KlienKomunitas.sambung(host, port, nama, pendengar);
                    SwingUtilities.invokeLater(() -> {
                        p.nama = nama; p.host = host; p.port = port;
                        p.simpan();
                        d.dispose();
                        berhasil.accept(k);
                    });
                } catch (final IOException ex) {
                    SwingUtilities.invokeLater(() -> {
                        ok.setEnabled(true);
                        ok.setText("Hubungkan");
                        galat(status, pesanKoneksi(ex, host, port));
                    });
                }
            }, "Penyambung").start();
        });
        isi.add(kiri(barisTombol(batal, ok)));

        tampilkan(d, isi, ok, 460);
    }

    /** Dialog untuk pengguna yang sudah tersambung: info koneksi dan tombol Putuskan. */
    public static void infoKoneksi(JFrame induk, KlienKomunitas k, int jumlahOnline, final Runnable putuskan) {
        final JDialog d = buatDialog(induk, "Koneksi Komunitas");
        JPanel isi = isiDialog();
        isi.add(kiri(Ui.label("Tersambung ke Komunitas", Tema.SANS_SEMIBOLD.deriveFont(18f), Tema.TINTA)));
        isi.add(Box.createVerticalStrut(10));
        isi.add(kiri(teks("Nama: " + k.nama + "\nServer: " + k.host + ":" + k.port
                + "\nPengguna online: " + jumlahOnline)));
        isi.add(Box.createVerticalStrut(20));
        Ui.Tombol tutup = new Ui.Tombol("Tutup", Ui.Gaya.TERANG_GARIS);
        Ui.Tombol putus = new Ui.Tombol("Putuskan koneksi", Ui.Gaya.SEKUNDER);
        tutup.addActionListener(e -> d.dispose());
        putus.addActionListener(e -> { d.dispose(); putuskan.run(); });
        isi.add(kiri(barisTombol(putus, tutup)));
        tampilkan(d, isi, tutup, 400);
    }

    // =====================================================================
    //  Dialog: bagikan hasil
    // =====================================================================

    /** Mengembalikan catatan yang diisi (boleh kosong), atau null bila dibatalkan. */
    public static String bagikan(JFrame induk, String kataKunci, int relevan, int total) {
        final JDialog d = buatDialog(induk, "Bagikan ke Komunitas");
        JPanel isi = isiDialog();
        isi.add(kiri(Ui.label("Bagikan hasil ke Komunitas", Tema.SANS_SEMIBOLD.deriveFont(18f), Tema.TINTA)));
        isi.add(Box.createVerticalStrut(6));
        isi.add(kiri(teks("“" + kataKunci + "” · " + relevan + " sumber relevan dari " + total
                + ". Semua pengguna yang tersambung ke server bisa melihat hasil ini.")));
        isi.add(Box.createVerticalStrut(16));
        isi.add(kiri(Ui.overline("Catatan (opsional)", Tema.TINTA_2)));
        isi.add(Box.createVerticalStrut(6));

        final Ui.AreaTeks area = new Ui.AreaTeks("mis. Sumber #1 cocok untuk bab tinjauan pustaka.",
                Tema.TINTA, Tema.PLACEHOLDER);
        area.setFont(Tema.SANS.deriveFont(14f));
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setRows(4);
        Ui.Bingkai b = new Ui.Bingkai(area, Tema.SAMPING_INPUT, Tema.SAMPING_GARIS, Tema.AKSEN,
                new Insets(10, 12, 10, 12)).pantau(area);
        b.setPreferredSize(new Dimension(380, 104));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 104));
        isi.add(kiri(b));
        isi.add(Box.createVerticalStrut(20));

        final String[] hasil = { null };
        Ui.Tombol batal = new Ui.Tombol("Batal", Ui.Gaya.TERANG_GARIS);
        Ui.Tombol ok = new Ui.Tombol("Bagikan", Ui.Gaya.PRIMER);
        ok.setPreferredSize(new Dimension(120, 40));
        batal.addActionListener(e -> d.dispose());
        ok.addActionListener(e -> {
            String t = area.getText().trim();
            hasil[0] = t.length() > 500 ? t.substring(0, 500) : t;
            d.dispose();
        });
        isi.add(kiri(barisTombol(batal, ok)));
        tampilkan(d, isi, ok, 460);    // modal: baru kembali setelah dialog ditutup
        return hasil[0];
    }

    // =====================================================================
    //  Bantuan
    // =====================================================================

    static String pesanKoneksi(IOException ex, String host, int port) {
        if (ex instanceof java.net.ConnectException)
            return "Server tidak ditemukan di " + host + ":" + port + ". Pastikan run-server.bat sudah berjalan.";
        if (ex instanceof java.net.SocketTimeoutException)
            return "Server tidak merespons. Cek alamat dan pastikan satu jaringan Wi-Fi.";
        if (ex instanceof java.net.UnknownHostException)
            return "Alamat “" + host + "” tidak dikenal.";
        return "Gagal tersambung: " + ex.getMessage();
    }

    private static JDialog buatDialog(JFrame induk, String judul) {
        JDialog d = new JDialog(induk, judul, true);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        return d;
    }

    private static JPanel isiDialog() {
        JPanel isi = new JPanel();
        isi.setLayout(new BoxLayout(isi, BoxLayout.Y_AXIS));
        isi.setBackground(Tema.KARTU);
        isi.setBorder(new EmptyBorder(24, 28, 22, 28));
        return isi;
    }

    private static void tampilkan(JDialog d, JPanel isi, JButton bawaan, int lebar) {
        d.setContentPane(isi);
        d.getRootPane().setDefaultButton(bawaan);
        d.pack();
        d.setResizable(false);
        d.setLocationRelativeTo(d.getOwner());
        d.setVisible(true);
    }

    private static Ui.FieldTeks field(String placeholder, String nilai) {
        Ui.FieldTeks f = new Ui.FieldTeks(placeholder, Tema.TINTA, Tema.PLACEHOLDER);
        f.setFont(Tema.SANS.deriveFont(14.5f));
        f.setText(nilai);
        return f;
    }

    private static JComponent bingkai(JTextField f) {
        Ui.Bingkai b = new Ui.Bingkai(f, Tema.SAMPING_INPUT, Tema.SAMPING_GARIS, Tema.AKSEN,
                new Insets(0, 12, 0, 12)).pantau(f);
        b.setPreferredSize(new Dimension(200, 40));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        return b;
    }

    /** Teks keterangan yang membungkus otomatis dengan lebar tetap (supaya ukuran dialog stabil). */
    static JComponent teks(String s) {
        return Ui.label(html(s, 380), Tema.SANS.deriveFont(13.5f), Tema.TINTA_2);
    }

    static String html(String s, int lebar) {
        String aman = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return "<html><body style='width:" + lebar + "px'>" + aman + "</body></html>";
    }

    private static JComponent barisTombol(JComponent... tombol) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        p.setOpaque(false);
        for (JComponent t : tombol) p.add(t);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        return p;
    }

    private static void galat(JLabel l, String pesan) {
        l.setForeground(Tema.MERAH);
        l.setText(html(pesan, 380));
    }

    private static JComponent kiri(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }
}
