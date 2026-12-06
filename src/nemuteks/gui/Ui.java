package nemuteks.gui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Kumpulan komponen Swing kustom yang digambar sendiri (custom painting)
 * agar tampilan tidak terlihat seperti Swing bawaan.
 */
public final class Ui {

    private Ui() { }

    // =====================================================================
    //  IKON VEKTOR (digambar dengan Graphics2D, tanpa file gambar)
    // =====================================================================
    public interface Ikon {
        void gambar(Graphics2D g, float x, float y, float s, Color c);
    }

    private static void garis(Graphics2D g, Color c, float tebal) {
        g.setColor(c);
        g.setStroke(new BasicStroke(tebal, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    public static final Ikon CARI = (g, x, y, s, c) -> {
        garis(g, c, s * 0.11f);
        g.draw(new Ellipse2D.Float(x + s * .12f, y + s * .12f, s * .56f, s * .56f));
        g.draw(new Line2D.Float(x + s * .62f, y + s * .62f, x + s * .88f, y + s * .88f));
    };
    public static final Ikon BERKAS = (g, x, y, s, c) -> {
        garis(g, c, s * 0.09f);
        Path2D p = new Path2D.Float();
        p.moveTo(x + s * .22f, y + s * .1f); p.lineTo(x + s * .58f, y + s * .1f);
        p.lineTo(x + s * .8f, y + s * .32f); p.lineTo(x + s * .8f, y + s * .9f);
        p.lineTo(x + s * .22f, y + s * .9f); p.closePath();
        g.draw(p);
        g.draw(new Line2D.Float(x + s * .58f, y + s * .1f, x + s * .58f, y + s * .32f));
        g.draw(new Line2D.Float(x + s * .58f, y + s * .32f, x + s * .8f, y + s * .32f));
    };
    public static final Ikon TAMBAH = (g, x, y, s, c) -> {
        garis(g, c, s * 0.09f);
        Path2D p = new Path2D.Float();
        p.moveTo(x + s * .5f, y + s * .1f); p.lineTo(x + s * .22f, y + s * .1f);
        p.lineTo(x + s * .22f, y + s * .9f); p.lineTo(x + s * .8f, y + s * .9f);
        p.lineTo(x + s * .8f, y + s * .45f);
        g.draw(p);
        g.draw(new Line2D.Float(x + s * .68f, y + s * .08f, x + s * .68f, y + s * .36f));
        g.draw(new Line2D.Float(x + s * .54f, y + s * .22f, x + s * .82f, y + s * .22f));
    };
    public static final Ikon FOLDER = (g, x, y, s, c) -> {
        garis(g, c, s * 0.09f);
        Path2D p = new Path2D.Float();
        p.moveTo(x + s * .1f, y + s * .25f); p.lineTo(x + s * .4f, y + s * .25f);
        p.lineTo(x + s * .5f, y + s * .36f); p.lineTo(x + s * .9f, y + s * .36f);
        p.lineTo(x + s * .9f, y + s * .82f); p.lineTo(x + s * .1f, y + s * .82f); p.closePath();
        g.draw(p);
    };
    public static final Ikon DAFTAR = (g, x, y, s, c) -> {
        garis(g, c, s * 0.09f);
        for (int i = 0; i < 3; i++) {
            float yy = y + s * (.25f + i * .25f);
            g.draw(new Line2D.Float(x + s * .12f, yy, x + s * .18f, yy));
            g.draw(new Line2D.Float(x + s * .34f, yy, x + s * .88f, yy));
        }
    };
    public static final Ikon PANAH = (g, x, y, s, c) -> {
        garis(g, c, s * 0.1f);
        g.draw(new Line2D.Float(x + s * .15f, y + s * .5f, x + s * .85f, y + s * .5f));
        g.draw(new Line2D.Float(x + s * .58f, y + s * .24f, x + s * .85f, y + s * .5f));
        g.draw(new Line2D.Float(x + s * .58f, y + s * .76f, x + s * .85f, y + s * .5f));
    };
    public static final Ikon KELUAR = (g, x, y, s, c) -> {
        garis(g, c, s * 0.09f);
        Path2D p = new Path2D.Float();
        p.moveTo(x + s * .45f, y + s * .18f); p.lineTo(x + s * .15f, y + s * .18f);
        p.lineTo(x + s * .15f, y + s * .85f); p.lineTo(x + s * .82f, y + s * .85f);
        p.lineTo(x + s * .82f, y + s * .55f);
        g.draw(p);
        g.draw(new Line2D.Float(x + s * .45f, y + s * .55f, x + s * .86f, y + s * .14f));
        g.draw(new Line2D.Float(x + s * .58f, y + s * .14f, x + s * .86f, y + s * .14f));
        g.draw(new Line2D.Float(x + s * .86f, y + s * .14f, x + s * .86f, y + s * .42f));
    };
    public static final Ikon SALIN = (g, x, y, s, c) -> {
        garis(g, c, s * 0.09f);
        g.draw(new RoundRectangle2D.Float(x + s * .32f, y + s * .32f, s * .54f, s * .54f, s * .12f, s * .12f));
        Path2D p = new Path2D.Float();
        p.moveTo(x + s * .2f, y + s * .66f); p.lineTo(x + s * .14f, y + s * .66f);
        p.lineTo(x + s * .14f, y + s * .14f); p.lineTo(x + s * .66f, y + s * .14f);
        p.lineTo(x + s * .66f, y + s * .2f);
        g.draw(p);
    };

    /** Logo NemuTeks: kotak aksen berisi baris teks dan lensa pembesar. */
    public static void gambarLogo(Graphics2D g, float x, float y, float s) {
        g.setColor(Tema.AKSEN);
        g.fill(new RoundRectangle2D.Float(x, y, s, s, s * .26f, s * .26f));
        garis(g, Color.WHITE, s * 0.075f);
        g.draw(new Line2D.Float(x + s * .22f, y + s * .3f, x + s * .72f, y + s * .3f));
        g.draw(new Line2D.Float(x + s * .22f, y + s * .46f, x + s * .5f, y + s * .46f));
        g.draw(new Line2D.Float(x + s * .22f, y + s * .62f, x + s * .4f, y + s * .62f));
        g.draw(new Ellipse2D.Float(x + s * .5f, y + s * .48f, s * .24f, s * .24f));
        g.draw(new Line2D.Float(x + s * .7f, y + s * .68f, x + s * .8f, y + s * .78f));
    }

    public static Image buatIkonJendela(int ukuran) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(ukuran, ukuran,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Tema.halus(img.getGraphics());
        gambarLogo(g, 0, 0, ukuran);
        g.dispose();
        return img;
    }

    // =====================================================================
    //  LABEL
    // =====================================================================
    public static JLabel label(String teks, Font font, Color warna) {
        JLabel l = new JLabel(teks);
        l.setFont(font);
        l.setForeground(warna);
        return l;
    }

    /** Label kecil untuk judul bagian/kolom, mis. "Kata kunci". */
    public static JLabel overline(String teks, Color warna) {
        String t = teks.isEmpty() ? teks : Character.toUpperCase(teks.charAt(0)) + teks.substring(1);
        return label(t, Tema.SANS_MEDIUM.deriveFont(13f), warna);
    }

    // =====================================================================
    //  PANEL BERSUDUT BULAT
    // =====================================================================
    public static class PanelBulat extends JPanel {
        protected Color latar, tepi;
        protected int radius;

        public PanelBulat(LayoutManager lm, Color latar, Color tepi, int radius) {
            super(lm);
            this.latar = latar;
            this.tepi = tepi;
            this.radius = radius;
            setOpaque(false);
        }

        public void setWarna(Color latar, Color tepi) {
            this.latar = latar;
            this.tepi = tepi;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.halus(g);
            if (latar != null) {
                g2.setColor(latar);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), radius, radius));
            }
            if (tepi != null) {
                g2.setColor(tepi);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new RoundRectangle2D.Float(.5f, .5f, getWidth() - 1, getHeight() - 1, radius, radius));
            }
            g2.dispose();
        }
    }

    /**
     * Bingkai input: membungkus field/area teks, garis tepinya berubah warna
     * saat komponen di dalamnya mendapat fokus.
     */
    public static class Bingkai extends PanelBulat {
        private final Color tepiNormal, tepiFokus;

        public Bingkai(JComponent isi, Color latar, Color tepiNormal, Color tepiFokus, Insets pad) {
            super(new BorderLayout(), latar, tepiNormal, 8);
            this.tepiNormal = tepiNormal;
            this.tepiFokus = tepiFokus;
            setBorder(new EmptyBorder(pad));
            add(isi, BorderLayout.CENTER);
        }

        /** Daftarkan komponen yang fokusnya memengaruhi warna tepi. */
        public Bingkai pantau(Component c) {
            c.addFocusListener(new FocusAdapter() {
                public void focusGained(FocusEvent e) { setWarna(latar, tepiFokus); }
                public void focusLost(FocusEvent e)   { setWarna(latar, tepiNormal); }
            });
            return this;
        }
    }

    // =====================================================================
    //  FIELD & AREA TEKS DENGAN PLACEHOLDER
    // =====================================================================
    public static class FieldTeks extends JTextField {
        private final String placeholder;
        private final Color warnaPlaceholder;

        public FieldTeks(String placeholder, Color teks, Color warnaPlaceholder) {
            this.placeholder = placeholder;
            this.warnaPlaceholder = warnaPlaceholder;
            setOpaque(false);
            setBorder(new EmptyBorder(0, 0, 0, 0));
            setForeground(teks);
            setCaretColor(Tema.AKSEN);
            setSelectionColor(Tema.alfa(Tema.AKSEN, 110));
            setSelectedTextColor(Color.WHITE);
            setFont(Tema.SANS.deriveFont(15f));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty() && !isFocusOwner()) {
                Graphics2D g2 = Tema.halus(g);
                g2.setFont(getFont());
                g2.setColor(warnaPlaceholder);
                FontMetrics fm = g2.getFontMetrics();
                Insets in = getInsets();
                g2.drawString(placeholder, in.left, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        }
    }

    public static class AreaTeks extends JTextArea {
        private final String[] placeholder;
        private final Color warnaPlaceholder;

        public AreaTeks(String placeholder, Color teks, Color warnaPlaceholder) {
            this.placeholder = placeholder.split("\n");
            this.warnaPlaceholder = warnaPlaceholder;
            setOpaque(false);
            setBorder(new EmptyBorder(0, 0, 0, 0));
            setForeground(teks);
            setCaretColor(Tema.AKSEN);
            setSelectionColor(Tema.alfa(Tema.AKSEN, 110));
            setSelectedTextColor(Color.WHITE);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty()) {
                Graphics2D g2 = Tema.halus(g);
                g2.setFont(getFont());
                g2.setColor(warnaPlaceholder);
                FontMetrics fm = g2.getFontMetrics();
                int y = getInsets().top + fm.getAscent();
                for (String b : placeholder) {
                    g2.drawString(b, getInsets().left, y);
                    y += fm.getHeight();
                }
                g2.dispose();
            }
        }
    }

    // =====================================================================
    //  TOMBOL
    // =====================================================================
    public enum Gaya { PRIMER, SEKUNDER, GELAP_GARIS, TERANG_GARIS, TERANG_TEKS }

    public static class Tombol extends JButton {
        private final Gaya gaya;
        private Ikon ikon;
        private String petunjuk;     // teks kecil di sisi kanan, mis. "Ctrl + Enter"
        private boolean ikonDiKanan;

        public Tombol(String teks, Gaya gaya) {
            super(teks);
            this.gaya = gaya;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(Tema.SANS_MEDIUM.deriveFont(gaya == Gaya.PRIMER ? 14.5f : 13.5f));
            setBorder(new EmptyBorder(0, 14, 0, 14));
        }

        public Tombol ikon(Ikon i, boolean diKanan) { this.ikon = i; this.ikonDiKanan = diKanan; return this; }
        public Tombol petunjuk(String p)            { this.petunjuk = p; return this; }

        /** Ukuran maksimum/minimum mengikuti ukuran yang kita hitung sendiri, kecuali diatur manual. */
        @Override
        public Dimension getMaximumSize() {
            return isMaximumSizeSet() ? super.getMaximumSize() : getPreferredSize();
        }

        @Override
        public Dimension getMinimumSize() {
            return isMinimumSizeSet() ? super.getMinimumSize() : getPreferredSize();
        }

        @Override
        public Dimension getPreferredSize() {
            if (isPreferredSizeSet()) return super.getPreferredSize();
            FontMetrics fm = getFontMetrics(getFont());
            int w = fm.stringWidth(getText()) + 32 + (ikon != null ? 24 : 0);
            int h = gaya == Gaya.PRIMER ? 44 : (gaya == Gaya.TERANG_TEKS ? 30 : 36);
            return new Dimension(w, h);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.halus(g);
            ButtonModel m = getModel();
            boolean aktif = isEnabled(), hover = m.isRollover() && aktif, tekan = m.isPressed() && aktif;
            int w = getWidth(), h = getHeight();
            Color latar = null, tepi = null, teks;

            switch (gaya) {
                case PRIMER:
                    latar = !aktif ? new Color(0xA9B8CE) : tekan ? Tema.AKSEN_TUA
                          : hover ? Tema.AKSEN_HOVER : Tema.AKSEN;
                    teks = Color.WHITE;
                    break;
                case SEKUNDER:
                    latar = !aktif ? Tema.GARIS_HALUS : tekan ? new Color(0xD3DEEE) : hover ? new Color(0xDCE6F3) : Tema.AKSEN_MUDA;
                    teks = aktif ? Tema.AKSEN : Tema.REDUP;
                    break;
                case GELAP_GARIS:   // dipakai di kartu formulir (latar putih)
                case TERANG_GARIS:
                    latar = !aktif ? Tema.KERTAS : tekan ? Tema.GARIS_HALUS : hover ? new Color(0xF3F5F8) : Tema.KARTU;
                    tepi = hover && aktif ? new Color(0xC4CAD3) : Tema.SAMPING_GARIS;
                    teks = aktif ? Tema.TINTA : Tema.PLACEHOLDER;
                    break;
                default: // TERANG_TEKS
                    teks = !aktif ? Tema.REDUP : hover ? Tema.AKSEN_HOVER : Tema.AKSEN;
            }

            if (latar != null) {
                g2.setColor(latar);
                g2.fill(new RoundRectangle2D.Float(0, 0, w, h, 8, 8));
            }
            if (tepi != null) {
                g2.setColor(tepi);
                g2.draw(new RoundRectangle2D.Float(.5f, .5f, w - 1, h - 1, 8, 8));
            }

            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int lebarTeks = fm.stringWidth(getText());
            int ukIkon = gaya == Gaya.PRIMER ? 16 : 15;
            int total = lebarTeks + (ikon != null ? ukIkon + 8 : 0);
            int x = petunjuk != null ? 20 : (w - total) / 2;
            int yTeks = (h + fm.getAscent() - fm.getDescent()) / 2;

            if (ikon != null && !ikonDiKanan) {
                ikon.gambar(g2, x, (h - ukIkon) / 2f, ukIkon, teks);
                x += ukIkon + 8;
            }
            g2.setColor(teks);
            g2.drawString(getText(), x, yTeks);
            x += lebarTeks + 8;
            if (ikon != null && ikonDiKanan) {
                ikon.gambar(g2, x, (h - ukIkon) / 2f, ukIkon, teks);
            }
            if (petunjuk != null) {
                g2.setFont(Tema.MONO.deriveFont(12f));
                FontMetrics fm2 = g2.getFontMetrics();
                g2.setColor(new Color(255, 255, 255, aktif ? 150 : 200));
                g2.drawString(petunjuk, w - 20 - fm2.stringWidth(petunjuk), (h + fm2.getAscent() - fm2.getDescent()) / 2);
            }
            g2.dispose();
        }
    }

    // =====================================================================
    //  SCROLLBAR TIPIS
    // =====================================================================
    public static void scrollTipis(JScrollPane sp, final Color jempol) {
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setViewportBorder(null);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.getHorizontalScrollBar().setUnitIncrement(18);
        for (JScrollBar bar : new JScrollBar[] { sp.getVerticalScrollBar(), sp.getHorizontalScrollBar() }) {
            bar.setOpaque(false);
            bar.setPreferredSize(bar.getOrientation() == JScrollBar.VERTICAL ? new Dimension(10, 0) : new Dimension(0, 10));
            bar.setUI(new BasicScrollBarUI() {
                @Override protected JButton createDecreaseButton(int o) { return tombolKosong(); }
                @Override protected JButton createIncreaseButton(int o) { return tombolKosong(); }
                @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { }
                @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
                    if (r.isEmpty()) return;
                    Graphics2D g2 = Tema.halus(g);
                    g2.setColor(isThumbRollover() ? Tema.alfa(jempol, 200) : Tema.alfa(jempol, 120));
                    boolean v = scrollbar.getOrientation() == JScrollBar.VERTICAL;
                    if (v) g2.fill(new RoundRectangle2D.Float(r.x + 3, r.y + 2, 5, r.height - 4, 5, 5));
                    else   g2.fill(new RoundRectangle2D.Float(r.x + 2, r.y + 3, r.width - 4, 5, 5, 5));
                    g2.dispose();
                }
            });
        }
    }

    private static JButton tombolKosong() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        b.setMinimumSize(new Dimension(0, 0));
        b.setMaximumSize(new Dimension(0, 0));
        return b;
    }

    // =====================================================================
    //  PROGRESS BAR TIPIS (dengan animasi halus)
    // =====================================================================
    public static class ProgresTipis extends JComponent {
        private double nilai = 0, target = 0;
        private Color warna = Tema.AKSEN;
        private final Timer animasi;

        public ProgresTipis() {
            setPreferredSize(new Dimension(100, 4));
            animasi = new Timer(16, e -> {
                nilai += (target - nilai) * 0.18;
                if (Math.abs(target - nilai) < 0.002) { nilai = target; ((Timer) e.getSource()).stop(); }
                repaint();
            });
        }

        public void setNilai(double v, Color c) {
            target = Math.max(0, Math.min(1, v));
            warna = c;
            if (target < nilai) nilai = target;
            animasi.start();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.halus(g);
            int h = getHeight();
            g2.setColor(Tema.GARIS);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), h, h, h));
            g2.setColor(warna);
            g2.fill(new RoundRectangle2D.Float(0, 0, (float) (getWidth() * nilai), h, h, h));
            g2.dispose();
        }
    }

    // =====================================================================
    //  CHIP (label kecil berlatar)
    // =====================================================================
    public static class Chip extends JLabel {
        private Color latar;

        public Chip(String teks, Color latar, Color warnaTeks, Font font) {
            super(teks);
            this.latar = latar;
            setFont(font);
            setForeground(warnaTeks);
            setBorder(new EmptyBorder(3, 9, 3, 9));
            setOpaque(false);
        }

        public void setChip(String teks, Color latar, Color warnaTeks) {
            setText(teks);
            this.latar = latar;
            setForeground(warnaTeks);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.halus(g);
            g2.setColor(latar);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // =====================================================================
    //  TAB DENGAN GARIS BAWAH
    // =====================================================================
    public static class TabGaris extends JPanel {
        public interface Pendengar { void dipilih(int indeks); }

        private final List<String> judul = new ArrayList<String>();
        private final List<String> lencana = new ArrayList<String>();
        private final List<Rectangle> area = new ArrayList<Rectangle>();
        private int aktif = 0, hover = -1;
        private Pendengar pendengar;
        private boolean garisDasar = true;

        public TabGaris tanpaGarisDasar() { garisDasar = false; return this; }
        public int getAktif() { return aktif; }

        public TabGaris(String... daftar) {
            setOpaque(false);
            for (String j : daftar) { judul.add(j); lencana.add(null); area.add(new Rectangle()); }
            setPreferredSize(new Dimension(400, 44));
            setFont(Tema.SANS_MEDIUM.deriveFont(14.5f));
            MouseAdapter ma = new MouseAdapter() {
                public void mouseMoved(MouseEvent e) {
                    int h = cari(e.getPoint());
                    if (h != hover) { hover = h; repaint(); }
                    setCursor(Cursor.getPredefinedCursor(h >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                }
                public void mouseExited(MouseEvent e) { hover = -1; repaint(); }
                public void mouseClicked(MouseEvent e) {
                    int i = cari(e.getPoint());
                    if (i >= 0) pilih(i);
                }
            };
            addMouseListener(ma);
            addMouseMotionListener(ma);
        }

        public void setPendengar(Pendengar p) { this.pendengar = p; }
        public void setLencana(int i, String teks) { lencana.set(i, teks); repaint(); }
        public void pilih(int i) {
            aktif = i;
            repaint();
            if (pendengar != null) pendengar.dipilih(i);
        }

        private int cari(Point p) {
            for (int i = 0; i < area.size(); i++) if (area.get(i).contains(p)) return i;
            return -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.halus(g);
            int h = getHeight();
            if (garisDasar) {
                g2.setColor(Tema.GARIS);
                g2.fillRect(0, h - 1, getWidth(), 1);
            }
            int x = 0;
            Font fLencana = Tema.MONO_BOLD.deriveFont(11.5f);
            for (int i = 0; i < judul.size(); i++) {
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                int lebar = fm.stringWidth(judul.get(i));
                int lebarLencana = 0;
                if (lencana.get(i) != null) {
                    lebarLencana = g2.getFontMetrics(fLencana).stringWidth(lencana.get(i)) + 14;
                }
                int total = lebar + (lebarLencana > 0 ? lebarLencana + 8 : 0);
                area.get(i).setBounds(x, 0, total, h);

                boolean ini = i == aktif;
                g2.setColor(ini ? Tema.AKSEN : (i == hover ? Tema.TINTA : Tema.TINTA_2));
                int yTeks = (h + fm.getAscent() - fm.getDescent()) / 2 - 2;
                g2.drawString(judul.get(i), x, yTeks);
                if (lebarLencana > 0) {
                    int lx = x + lebar + 8, lh = 18, ly = (h - lh) / 2 - 2;
                    g2.setColor(ini ? Tema.AKSEN : Tema.AKSEN_MUDA);
                    g2.fill(new RoundRectangle2D.Float(lx, ly, lebarLencana, lh, lh, lh));
                    g2.setFont(fLencana);
                    FontMetrics fm2 = g2.getFontMetrics();
                    g2.setColor(ini ? Color.WHITE : Tema.AKSEN);
                    g2.drawString(lencana.get(i), lx + 7, ly + (lh + fm2.getAscent() - fm2.getDescent()) / 2);
                }
                if (ini) {
                    g2.setColor(Tema.AKSEN);
                    g2.fillRect(x, h - 2, total, 2);
                }
                x += total + 32;
            }
            g2.dispose();
        }
    }

    /** Panel daftar vertikal yang lebarnya mengikuti viewport (untuk JScrollPane). */
    public static class DaftarVertikal extends JPanel implements Scrollable {
        public DaftarVertikal() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setOpaque(false);
        }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 18; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - 40; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
        }
    }

    /** Membungkus komponen agar tingginya tidak melar di BoxLayout. */
    public static JComponent tetapTinggi(final JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }
}
