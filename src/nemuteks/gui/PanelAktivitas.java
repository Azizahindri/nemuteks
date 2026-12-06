package nemuteks.gui;

import nemuteks.HasilScrape;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.text.SimpleDateFormat;
import java.util.*;
import javax.swing.Timer;
import java.util.List;

/**
 * Tab "Aktivitas thread": menampilkan status setiap URL secara langsung
 * (menunggu, sedang dipindai oleh thread berapa, selesai, gagal)
 * dan log bergaya terminal dengan warna berbeda untuk tiap thread.
 */
public class PanelAktivitas extends JPanel {

    private static final Color[] WARNA_THREAD = {
            new Color(0xF08A5D), new Color(0xE9C46A), new Color(0x8FC79A),
            new Color(0x7FB3E0), new Color(0xD99BC0), new Color(0xB8B3A6)
    };

    private static final int TINGGI_BARIS = 48, MAKS_BARIS_TERLIHAT = 4;
    private final JPanel daftarBaris = new JPanel();
    private JScrollPane spBaris;
    private final Map<String, Baris> baris = new LinkedHashMap<String, Baris>();
    private final JTextPane log = new JTextPane();
    private final SimpleDateFormat jam = new SimpleDateFormat("HH:mm:ss.SSS");
    private final Timer denyut;
    private float fase = 0;

