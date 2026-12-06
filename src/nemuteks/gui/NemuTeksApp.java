package nemuteks.gui;

import nemuteks.HasilScrape;
import nemuteks.Main;
import nemuteks.MesinPemindai;
import nemuteks.PemindaiListener;
import nemuteks.jaringan.EntriKomunitas;
import nemuteks.jaringan.KlienKomunitas;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.swing.Timer;
import java.util.List;

/**
 * NemuTeks versi GUI (Java Swing).
 *
 * Alur thread:
 *  - Event Dispatch Thread (EDT)  : semua urusan tampilan.
 *  - Thread "Koordinator"         : menjalankan MesinPemindai dan wait() di PenampungHasil.
 *  - Thread-1 .. Thread-N (pool)   : memindai URL lewat Socket, lalu setor() + notifyAll().
 *  - Thread "Penerima" & "Pengirim": koneksi ke Server Komunitas (lihat KlienKomunitas).
 * Listener hanya memakai SwingUtilities.invokeLater (tidak menunggu, tidak memegang lock lain),
 * jadi tetap hanya ada satu lock di program -> bebas deadlock.
 *
 * Tampilan: navbar atas dengan tiga halaman (Pindai, Komunitas, Riwayat).
 */
public class NemuTeksApp extends JFrame {

    private static final String[] CONTOH_URL = {
            "https://id.wikipedia.org/wiki/Kecerdasan_buatan",
            "https://id.wikipedia.org/wiki/Pemelajaran_mesin",
            "https://id.wikipedia.org/wiki/Jaringan_saraf_tiruan",
            "https://id.wikipedia.org/wiki/Nasi_goreng",
            "https://id.wikipedia.org/wiki/Komodo"
    };

    // ---------- Panel samping ----------
    private Ui.FieldTeks fieldKunci;
    private Ui.AreaTeks areaUrl;
    private JLabel lblJumlahUrl, lblGalat, lblThread;
    private Ui.Tombol tombolPindai, tombolMuat, tombolContoh, tombolKurang, tombolTambah, tombolFile;
    private int jumlahThread = 5;

    // ---------- Area utama ----------
    private JLabel lblJudul, lblSub, lblStatus, lblPersen;
    private Ui.ProgresTipis progres;
    private Ui.TabGaris tab;
    private final CardLayout kartuIsi = new CardLayout();
    private JPanel panelIsi;
    private Ui.DaftarVertikal daftarHasil;
    private PanelAktivitas aktivitas;
    private JTextArea teksLaporan;
    private JLabel lblFileLaporan;
    private Ui.Tombol tombolBukaLaporan, tombolSalin, tombolFolder, tombolBukaFile;
    private final Statistik[] statistik = new Statistik[4];

    // ---------- Komunitas & navigasi ----------
    private final Dialog.Pengaturan pengaturan = Dialog.Pengaturan.muat();
    private KlienKomunitas klien;
    private Notifikasi notifikasi;
    private HalamanKomunitas halamanKomunitas;
    private HalamanRiwayat halamanRiwayat;
    private Ui.TabGaris navigasi;
    private TombolStatus tombolStatus;
    private final CardLayout kartuHalaman = new CardLayout();
    private JPanel panelHalaman;
    private Ui.Tombol tombolBagikan;
    private int jumlahOnline = 0, belumDilihat = 0;

    private MesinPemindai.Hasil hasilTerakhir;
    private int nRelevan, nKosong, nGagal;

