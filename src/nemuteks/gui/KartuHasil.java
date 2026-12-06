package nemuteks.gui;

import nemuteks.HasilScrape;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.DefaultHighlighter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.RoundRectangle2D;
import java.net.URI;
import java.text.NumberFormat;
import java.util.Collections;
import java.util.Locale;

/**
 * Kartu untuk satu halaman yang relevan: peringkat, judul, URL,
 * frekuensi, bar relevansi, cuplikan (kata kunci distabilo) dan ringkasan.
 */
public class KartuHasil extends Ui.PanelBulat {

    private static final NumberFormat ANGKA = NumberFormat.getIntegerInstance(new Locale("id", "ID"));

    public KartuHasil(int peringkat, HasilScrape h, String kataKunci, int frekuensiMaks) {
        super(new BorderLayout(20, 0), Tema.KARTU, Tema.GARIS, 10);
        setBorder(new EmptyBorder(20, 22, 22, 26));
        setAlignmentX(LEFT_ALIGNMENT);

        // ---------- Kolom kiri: nomor peringkat ----------
        JPanel kiri = new JPanel();
        kiri.setOpaque(false);
        kiri.setLayout(new BoxLayout(kiri, BoxLayout.Y_AXIS));
        JLabel nomor = Ui.label("#" + peringkat, Tema.SANS_SEMIBOLD.deriveFont(26f),
                peringkat == 1 ? Tema.AKSEN : Tema.REDUP);
        kiri.add(nomor);
        if (peringkat == 1) {
            JLabel teratas = Ui.label("Teratas", Tema.SANS_MEDIUM.deriveFont(11.5f), Tema.AKSEN);
            kiri.add(teratas);
        }
        kiri.setPreferredSize(new Dimension(52, 60));
        add(kiri, BorderLayout.WEST);

        // ---------- Kolom kanan: isi ----------
        JPanel isi = new JPanel();
        isi.setOpaque(false);
        isi.setLayout(new BoxLayout(isi, BoxLayout.Y_AXIS));

        JTextArea judul = teksBungkus(h.getJudul(), Tema.SANS_SEMIBOLD.deriveFont(17f), Tema.TINTA);
        isi.add(judul);
        isi.add(jarak(4));
        isi.add(labelTautan(h.getUrl()));
        isi.add(jarak(14));

        // Baris info
        JPanel info = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        info.setOpaque(false);
        info.setAlignmentX(LEFT_ALIGNMENT);
        Font fChip = Tema.SANS_MEDIUM.deriveFont(12.5f);
        String jenis = h.getJenis() + (h.getHalaman() > 0 ? " \u00B7 " + h.getHalaman() + " hlm" : "")
                + (h.isLokal() ? " \u00B7 file lokal" : "");
        info.add(new Ui.Chip(jenis, Tema.GARIS_HALUS, Tema.TINTA_2, fChip));
        info.add(Box.createHorizontalStrut(6));
        info.add(new Ui.Chip(h.getFrekuensi() + "× ditemukan", Tema.AKSEN_MUDA, Tema.AKSEN, fChip));
        info.add(Box.createHorizontalStrut(6));
        info.add(new Ui.Chip(ANGKA.format(h.getUkuranTeks()) + " karakter", Tema.GARIS_HALUS, Tema.TINTA_2, fChip));
        info.add(Box.createHorizontalStrut(6));
        info.add(new Ui.Chip(h.getNamaThread() + " · " + h.getDurasiMs() + " ms", Tema.GARIS_HALUS, Tema.TINTA_2, fChip));
        info.setMaximumSize(new Dimension(Integer.MAX_VALUE, info.getPreferredSize().height));
        isi.add(info);
        isi.add(jarak(14));
        isi.add(new BarRelevansi(frekuensiMaks == 0 ? 0 : (double) h.getFrekuensi() / frekuensiMaks, peringkat == 1));
        isi.add(jarak(18));

        // Cuplikan
        isi.add(overline("Cuplikan"));
        isi.add(jarak(6));
        JTextArea cuplikan = teksBungkus(h.getCuplikan(), Tema.SANS.deriveFont(14f), Tema.TINTA_2);
        stabilo(cuplikan, kataKunci);
        isi.add(cuplikan);
        isi.add(jarak(16));

        // Ringkasan
        isi.add(overline("Ringkasan isi"));
        isi.add(jarak(6));
        JTextArea ringkasan = teksBungkus(h.getRingkasan(), Tema.SANS.deriveFont(15f), Tema.TINTA);
        isi.add(ringkasan);

        add(isi, BorderLayout.CENTER);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    // ------------------------------------------------------------------

    static JTextArea teksBungkus(String teks, Font font, Color warna) {
        JTextArea t = new JTextArea(teks);
        t.setFont(font);
        t.setForeground(warna);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setEditable(false);
        t.setOpaque(false);
        t.setBorder(null);
        t.setFocusable(false);
        t.setAlignmentX(LEFT_ALIGNMENT);
        t.setCursor(Cursor.getDefaultCursor());
        return t;
    }

    /** Menandai setiap kemunculan kata kunci (kata utuh) dengan warna stabilo. */
    private static void stabilo(JTextArea t, String kunci) {
        if (kunci.trim().isEmpty()) return;
        DefaultHighlighter.DefaultHighlightPainter cat = new DefaultHighlighter.DefaultHighlightPainter(Tema.STABILO);
        java.util.regex.Matcher m = nemuteks.PencariKata.pola(kunci).matcher(t.getText());
        while (m.find()) {
            try { t.getHighlighter().addHighlight(m.start(), m.end(), cat); } catch (Exception ignored) { }
        }
    }

    static JLabel overline(String teks) {
        JLabel l = Ui.overline(teks, Tema.REDUP);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    static Component jarak(int px) {
        Component c = Box.createVerticalStrut(px);
        ((JComponent) c).setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    /** URL (dibuka di browser) atau path file (dibuka dengan aplikasi bawaan) yang bisa diklik. */
    static JLabel labelTautan(final String url) {
        final boolean lokal = nemuteks.MesinPemindai.isLokal(url);
        final Font biasa = Tema.MONO.deriveFont(13f);
        final Font garisBawah = biasa.deriveFont(Collections.singletonMap(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON));
        final JLabel l = Ui.label(url, biasa, Tema.REDUP);
        l.setAlignmentX(LEFT_ALIGNMENT);
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.setToolTipText(lokal ? "Buka file" : "Buka di browser");
        l.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { l.setForeground(Tema.AKSEN); l.setFont(garisBawah); }
            public void mouseExited(MouseEvent e)  { l.setForeground(Tema.REDUP); l.setFont(biasa); }
            public void mouseClicked(MouseEvent e) {
                try {
                    if (lokal) Desktop.getDesktop().open(new java.io.File(url));
                    else Desktop.getDesktop().browse(new URI(url));
                } catch (Exception ignored) { }
            }
        });
        return l;
    }

    /** Bar tipis yang menunjukkan relevansi relatif terhadap halaman teratas. */
    static class BarRelevansi extends JComponent {
        private final double nilai;
        private final boolean teratas;

        BarRelevansi(double nilai, boolean teratas) {
            this.nilai = nilai;
            this.teratas = teratas;
            setAlignmentX(LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(200, 16));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 16));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.halus(g);
            String teks = "Relevansi " + Math.round(nilai * 100) + "%";
            g2.setFont(Tema.MONO.deriveFont(12f));
            FontMetrics fm = g2.getFontMetrics();
            int lebarTeks = fm.stringWidth(teks);
            int lebarBar = getWidth() - lebarTeks - 14;
            int y = getHeight() / 2 - 2;
            g2.setColor(Tema.GARIS_HALUS);
            g2.fill(new RoundRectangle2D.Float(0, y, lebarBar, 4, 4, 4));
            g2.setColor(teratas ? Tema.AKSEN : new Color(0x8FA6C8));
            g2.fill(new RoundRectangle2D.Float(0, y, (float) (lebarBar * nilai), 4, 4, 4));
            g2.setColor(Tema.REDUP);
            g2.drawString(teks, getWidth() - lebarTeks, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }
}