    public PanelAktivitas() {
        super(new BorderLayout(0, 16));
        setOpaque(false);

        // ---------- Status per URL ----------
        JPanel atas = new JPanel(new BorderLayout(0, 10));
        atas.setOpaque(false);
        atas.add(Ui.overline("Status per sumber", Tema.REDUP), BorderLayout.NORTH);

        daftarBaris.setLayout(new BoxLayout(daftarBaris, BoxLayout.Y_AXIS));
        daftarBaris.setOpaque(false);
        Ui.PanelBulat kartuBaris = new Ui.PanelBulat(new BorderLayout(), Tema.KARTU, Tema.GARIS, 10);
        kartuBaris.setBorder(new EmptyBorder(6, 20, 6, 8));
        JPanel pembungkus = new JPanel(new BorderLayout());
        pembungkus.setOpaque(false);
        pembungkus.setBorder(new EmptyBorder(0, 0, 0, 12));
        pembungkus.add(daftarBaris, BorderLayout.NORTH);
        spBaris = new JScrollPane(pembungkus);
        spBaris.setOpaque(false);
        spBaris.getViewport().setOpaque(false);
        spBaris.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        Ui.scrollTipis(spBaris, Tema.REDUP);
        kartuBaris.add(spBaris, BorderLayout.CENTER);
        atas.add(kartuBaris, BorderLayout.CENTER);
        add(atas, BorderLayout.NORTH);

        // ---------- Log terminal ----------
        JPanel bawah = new JPanel(new BorderLayout(0, 10));
        bawah.setOpaque(false);
        bawah.add(Ui.overline("Log thread", Tema.REDUP), BorderLayout.NORTH);

        log.setEditable(false);
        log.setOpaque(false);
        log.setFont(Tema.MONO.deriveFont(13f));
        log.setForeground(Tema.LOG_TEKS);
        log.setBorder(new EmptyBorder(0, 0, 0, 0));
        log.setSelectionColor(Tema.alfa(Tema.AKSEN, 120));
        JScrollPane sp = new JScrollPane(log);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        Ui.scrollTipis(sp, Tema.LOG_REDUP);
        Ui.PanelBulat kartuLog = new Ui.PanelBulat(new BorderLayout(), Tema.LOG_LATAR, null, 10);
        kartuLog.setBorder(new EmptyBorder(16, 20, 16, 12));
        kartuLog.add(sp, BorderLayout.CENTER);
        bawah.add(kartuLog, BorderLayout.CENTER);
        add(bawah, BorderLayout.CENTER);

        tampilkanKosong();
        addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentResized(java.awt.event.ComponentEvent e) { aturTinggiBaris(jumlahBaris); }
        });

        denyut = new Timer(40, e -> {
            fase += 0.08f;
            for (Baris b : baris.values()) if (b.status == Status.JALAN) b.repaint();
        });
    }

    // ------------------------------------------------------------------
    //  API dipanggil dari NemuTeksApp (selalu di Event Dispatch Thread)
    // ------------------------------------------------------------------

    public void mulaiBaru(List<String> urls) {
        daftarBaris.removeAll();
        baris.clear();
        for (int i = 0; i < urls.size(); i++) {
            Baris b = new Baris(urls.get(i), i == urls.size() - 1);
            baris.put(urls.get(i), b);
            daftarBaris.add(b);
        }
        log.setText("");
        aturTinggiBaris(urls.size());
        daftarBaris.revalidate();
        daftarBaris.repaint();
        denyut.start();
    }

    public void tandaiMulai(String url, String thread) {
        Baris b = baris.get(url);
        if (b != null) b.set(Status.JALAN, thread, "memindai…");
        tulisLog(thread, "mulai memindai  " + url);
    }

    public void tandaiSelesai(HasilScrape h) {
        Baris b = baris.get(h.getUrl());
        String ket;
        Status st;
        if (!h.isBerhasil()) {
            st = Status.GAGAL;
            ket = "gagal · " + pendekkan(h.getError(), 40);
        } else if (h.getFrekuensi() > 0) {
            st = Status.RELEVAN;
            ket = h.getFrekuensi() + " cocok · " + h.getDurasiMs() + " ms";
        } else {
            st = Status.KOSONG;
            ket = "0 cocok · " + h.getDurasiMs() + " ms";
        }
        if (b != null) b.set(st, h.getNamaThread(), ket);
        tulisLog(h.getNamaThread(), "selesai         " + h.getUrl() + "  ->  "
                + (h.isBerhasil() ? h.getFrekuensi() + " kecocokan" : "GAGAL (" + h.getError() + ")"));
    }

    public void tulisLog(String sumber, String pesan) {
        StyledDocument doc = log.getStyledDocument();
        try {
            SimpleAttributeSet waktu = new SimpleAttributeSet();
            StyleConstants.setForeground(waktu, Tema.LOG_REDUP);
            SimpleAttributeSet tag = new SimpleAttributeSet();
            StyleConstants.setForeground(tag, warnaThread(sumber));
            StyleConstants.setBold(tag, true);
            SimpleAttributeSet teks = new SimpleAttributeSet();
            StyleConstants.setForeground(teks, Tema.LOG_TEKS);

            doc.insertString(doc.getLength(), jam.format(new Date()) + "  ", waktu);
            doc.insertString(doc.getLength(), String.format("%-11s", sumber), tag);
            doc.insertString(doc.getLength(), pesan + "\n", teks);
            log.setCaretPosition(doc.getLength());
        } catch (BadLocationException ignored) { }
    }

    public void selesaiSemua() {
        denyut.stop();
        for (Baris b : baris.values()) b.repaint();
    }

    private int jumlahBaris = 1;

    /** Tinggi daftar status = sebanyak baris yang ada, tapi maksimal separuh tinggi panel. */
    private void aturTinggiBaris(int n) {
        jumlahBaris = n;
        int butuh = n * TINGGI_BARIS;
        int batas = getHeight() > 0 ? Math.max(TINGGI_BARIS * 2, (getHeight() - 70) / 2) : MAKS_BARIS_TERLIHAT * TINGGI_BARIS;
        int tinggi = Math.min(butuh, batas);
        if (tinggi < butuh) tinggi = Math.max(TINGGI_BARIS * 2, (tinggi / TINGGI_BARIS) * TINGGI_BARIS - TINGGI_BARIS / 2);
        spBaris.setPreferredSize(new Dimension(100, tinggi));
        revalidate();
    }

    private void tampilkanKosong() {
        JLabel kosong = Ui.label("Belum ada pemindaian. Status tiap sumber dan thread akan tampil di sini.",
                Tema.SANS.deriveFont(14f), Tema.REDUP);
        kosong.setBorder(new EmptyBorder(14, 0, 14, 0));
        daftarBaris.add(kosong);
        aturTinggiBaris(1);
        tulisLog("NemuTeks", "siap. Masukkan kata kunci dan URL, lalu tekan Mulai Pindai.");
    }

    private static Color warnaThread(String nama) {
        if (nama.startsWith("Thread-")) {
            try {
                int n = Integer.parseInt(nama.substring(7));
                return WARNA_THREAD[(n - 1) % (WARNA_THREAD.length - 1)];
            } catch (NumberFormatException ignored) { }
        }
        return WARNA_THREAD[WARNA_THREAD.length - 1];
    }

    private static String pendekkan(String s, int maks) {
        if (s == null) return "";
        return s.length() <= maks ? s : s.substring(0, maks - 1) + "…";
    }

    // ------------------------------------------------------------------

    private enum Status { MENUNGGU, JALAN, RELEVAN, KOSONG, GAGAL }

    /** Satu baris status URL. */
    private class Baris extends JPanel {
        Status status = Status.MENUNGGU;
        private final boolean terakhir;
        private final JLabel lblUrl, lblKet;
        private final Ui.Chip chipThread;

        Baris(String url, boolean terakhir) {
            super(new BorderLayout(14, 0));
            this.terakhir = terakhir;
            setOpaque(false);
            setBorder(new EmptyBorder(0, 26, 0, 0));
            setPreferredSize(new Dimension(100, TINGGI_BARIS));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, TINGGI_BARIS));
            setAlignmentX(LEFT_ALIGNMENT);

            boolean lokal = nemuteks.MesinPemindai.isLokal(url);
            String tampil = lokal ? new java.io.File(url).getName() + "   (file)" : url;
            lblUrl = Ui.label(tampil, Tema.MONO.deriveFont(13.5f), Tema.TINTA);
            lblUrl.setToolTipText(url);
            add(lblUrl, BorderLayout.CENTER);

            JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
            kanan.setOpaque(false);
            chipThread = new Ui.Chip("antre", Tema.GARIS_HALUS, Tema.REDUP, Tema.MONO.deriveFont(12f));
            lblKet = Ui.label("menunggu", Tema.SANS.deriveFont(13.5f), Tema.REDUP);
            lblKet.setHorizontalAlignment(SwingConstants.RIGHT);
            lblKet.setPreferredSize(new Dimension(300, 20));
            kanan.add(chipThread);
            kanan.add(lblKet);
            JPanel bungkus = new JPanel(new GridBagLayout());
            bungkus.setOpaque(false);
            bungkus.add(kanan);
            add(bungkus, BorderLayout.EAST);
        }

        void set(Status s, String thread, String ket) {
            status = s;
            Color wt = warnaThread(thread);
            chipThread.setChip(thread, Tema.alfa(wt, 60), Tema.TINTA);
            lblKet.setText(ket);
            switch (s) {
                case RELEVAN: lblKet.setForeground(Tema.HIJAU); break;
                case GAGAL:   lblKet.setForeground(Tema.MERAH); break;
                case JALAN:   lblKet.setForeground(Tema.AKSEN); break;
                default:      lblKet.setForeground(Tema.REDUP);
            }
            lblUrl.setForeground(s == Status.KOSONG || s == Status.GAGAL ? Tema.REDUP : Tema.TINTA);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.halus(g);
            int cy = getHeight() / 2;
            Color c;
            switch (status) {
                case JALAN:   c = Tema.AKSEN; break;
                case RELEVAN: c = Tema.HIJAU; break;
                case GAGAL:   c = Tema.MERAH; break;
                case KOSONG:  c = Tema.REDUP; break;
                default:      c = Tema.GARIS;
            }
            if (status == Status.JALAN) {
                float r = 7 + 5 * (float) ((Math.sin(fase * 2) + 1) / 2);
                g2.setColor(Tema.alfa(Tema.AKSEN, 50));
                g2.fill(new Ellipse2D.Float(5 - r + 4, cy - r, r * 2, r * 2));
            }
            g2.setColor(c);
            if (status == Status.MENUNGGU) {
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new Ellipse2D.Float(4, cy - 5, 10, 10));
            } else {
                g2.fill(new Ellipse2D.Float(4, cy - 5, 10, 10));
            }
            if (!terakhir) {
                g2.setColor(Tema.GARIS_HALUS);
                g2.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
            g2.dispose();
        }
    }
}