    public NemuTeksApp() {
        super("NemuTeks — Pemindai Kata Kunci Multi-Thread");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImage(Ui.buatIkonJendela(64));

        JPanel akar = new JPanel(new BorderLayout());
        akar.setBackground(Tema.KERTAS);
        akar.add(buatNavbar(), BorderLayout.NORTH);

        JPanel halamanPindai = new JPanel(new BorderLayout(22, 0));
        halamanPindai.setOpaque(false);
        halamanPindai.setBorder(new EmptyBorder(22, 28, 20, 28));
        halamanPindai.add(buatPanelSamping(), BorderLayout.WEST);
        halamanPindai.add(buatAreaUtama(), BorderLayout.CENTER);

        halamanKomunitas = new HalamanKomunitas(aksiKomunitas());
        halamanRiwayat = new HalamanRiwayat();
        panelHalaman = new JPanel(kartuHalaman);
        panelHalaman.setOpaque(false);
        panelHalaman.add(halamanPindai, "0");
        panelHalaman.add(halamanKomunitas, "1");
        panelHalaman.add(halamanRiwayat, "2");
        akar.add(panelHalaman, BorderLayout.CENTER);
        setContentPane(akar);
        notifikasi = new Notifikasi(this);

        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent e) {
                if (klien != null) klien.close();   // pamit ke server sebelum keluar
            }
        });

        // Ctrl + Enter = mulai pindai
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.CTRL_DOWN_MASK), "pindai");
        getRootPane().getActionMap().put("pindai", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { if (tombolPindai.isEnabled()) mulaiPindai(); }
        });

        Dimension layar = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1340, layar.width - 40), Math.min(860, layar.height - 60));
        setMinimumSize(new Dimension(1100, 700));
        setLocationRelativeTo(null);
    }

    // =====================================================================
    //  PANEL SAMPING (input)
    // =====================================================================
    private JComponent buatPanelSamping() {
        Ui.PanelBulat samping = new Ui.PanelBulat(new BorderLayout(0, 0), Tema.KARTU, Tema.GARIS, 12);
        samping.setPreferredSize(new Dimension(350, 100));
        samping.setBorder(new EmptyBorder(22, 22, 20, 22));

        // ----- Atas: merek + kata kunci -----
        JPanel atas = new JPanel();
        atas.setOpaque(false);
        atas.setLayout(new BoxLayout(atas, BoxLayout.Y_AXIS));
        atas.add(kiri(Ui.label("Pindai sumber baru", Tema.SANS_SEMIBOLD.deriveFont(17f), Tema.TINTA)));
        atas.add(Box.createVerticalStrut(3));
        atas.add(kiri(Ui.label("Cari kata kunci di banyak web & PDF sekaligus", Tema.SANS.deriveFont(13f), Tema.REDUP)));
        atas.add(Box.createVerticalStrut(20));

        atas.add(kiri(Ui.overline("Kata kunci", Tema.TINTA_2)));
        atas.add(Box.createVerticalStrut(8));
        fieldKunci = new Ui.FieldTeks("mis. Kecerdasan Buatan", Tema.SAMPING_TEKS, Tema.PLACEHOLDER);
        fieldKunci.setDisabledTextColor(Tema.SAMPING_REDUP);
        Ui.Bingkai bKunci = new Ui.Bingkai(fieldKunci, Tema.SAMPING_INPUT, Tema.SAMPING_GARIS, Tema.AKSEN,
                new Insets(0, 14, 0, 14)).pantau(fieldKunci);
        bKunci.setPreferredSize(new Dimension(300, 42));
        bKunci.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        atas.add(kiri(bKunci));
        atas.add(Box.createVerticalStrut(18));

        JPanel judulUrl = new JPanel(new BorderLayout());
        judulUrl.setOpaque(false);
        judulUrl.add(Ui.overline("URL & file", Tema.TINTA_2), BorderLayout.WEST);
        lblJumlahUrl = Ui.label("0 sumber", Tema.MONO.deriveFont(12.5f), Tema.SAMPING_REDUP);
        judulUrl.add(lblJumlahUrl, BorderLayout.EAST);
        judulUrl.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        atas.add(kiri(judulUrl));
        atas.add(Box.createVerticalStrut(8));
        samping.add(atas, BorderLayout.NORTH);

        // ----- Tengah: area URL (ikut melar) -----
        areaUrl = new Ui.AreaTeks("https://contoh.com/artikel\nC:\\Dokumen\\jurnal.pdf\n\nSatu URL atau file per baris.\nFile PDF juga bisa diseret ke sini.",
                Tema.SAMPING_TEKS, Tema.PLACEHOLDER);
        areaUrl.setFont(Tema.MONO.deriveFont(13.5f));
        areaUrl.setBorder(new EmptyBorder(2, 0, 2, 0));
        areaUrl.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e)  { hitungUrl(); }
            public void removeUpdate(DocumentEvent e)  { hitungUrl(); }
            public void changedUpdate(DocumentEvent e) { hitungUrl(); }
        });
        pasangSeretFile(areaUrl);
        JScrollPane spUrl = new JScrollPane(areaUrl);
        spUrl.setOpaque(false);
        spUrl.getViewport().setOpaque(false);
        Ui.scrollTipis(spUrl, Tema.SAMPING_REDUP);
        Ui.Bingkai bUrl = new Ui.Bingkai(spUrl, Tema.SAMPING_INPUT, Tema.SAMPING_GARIS, Tema.AKSEN,
                new Insets(12, 14, 12, 6)).pantau(areaUrl);
        samping.add(bUrl, BorderLayout.CENTER);

        // ----- Bawah: tombol-tombol -----
        JPanel bawah = new JPanel();
        bawah.setOpaque(false);
        bawah.setLayout(new BoxLayout(bawah, BoxLayout.Y_AXIS));
        bawah.add(Box.createVerticalStrut(10));

        tombolFile = new Ui.Tombol("Tambah file PDF / TXT", Ui.Gaya.GELAP_GARIS).ikon(Ui.TAMBAH, false);
        tombolFile.setToolTipText("Pilih satu atau beberapa file dari komputer");
        tombolFile.addActionListener(e -> tambahFile());
        tombolFile.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        bawah.add(kiri(tombolFile));
        bawah.add(Box.createVerticalStrut(8));

        JPanel barisTombol = new JPanel(new GridLayout(1, 2, 8, 0));
        barisTombol.setOpaque(false);
        tombolMuat = new Ui.Tombol("Daftar .txt", Ui.Gaya.GELAP_GARIS).ikon(Ui.BERKAS, false);
        tombolMuat.setToolTipText("Muat daftar URL dari file .txt (satu URL per baris)");
        tombolContoh = new Ui.Tombol("Isi contoh", Ui.Gaya.GELAP_GARIS).ikon(Ui.DAFTAR, false);
        tombolMuat.addActionListener(e -> muatFile());
        tombolContoh.addActionListener(e -> isiContoh());
        barisTombol.add(tombolMuat);
        barisTombol.add(tombolContoh);
        barisTombol.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        bawah.add(kiri(barisTombol));
        bawah.add(Box.createVerticalStrut(18));

        // Pengatur jumlah thread
        JPanel barisThread = new JPanel(new BorderLayout());
        barisThread.setOpaque(false);
        JPanel teksThread = new JPanel();
        teksThread.setOpaque(false);
        teksThread.setLayout(new BoxLayout(teksThread, BoxLayout.Y_AXIS));
        teksThread.add(Ui.overline("Thread paralel", Tema.TINTA_2));
        teksThread.add(Box.createVerticalStrut(3));
        teksThread.add(Ui.label("sumber diproses bersamaan", Tema.SANS.deriveFont(12.5f), Tema.REDUP));
        barisThread.add(teksThread, BorderLayout.WEST);
        JPanel stepper = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        stepper.setOpaque(false);
        tombolKurang = new Ui.Tombol("−", Ui.Gaya.GELAP_GARIS);
        tombolTambah = new Ui.Tombol("+", Ui.Gaya.GELAP_GARIS);
        for (Ui.Tombol t : new Ui.Tombol[] { tombolKurang, tombolTambah }) {
            t.setFont(Tema.SANS_MEDIUM.deriveFont(16f));
            t.setPreferredSize(new Dimension(32, 32));
        }
        lblThread = Ui.label("5", Tema.SANS_SEMIBOLD.deriveFont(17f), Tema.SAMPING_TEKS);
        lblThread.setHorizontalAlignment(SwingConstants.CENTER);
        lblThread.setPreferredSize(new Dimension(30, 34));
        tombolKurang.addActionListener(e -> ubahThread(-1));
        tombolTambah.addActionListener(e -> ubahThread(+1));
        stepper.add(tombolKurang);
        stepper.add(lblThread);
        stepper.add(tombolTambah);
        JPanel tengahStepper = new JPanel(new GridBagLayout());
        tengahStepper.setOpaque(false);
        tengahStepper.add(stepper);
        barisThread.add(tengahStepper, BorderLayout.EAST);
        barisThread.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        bawah.add(kiri(barisThread));
        bawah.add(Box.createVerticalStrut(20));

        lblGalat = Ui.label(" ", Tema.SANS.deriveFont(13f), Tema.MERAH);
        bawah.add(kiri(lblGalat));
        bawah.add(Box.createVerticalStrut(8));

        tombolPindai = new Ui.Tombol("Mulai pindai", Ui.Gaya.PRIMER).ikon(Ui.PANAH, true).petunjuk("Ctrl+Enter");
        tombolPindai.addActionListener(e -> mulaiPindai());
        tombolPindai.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        bawah.add(kiri(tombolPindai));
        samping.add(bawah, BorderLayout.SOUTH);
        return samping;
    }

    // =====================================================================
    //  AREA UTAMA (hasil)
    // =====================================================================
    private JComponent buatAreaUtama() {
        JPanel utama = new JPanel(new BorderLayout());
        utama.setOpaque(false);
        utama.setBorder(new EmptyBorder(2, 0, 0, 0));

        JPanel atas = new JPanel();
        atas.setOpaque(false);
        atas.setLayout(new BoxLayout(atas, BoxLayout.Y_AXIS));

        // ----- Judul -----
        JPanel kepala = new JPanel(new BorderLayout());
        kepala.setOpaque(false);
        JPanel teksKepala = new JPanel();
        teksKepala.setOpaque(false);
        teksKepala.setLayout(new BoxLayout(teksKepala, BoxLayout.Y_AXIS));
        teksKepala.add(Ui.overline("Hasil pemindaian", Tema.REDUP));
        teksKepala.add(Box.createVerticalStrut(4));
        lblJudul = Ui.label("Belum ada pemindaian", Tema.SANS_SEMIBOLD.deriveFont(26f), Tema.TINTA);
        teksKepala.add(lblJudul);
        teksKepala.add(Box.createVerticalStrut(2));
        lblSub = Ui.label("Isi kata kunci dan URL atau file di panel kiri untuk memulai.", Tema.SANS.deriveFont(14.5f), Tema.REDUP);
        teksKepala.add(lblSub);
        kepala.add(teksKepala, BorderLayout.CENTER);

        tombolBukaLaporan = new Ui.Tombol("Buka file laporan", Ui.Gaya.TERANG_GARIS).ikon(Ui.KELUAR, false);
        tombolBukaLaporan.setEnabled(false);
        tombolBukaLaporan.addActionListener(e -> bukaDesktop(hasilTerakhir.fileLaporan));
        tombolBagikan = new Ui.Tombol("Bagikan ke Komunitas", Ui.Gaya.SEKUNDER).ikon(Ui.PANAH, true);
        tombolBagikan.setEnabled(false);
        tombolBagikan.setToolTipText("Kirim hasil ini ke server agar bisa dilihat pengguna lain");
        tombolBagikan.addActionListener(e -> bagikanHasil());
        JPanel kananKepala = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        kananKepala.setOpaque(false);
        kananKepala.add(tombolBukaLaporan);
        kananKepala.add(tombolBagikan);
        kepala.add(kananKepala, BorderLayout.EAST);
        kepala.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
        atas.add(kiri(kepala));
        atas.add(Box.createVerticalStrut(18));

        // ----- Statistik -----
        Ui.PanelBulat kartuStat = new Ui.PanelBulat(new GridLayout(1, 4), Tema.KARTU, Tema.GARIS, 10);
        statistik[0] = new Statistik("Dipindai", "sumber dalam antrean", false);
        statistik[1] = new Statistik("Relevan", "memuat kata kunci", true);
        statistik[2] = new Statistik("Tidak relevan", "tanpa kecocokan", true);
        statistik[3] = new Statistik("Gagal", "tidak dapat diakses", true);
        statistik[1].setAksen(true);
        for (Statistik s : statistik) kartuStat.add(s);
        kartuStat.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        kartuStat.setPreferredSize(new Dimension(600, 96));
        atas.add(kiri(kartuStat));
        atas.add(Box.createVerticalStrut(16));

        // ----- Progres -----
        JPanel barisProgres = new JPanel(new BorderLayout());
        barisProgres.setOpaque(false);
        lblStatus = Ui.label("Siap memindai", Tema.SANS_MEDIUM.deriveFont(13.5f), Tema.TINTA_2);
        lblPersen = Ui.label("0%", Tema.MONO.deriveFont(12.5f), Tema.REDUP);
        barisProgres.add(lblStatus, BorderLayout.WEST);
        barisProgres.add(lblPersen, BorderLayout.EAST);
        barisProgres.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        atas.add(kiri(barisProgres));
        atas.add(Box.createVerticalStrut(8));
        progres = new Ui.ProgresTipis();
        progres.setMaximumSize(new Dimension(Integer.MAX_VALUE, 4));
        atas.add(kiri(progres));
        atas.add(Box.createVerticalStrut(16));

        // ----- Tab -----
        tab = new Ui.TabGaris("Hasil", "Aktivitas thread", "Laporan .txt");
        tab.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        tab.setPendengar(i -> kartuIsi.show(panelIsi, String.valueOf(i)));
        atas.add(kiri(tab));
        atas.add(Box.createVerticalStrut(18));
        utama.add(atas, BorderLayout.NORTH);

        // ----- Isi tab -----
        panelIsi = new JPanel(kartuIsi);
        panelIsi.setOpaque(false);

        daftarHasil = new Ui.DaftarVertikal();
        daftarHasil.setBorder(new EmptyBorder(0, 0, 10, 14));
        JScrollPane spHasil = new JScrollPane(daftarHasil);
        spHasil.setOpaque(false);
        spHasil.getViewport().setOpaque(false);
        Ui.scrollTipis(spHasil, Tema.REDUP);
        spHasil.getViewport().addChangeListener(e -> { }); // menjaga viewport tetap transparan
        daftarHasil.addComponentListener(new java.awt.event.ComponentAdapter() {
            private int lebarLama = -1;
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (daftarHasil.getWidth() != lebarLama) {
                    lebarLama = daftarHasil.getWidth();
                    SwingUtilities.invokeLater(() -> daftarHasil.revalidate());
                }
            }
        });
        tampilkanKeadaanAwal();
        panelIsi.add(spHasil, "0");

        aktivitas = new PanelAktivitas();
        panelIsi.add(aktivitas, "1");
        panelIsi.add(buatPanelLaporan(), "2");

        utama.add(panelIsi, BorderLayout.CENTER);
        return utama;
    }

    private JComponent buatPanelLaporan() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        lblFileLaporan = Ui.label("Laporan akan dibuat otomatis setelah pemindaian selesai.",
                Tema.MONO.deriveFont(13f), Tema.REDUP);
        bar.add(lblFileLaporan, BorderLayout.WEST);
        JPanel tombol = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tombol.setOpaque(false);
        tombolSalin = new Ui.Tombol("Salin", Ui.Gaya.TERANG_GARIS).ikon(Ui.SALIN, false);
        tombolFolder = new Ui.Tombol("Folder output", Ui.Gaya.TERANG_GARIS).ikon(Ui.FOLDER, false);
        tombolBukaFile = new Ui.Tombol("Buka file", Ui.Gaya.TERANG_GARIS).ikon(Ui.KELUAR, false);
        tombolSalin.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(teksLaporan.getText()), null);
            tombolSalin.setText("Tersalin");
            Timer t = new Timer(1500, ev -> tombolSalin.setText("Salin"));
            t.setRepeats(false);
            t.start();
        });
        tombolFolder.addActionListener(e -> bukaDesktop(MesinPemindai.FOLDER_OUTPUT.getAbsoluteFile()));
        tombolBukaFile.addActionListener(e -> bukaDesktop(hasilTerakhir.fileLaporan));
        for (Ui.Tombol t : new Ui.Tombol[] { tombolSalin, tombolFolder, tombolBukaFile }) {
            t.setEnabled(false);
            tombol.add(t);
        }
        bar.add(tombol, BorderLayout.EAST);
        p.add(bar, BorderLayout.NORTH);

        teksLaporan = new JTextArea();
        teksLaporan.setEditable(false);
        teksLaporan.setOpaque(false);
        teksLaporan.setFont(Tema.MONO.deriveFont(14f));
        teksLaporan.setForeground(Tema.TINTA);
        teksLaporan.setSelectionColor(Tema.STABILO);
        teksLaporan.setBorder(null);
        teksLaporan.setText("Belum ada laporan.");
        JScrollPane sp = new JScrollPane(teksLaporan);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        Ui.scrollTipis(sp, Tema.REDUP);
        Ui.PanelBulat kartu = new Ui.PanelBulat(new BorderLayout(), Tema.KARTU, Tema.GARIS, 10);
        kartu.setBorder(new EmptyBorder(20, 24, 16, 12));
        kartu.add(sp, BorderLayout.CENTER);
        p.add(kartu, BorderLayout.CENTER);
        return p;
    }

    /** Satu sel statistik: label, angka besar, keterangan. */
    private static class Statistik extends JPanel {
        private final JLabel angka;
        private final boolean garisKiri;

        Statistik(String judul, String ket, boolean garisKiri) {
            this.garisKiri = garisKiri;
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(new EmptyBorder(14, 20, 12, 14));
            add(Ui.overline(judul, Tema.REDUP));
            add(Box.createVerticalStrut(2));
            angka = Ui.label("—", Tema.SANS_SEMIBOLD.deriveFont(28f), Tema.TINTA);
            add(angka);
            add(Ui.label(ket, Tema.SANS.deriveFont(13f), Tema.REDUP));
        }

        void setAksen(boolean a) { angka.setForeground(a ? Tema.AKSEN : Tema.TINTA); }
        void set(String s)       { angka.setText(s); }

        @Override protected void paintComponent(Graphics g) {
            if (garisKiri) {
                g.setColor(Tema.GARIS_HALUS);
                g.fillRect(0, 16, 1, getHeight() - 32);
            }
        }
    }

    // =====================================================================
    //  ISI TAB HASIL
    // =====================================================================
    private void tampilkanKeadaanAwal() {
        daftarHasil.removeAll();

        JTextArea judul = KartuHasil.teksBungkus("Temukan halaman yang relevan tanpa membuka satu per satu.",
                Tema.SANS_SEMIBOLD.deriveFont(22f), Tema.TINTA);
        JPanel batasJudul = new JPanel(new BorderLayout());
        batasJudul.setOpaque(false);
        batasJudul.add(judul);
        batasJudul.setAlignmentX(LEFT_ALIGNMENT);
        batasJudul.setMaximumSize(new Dimension(640, judul.getPreferredSize().height + 50));
        daftarHasil.add(Box.createVerticalStrut(18));
        daftarHasil.add(batasJudul);
        daftarHasil.add(Box.createVerticalStrut(26));

        JPanel langkah = new JPanel(new GridLayout(1, 3, 14, 0));
        langkah.setOpaque(false);
        langkah.setAlignmentX(LEFT_ALIGNMENT);
        langkah.add(kartuLangkah("01", "Tulis kata kunci", "Frasa yang dicari, misalnya “Kecerdasan Buatan”. Huruf besar-kecil tidak berpengaruh."));
        langkah.add(kartuLangkah("02", "Tambah URL atau file", "Link web, link PDF, atau file PDF/TXT dari laptop. Setiap sumber ditangani thread sendiri."));
        langkah.add(kartuLangkah("03", "Baca hasilnya", "Halaman relevan diurutkan, lengkap dengan cuplikan dan ringkasan. Laporan .txt dibuat otomatis."));
        langkah.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        daftarHasil.add(langkah);
        daftarHasil.add(Box.createVerticalStrut(22));

        JPanel petunjuk = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        petunjuk.setOpaque(false);
        petunjuk.setAlignmentX(LEFT_ALIGNMENT);
        petunjuk.add(Ui.label("Belum punya URL? ", Tema.SANS.deriveFont(14f), Tema.REDUP));
        Ui.Tombol cepat = new Ui.Tombol("Pakai contoh Wikipedia", Ui.Gaya.TERANG_TEKS).ikon(Ui.PANAH, true);
        cepat.setFont(Tema.SANS_MEDIUM.deriveFont(14f));
        cepat.setBorder(new EmptyBorder(0, 0, 0, 0));
        cepat.addActionListener(e -> isiContoh());
        petunjuk.add(cepat);
        petunjuk.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        daftarHasil.add(petunjuk);

        daftarHasil.revalidate();
        daftarHasil.repaint();
    }

    private JComponent kartuLangkah(String no, String judul, String isi) {
        Ui.PanelBulat k = new Ui.PanelBulat(null, Tema.KARTU, Tema.GARIS, 10);
        k.setLayout(new BoxLayout(k, BoxLayout.Y_AXIS));
        k.setBorder(new EmptyBorder(18, 20, 20, 20));
        JLabel n = Ui.label("Langkah " + Integer.parseInt(no), Tema.SANS_SEMIBOLD.deriveFont(13f), Tema.AKSEN);
        n.setAlignmentX(LEFT_ALIGNMENT);
        k.add(n);
        k.add(Box.createVerticalStrut(10));
        JLabel j = Ui.label(judul, Tema.SANS_SEMIBOLD.deriveFont(16f), Tema.TINTA);
        j.setAlignmentX(LEFT_ALIGNMENT);
        k.add(j);
        k.add(Box.createVerticalStrut(6));
        k.add(KartuHasil.teksBungkus(isi, Tema.SANS.deriveFont(14f), Tema.TINTA_2));
        return k;
    }

    private void tampilkanHasil(MesinPemindai.Hasil h) {
        TampilanHasil.isi(daftarHasil, h.kataKunci, h.semua);
    }

    // =====================================================================
    //  AKSI
    // =====================================================================
    private void mulaiPindai() {
        final String kunci = fieldKunci.getText().trim();
        final List<String> urls = MesinPemindai.validasiUrl(Arrays.asList(areaUrl.getText().split("\\r?\\n")));
        if (kunci.isEmpty()) { galat("Isi kata kunci terlebih dahulu."); fieldKunci.requestFocusInWindow(); return; }
        if (urls.isEmpty())  { galat("Masukkan minimal satu URL atau file.");       areaUrl.requestFocusInWindow();    return; }
        galat(" ");

        setSibuk(true);
        tombolBagikan.setEnabled(false);
        tombolBagikan.setText("Bagikan ke Komunitas");
        nRelevan = nKosong = nGagal = 0;
        statistik[0].set(String.valueOf(urls.size()));
        statistik[1].set("0");
        statistik[2].set("0");
        statistik[3].set("0");
        lblJudul.setText("“" + kunci + "”");
        lblSub.setText("Memindai " + urls.size() + " sumber dengan " + Math.min(jumlahThread, urls.size()) + " thread…");
        lblStatus.setText("Memulai thread…");
        lblPersen.setText("0%");
        progres.setNilai(0, Tema.AKSEN);
        tab.setLencana(0, null);
        aktivitas.mulaiBaru(urls);
        tab.pilih(1);

        final int total = urls.size();
        final PemindaiListener pendengar = new PemindaiListener() {
            public void onLog(final String pesan) {
                SwingUtilities.invokeLater(() -> aktivitas.tulisLog("Mesin", pesan));
            }
            public void onMulai(final String url, final String thread) {
                SwingUtilities.invokeLater(() -> aktivitas.tandaiMulai(url, thread));
            }
            public void onSelesai(final HasilScrape h, final int selesai, final int tot) {
                SwingUtilities.invokeLater(() -> {
                    aktivitas.tandaiSelesai(h);
                    aktivitas.tulisLog("Penampung", "setor() hasil " + selesai + "/" + tot + "  ->  notifyAll()");
                    if (!h.isBerhasil()) nGagal++; else if (h.isRelevan()) nRelevan++; else nKosong++;
                    statistik[1].set(String.valueOf(nRelevan));
                    statistik[2].set(String.valueOf(nKosong));
                    statistik[3].set(String.valueOf(nGagal));
                    lblStatus.setText("Memindai… " + selesai + " dari " + tot + " sumber selesai");
                    lblPersen.setText(Math.round(100.0 * selesai / tot) + "%");
                    progres.setNilai((double) selesai / tot, Tema.AKSEN);
                    tombolPindai.petunjuk(selesai + " / " + tot);
                    tombolPindai.repaint();
                });
            }
        };

        // Thread koordinator: menjalankan mesin & menunggu (wait) di luar EDT
        Thread koordinator = new Thread(() -> {
            try {
                final MesinPemindai.Hasil h = MesinPemindai.jalankan(kunci, urls, jumlahThread, pendengar);
                SwingUtilities.invokeLater(() -> selesai(h));
            } catch (final Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    setSibuk(false);
                    galat("Terjadi kesalahan: " + ex.getMessage());
                    aktivitas.tulisLog("Mesin", "ERROR " + ex);
                    aktivitas.selesaiSemua();
                });
            }
        }, "Koordinator");
        koordinator.setDaemon(true);
        koordinator.start();
        tombolPindai.petunjuk("0 / " + total);
    }

    private void selesai(MesinPemindai.Hasil h) {
        hasilTerakhir = h;
        aktivitas.selesaiSemua();
        setSibuk(false);

        String waktu = new SimpleDateFormat("d MMMM yyyy, HH:mm", new Locale("id", "ID")).format(h.waktu);
        lblSub.setText(waktu + "  ·  " + h.semua.size() + " sumber  ·  " + h.jumlahThread + " thread  ·  "
                + String.format(new Locale("id", "ID"), "%.2f detik", h.durasiMs / 1000.0));
        lblStatus.setText("Selesai — " + h.relevan.size() + " dari " + h.semua.size() + " sumber relevan");
        lblPersen.setText("100%");
        progres.setNilai(1, h.relevan.isEmpty() ? Tema.REDUP : Tema.HIJAU);
        tab.setLencana(0, String.valueOf(h.relevan.size()));

        tampilkanHasil(h);
        try {
            teksLaporan.setText(new String(Files.readAllBytes(h.fileLaporan.toPath()), Charset.forName("UTF-8")));
            teksLaporan.setCaretPosition(0);
        } catch (Exception ex) {
            teksLaporan.setText("Gagal membaca laporan: " + ex.getMessage());
        }
        lblFileLaporan.setText(h.fileLaporan.getPath());
        lblFileLaporan.setForeground(Tema.TINTA_2);
        for (Ui.Tombol t : new Ui.Tombol[] { tombolBukaLaporan, tombolSalin, tombolFolder, tombolBukaFile }) {
            t.setEnabled(true);
        }
        tombolBagikan.setEnabled(!h.relevan.isEmpty());
        tombolBagikan.setToolTipText(h.relevan.isEmpty() ? "Hanya hasil dengan sumber relevan yang bisa dibagikan"
                : "Kirim hasil ini ke server agar bisa dilihat pengguna lain");
        halamanRiwayat.muatUlang();
        tab.pilih(0);
    }

    private void setSibuk(boolean sibuk) {
        fieldKunci.setEnabled(!sibuk);
        areaUrl.setEditable(!sibuk);
        tombolMuat.setEnabled(!sibuk);
        tombolFile.setEnabled(!sibuk);
        tombolContoh.setEnabled(!sibuk);
        tombolKurang.setEnabled(!sibuk && jumlahThread > 1);
        tombolTambah.setEnabled(!sibuk && jumlahThread < 10);
        tombolPindai.setEnabled(!sibuk);
        tombolPindai.setText(sibuk ? "Memindai…" : "Mulai pindai");
        tombolPindai.ikon(sibuk ? null : Ui.PANAH, true);
        if (!sibuk) tombolPindai.petunjuk("Ctrl+Enter");
        tombolPindai.repaint();
    }

    private void ubahThread(int d) {
        jumlahThread = Math.max(1, Math.min(10, jumlahThread + d));
        lblThread.setText(String.valueOf(jumlahThread));
        tombolKurang.setEnabled(jumlahThread > 1);
        tombolTambah.setEnabled(jumlahThread < 10);
    }

    private void isiContoh() {
        if (!tombolContoh.isEnabled()) return;
        fieldKunci.setText("Kecerdasan Buatan");
        StringBuilder sb = new StringBuilder();
        for (String u : CONTOH_URL) sb.append(u).append('\n');
        areaUrl.setText(sb.toString().trim());
        areaUrl.setCaretPosition(0);
        galat(" ");
    }

    // =====================================================================
    //  NAVBAR
    // =====================================================================
    private JComponent buatNavbar() {
        JPanel nav = new JPanel(new BorderLayout(28, 0)) {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(Tema.KARTU);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Tema.GARIS);
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        nav.setBorder(new EmptyBorder(0, 28, 0, 22));
        nav.setPreferredSize(new Dimension(100, 58));

        JComponent merek = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = Tema.halus(g);
                Ui.gambarLogo(g2, 0, (getHeight() - 28) / 2f, 28);
                g2.setFont(Tema.SANS_SEMIBOLD.deriveFont(17f));
                g2.setColor(Tema.TINTA);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString("NemuTeks", 38, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        };
        merek.setPreferredSize(new Dimension(140, 58));
        nav.add(merek, BorderLayout.WEST);

        navigasi = new Ui.TabGaris("Pindai", "Komunitas", "Riwayat").tanpaGarisDasar();
        navigasi.setFont(Tema.SANS_MEDIUM.deriveFont(14.5f));
        navigasi.setPreferredSize(new Dimension(400, 58));
        navigasi.setPendengar(this::pindahHalaman);
        nav.add(navigasi, BorderLayout.CENTER);

        tombolStatus = new TombolStatus();
        tombolStatus.addActionListener(e -> {
            if (klien != null && klien.tersambung()) Dialog.infoKoneksi(this, klien, jumlahOnline, this::putuskan);
            else bukaKoneksi();
        });
        JPanel kanan = new JPanel(new GridBagLayout());
        kanan.setOpaque(false);
        kanan.add(tombolStatus);
        nav.add(kanan, BorderLayout.EAST);
        return nav;
    }

    private void pindahHalaman(int i) {
        kartuHalaman.show(panelHalaman, String.valueOf(i));
        if (i == 1) {
            belumDilihat = 0;
            navigasi.setLencana(1, null);
        } else if (i == 2) {
            halamanRiwayat.muatUlang();
        }
    }

    /** Tombol status koneksi di kanan navbar: titik hijau/abu + teks. */
    private static class TombolStatus extends JButton {
        private boolean online;

        TombolStatus() {
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(Tema.SANS_MEDIUM.deriveFont(13.5f));
            set(false, "Offline · Hubungkan");
        }

        void set(boolean online, String teks) {
            this.online = online;
            setText(teks);
            setToolTipText(online ? "Klik untuk melihat detail koneksi" : "Hubungkan ke server Komunitas");
            revalidate();
            repaint();
        }

        @Override public Dimension getPreferredSize() {
            return new Dimension(getFontMetrics(getFont()).stringWidth(getText()) + 44, 34);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.halus(g);
            int w = getWidth(), h = getHeight();
            boolean hover = getModel().isRollover();
            g2.setColor(hover ? new Color(0xF3F5F8) : Tema.KARTU);
            g2.fill(new java.awt.geom.RoundRectangle2D.Float(0, 0, w - 1, h - 1, h, h));
            g2.setColor(online ? new Color(0xBFE3CD) : Tema.SAMPING_GARIS);
            g2.draw(new java.awt.geom.RoundRectangle2D.Float(.5f, .5f, w - 2, h - 2, h, h));
            g2.setColor(online ? Tema.HIJAU : Tema.PLACEHOLDER);
            g2.fill(new java.awt.geom.Ellipse2D.Float(14, h / 2f - 4, 8, 8));
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(Tema.TINTA);
            g2.drawString(getText(), 30, (h + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    // =====================================================================
    //  KOMUNITAS
    // =====================================================================
    private HalamanKomunitas.Aksi aksiKomunitas() {
        return new HalamanKomunitas.Aksi() {
            public void hubungkan()            { bukaKoneksi(); }
            public void muatUlang()            { if (klien != null) klien.mintaDaftar(); }
            public void bukaEntri(int id)      { if (klien != null) klien.mintaEntri(id); }
            public void simpanLaporan(EntriKomunitas e) { simpanLaporanKomunitas(e); }
        };
    }

    /** Pendengar kejadian dari server. Dipanggil dari thread Penerima, jadi semua lewat invokeLater. */
    private KlienKomunitas.Pendengar pendengarKomunitas() {
        return new KlienKomunitas.Pendengar() {
            public void daftar(final List<EntriKomunitas.Ringkas> d) {
                SwingUtilities.invokeLater(() -> halamanKomunitas.setDaftar(d));
            }
            public void entri(final EntriKomunitas e) {
                SwingUtilities.invokeLater(() -> halamanKomunitas.tampilkanEntri(e));
            }
            public void entriBaru(final EntriKomunitas.Ringkas r) {
                SwingUtilities.invokeLater(() -> {
                    halamanKomunitas.tambahEntriBaru(r);
                    if (klien != null && r.pembagi.equals(klien.nama)) return;   // milik sendiri: sudah ada notifikasi sukses
                    if (navigasi.getAktif() != 1) {
                        belumDilihat++;
                        navigasi.setLencana(1, String.valueOf(belumDilihat));
                    }
                    notifikasi.tampilkan(Notifikasi.Jenis.INFO, r.pembagi + " membagikan hasil baru",
                            "“" + r.kataKunci + "” · " + r.jumlahRelevan + " sumber relevan dari " + r.jumlahDipindai,
                            "Lihat di Komunitas", () -> navigasi.pilih(1));
                });
            }
            public void online(final List<String> nama) {
                SwingUtilities.invokeLater(() -> {
                    jumlahOnline = nama.size();
                    halamanKomunitas.setOnline(nama);
                    perbaruiStatus();
                });
            }
            public void dibagikan(final int id) {
                SwingUtilities.invokeLater(() -> {
                    tombolBagikan.setText("Sudah dibagikan");
                    tombolBagikan.setEnabled(false);
                    notifikasi.tampilkan(Notifikasi.Jenis.SUKSES, "Berhasil dibagikan",
                            "Hasil kamu sekarang bisa dilihat semua pengguna di Komunitas.", "Buka Komunitas", () -> navigasi.pilih(1));
                });
            }
            public void galat(final String pesan) {
                SwingUtilities.invokeLater(() -> {
                    if (tombolBagikan.getText().startsWith("Mengirim")) {
                        tombolBagikan.setText("Bagikan ke Komunitas");
                        tombolBagikan.setEnabled(true);
                    }
                    notifikasi.tampilkan(Notifikasi.Jenis.GALAT, "Pesan dari server", pesan, null, null);
                });
            }
            public void terputus(final String alasan) {
                SwingUtilities.invokeLater(() -> {
                    klien = null;
                    halamanKomunitas.setTersambung(false, "");
                    perbaruiStatus();
                    notifikasi.tampilkan(Notifikasi.Jenis.GALAT, "Terputus dari server", alasan
                            + ". Klik status di kanan atas untuk menyambung lagi.", null, null);
                });
            }
        };
    }

    private void bukaKoneksi() {
        Dialog.hubungkan(this, pengaturan, pendengarKomunitas(), k -> {
            klien = k;
            halamanKomunitas.setTersambung(true, k.nama);
            perbaruiStatus();
            String info = k.nama.equals(pengaturan.nama) ? "" : " Nama “" + pengaturan.nama
                    + "” sudah dipakai, jadi kamu masuk sebagai “" + k.nama + "”.";
            notifikasi.tampilkan(Notifikasi.Jenis.SUKSES, "Tersambung ke Komunitas",
                    "Server " + k.host + ":" + k.port + "." + info, null, null);
        });
    }

    private void putuskan() {
        if (klien != null) klien.close();
        klien = null;
        jumlahOnline = 0;
        halamanKomunitas.setTersambung(false, "");
        perbaruiStatus();
    }

    private void perbaruiStatus() {
        if (klien != null && klien.tersambung()) {
            tombolStatus.set(true, klien.nama + " · " + jumlahOnline + " online");
        } else {
            tombolStatus.set(false, "Offline · Hubungkan");
        }
    }

    /** Mengirim hasil pindai terakhir ke server Komunitas. */
    private void bagikanHasil() {
        if (hasilTerakhir == null || hasilTerakhir.relevan.isEmpty()) return;
        if (klien == null || !klien.tersambung()) {
            bukaKoneksi();                                  // sambungkan dulu, lalu pengguna klik Bagikan lagi
            if (klien == null) return;
        }
        String catatan = Dialog.bagikan(this, hasilTerakhir.kataKunci, hasilTerakhir.relevan.size(), hasilTerakhir.semua.size());
        if (catatan == null) return;

        EntriKomunitas e = new EntriKomunitas();
        e.kataKunci = hasilTerakhir.kataKunci;
        e.catatan = catatan;
        e.waktuPindai = hasilTerakhir.waktu.getTime();
        e.durasiMs = hasilTerakhir.durasiMs;
        e.jumlahThread = hasilTerakhir.jumlahThread;
        e.semua = new ArrayList<HasilScrape>(hasilTerakhir.semua);
        try {
            e.laporan = new String(Files.readAllBytes(hasilTerakhir.fileLaporan.toPath()), Charset.forName("UTF-8"));
        } catch (Exception ex) {
            e.laporan = teksLaporan.getText();
        }
        tombolBagikan.setEnabled(false);
        tombolBagikan.setText("Mengirim…");
        klien.bagikan(e);                                   // dikirim lewat thread Pengirim, tidak memblokir tampilan
    }

    /** Menyimpan laporan entri Komunitas ke folder output/ laptop ini. */
    private void simpanLaporanKomunitas(EntriKomunitas e) {
        try {
            File folder = MesinPemindai.FOLDER_OUTPUT;
            if (!folder.exists()) folder.mkdirs();
            File f = nemuteks.ReportWriter.buatFileUnik(folder, "komunitas-" + e.pembagi, new Date(e.waktuBagi));
            try (java.io.BufferedWriter w = new java.io.BufferedWriter(new java.io.OutputStreamWriter(
                    new java.io.FileOutputStream(f), Charset.forName("UTF-8")))) {
                w.write(e.laporan);
            }
            halamanRiwayat.muatUlang();
            notifikasi.tampilkan(Notifikasi.Jenis.SUKSES, "Laporan disimpan", f.getPath(), "Buka di Riwayat",
                    () -> navigasi.pilih(2));
        } catch (Exception ex) {
            notifikasi.tampilkan(Notifikasi.Jenis.GALAT, "Gagal menyimpan laporan", ex.getMessage(), null, null);
        }
    }

    /** Membuat dialog pilih file dengan tampilan asli OS supaya terasa familiar. */
    private JFileChooser buatPemilihFile(File awal) {
        LookAndFeel lama = UIManager.getLookAndFeel();
        JFileChooser fc;
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            fc = new JFileChooser(awal);
        } catch (Exception ex) {
            fc = new JFileChooser(awal);
        } finally {
            try { UIManager.setLookAndFeel(lama); } catch (Exception ignored) { }
        }
        return fc;
    }

    private File folderTerakhir = new File(System.getProperty("user.home"), "Documents");

    /** Menambahkan file PDF/TXT/HTML dari komputer ke daftar sumber. */
    private void tambahFile() {
        JFileChooser fc = buatPemilihFile(folderTerakhir.isDirectory() ? folderTerakhir
                : new File(System.getProperty("user.home")));
        fc.setDialogTitle("Pilih dokumen yang akan dipindai");
        fc.setMultiSelectionEnabled(true);
        fc.setFileFilter(new FileNameExtensionFilter("Dokumen (*.pdf, *.txt, *.html)", "pdf", "txt", "html", "htm"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File[] dipilih = fc.getSelectedFiles();
            if (dipilih.length > 0) folderTerakhir = dipilih[0].getParentFile();
            tambahkanKeDaftar(Arrays.asList(dipilih));
        }
    }

    private void tambahkanKeDaftar(List<File> files) {
        StringBuilder sb = new StringBuilder(areaUrl.getText().replaceAll("\\s+$", ""));
        int n = 0;
        for (File f : files) {
            if (!f.isFile()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(f.getAbsolutePath());
            n++;
        }
        areaUrl.setText(sb.toString());
        galat(n == 0 ? "Tidak ada file yang bisa ditambahkan." : " ");
    }

    /** File bisa diseret dari File Explorer langsung ke kotak URL. Copy-paste teks tetap berfungsi. */
    private void pasangSeretFile(final JTextArea area) {
        final TransferHandler asli = area.getTransferHandler();
        area.setTransferHandler(new TransferHandler() {
            @Override public boolean canImport(TransferSupport dukungan) {
                return dukungan.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor)
                        || asli.canImport(dukungan);
            }
            @Override @SuppressWarnings("unchecked")
            public boolean importData(TransferSupport dukungan) {
                if (dukungan.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) {
                    if (!area.isEditable()) return false;
                    try {
                        tambahkanKeDaftar((List<File>) dukungan.getTransferable()
                                .getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor));
                        return true;
                    } catch (Exception e) {
                        return false;
                    }
                }
                return asli.importData(dukungan);
            }
            @Override public int getSourceActions(JComponent c) { return asli.getSourceActions(c); }
            @Override public void exportAsDrag(JComponent c, java.awt.event.InputEvent e, int aksi) { asli.exportAsDrag(c, e, aksi); }
            @Override public void exportToClipboard(JComponent c, java.awt.datatransfer.Clipboard cb, int aksi) {
                asli.exportToClipboard(c, cb, aksi);
            }
        });
    }

    private void muatFile() {
        JFileChooser fc = buatPemilihFile(new File(".").getAbsoluteFile());
        fc.setDialogTitle("Pilih file daftar URL");
        fc.setFileFilter(new FileNameExtensionFilter("Daftar URL (*.txt)", "txt"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                List<String> isi = Main.bacaFileUrl(fc.getSelectedFile());
                StringBuilder sb = new StringBuilder();
                for (String u : isi) sb.append(u).append('\n');
                areaUrl.setText(sb.toString().trim());
                areaUrl.setCaretPosition(0);
                galat(" ");
            } catch (Exception ex) {
                galat("Gagal membaca file: " + ex.getMessage());
            }
        }
    }

    private void hitungUrl() {
        int n = 0;
        for (String b : areaUrl.getText().split("\\r?\\n")) {
            String t = b.trim();
            if (!t.isEmpty() && !t.startsWith("#")) n++;
        }
        lblJumlahUrl.setText(n + " sumber");
    }

    private void galat(String pesan) {
        lblGalat.setText(pesan);
    }

    private void bukaDesktop(File f) {
        try {
            Desktop.getDesktop().open(f);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Tidak dapat membuka:\n" + f.getAbsolutePath(),
                    "NemuTeks", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static JComponent kiri(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    // =====================================================================
    /** Membuka jendela GUI. Dipanggil dari nemuteks.Main (satu-satunya method main). */
    public static void buka() {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        // Tema lintas-platform agar warna & bentuk komponen kustom tampil sama di semua OS.
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) { }
        Tema.muatFont();
        UIManager.put("ToolTip.background", Tema.TINTA);
        UIManager.put("ToolTip.foreground", Tema.KERTAS);
        UIManager.put("ToolTip.border", BorderFactory.createEmptyBorder(5, 9, 5, 9));
        UIManager.put("ToolTip.font", Tema.SANS.deriveFont(12.5f));

        SwingUtilities.invokeLater(() -> new NemuTeksApp().setVisible(true));
    }
}
