package nemuteks.gui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Notifikasi kecil (toast) di pojok kanan bawah jendela, hilang sendiri setelah beberapa detik.
 * Dipakai untuk kabar dari server, mis. "andi membagikan ...".
 */
public class Notifikasi {

    public enum Jenis { INFO, SUKSES, GALAT }

    private final JFrame jendela;
    private final List<JComponent> tampil = new ArrayList<JComponent>();

    public Notifikasi(JFrame jendela) {
        this.jendela = jendela;
        jendela.addComponentListener(new ComponentAdapter() {
            public void componentResized(ComponentEvent e) { susun(); }
        });
    }

    /** Menampilkan notifikasi. aksi boleh null; jika ada, muncul tombol teks (mis. "Lihat"). */
    public void tampilkan(Jenis jenis, String judul, String isi, String teksAksi, Runnable aksi) {
        final Kotak k = new Kotak(jenis, judul, isi, teksAksi, aksi);
        JLayeredPane lapisan = jendela.getLayeredPane();
        lapisan.add(k, JLayeredPane.POPUP_LAYER);
        tampil.add(0, k);
        while (tampil.size() > 3) tutup(tampil.get(tampil.size() - 1));
        susun();
        Timer t = new Timer(jenis == Jenis.GALAT ? 8000 : 6000, e -> tutup(k));
        t.setRepeats(false);
        t.start();
    }

    private void tutup(JComponent k) {
        tampil.remove(k);
        jendela.getLayeredPane().remove(k);
        jendela.getLayeredPane().repaint();
        susun();
    }

    private void susun() {
        JLayeredPane l = jendela.getLayeredPane();
        int y = l.getHeight() - 20;
        for (JComponent k : tampil) {
            Dimension d = k.getPreferredSize();
            y -= d.height;
            k.setBounds(l.getWidth() - d.width - 24, y, d.width, d.height);
            y -= 10;
        }
        l.revalidate();
        l.repaint();
    }

    private class Kotak extends JPanel {
        private final Color warna;

        Kotak(Jenis jenis, String judul, String isi, String teksAksi, final Runnable aksi) {
            super(new BorderLayout(0, 4));
            setOpaque(false);
            setBorder(new EmptyBorder(14, 20, 14, 16));
            warna = jenis == Jenis.GALAT ? Tema.MERAH : jenis == Jenis.SUKSES ? Tema.HIJAU : Tema.AKSEN;

            JPanel atas = new JPanel(new BorderLayout(10, 0));
            atas.setOpaque(false);
            atas.add(Ui.label(Dialog.html(judul, 270), Tema.SANS_SEMIBOLD.deriveFont(14f), Tema.TINTA), BorderLayout.CENTER);
            Ui.Tombol x = new Ui.Tombol("×", Ui.Gaya.TERANG_TEKS);
            x.setFont(Tema.SANS.deriveFont(18f));
            x.setPreferredSize(new Dimension(24, 22));
            x.addActionListener(e -> tutup(this));
            atas.add(x, BorderLayout.EAST);
            add(atas, BorderLayout.NORTH);

            if (isi != null && !isi.isEmpty()) {
                add(Ui.label(Dialog.html(isi, 290), Tema.SANS.deriveFont(13.5f), Tema.TINTA_2), BorderLayout.CENTER);
            }
            if (aksi != null) {
                JPanel bawah = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                bawah.setOpaque(false);
                Ui.Tombol b = new Ui.Tombol(teksAksi, Ui.Gaya.TERANG_TEKS).ikon(Ui.PANAH, true);
                b.setBorder(new EmptyBorder(0, 0, 0, 0));
                b.addActionListener(e -> { tutup(this); aksi.run(); });
                bawah.add(b);
                add(bawah, BorderLayout.SOUTH);
            }
        }

        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(360, d.height);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.halus(g);
            int w = getWidth(), h = getHeight();
            for (int i = 6; i >= 1; i--) {                       // bayangan lembut
                g2.setColor(new Color(16, 24, 40, 5));
                g2.fill(new RoundRectangle2D.Float(-i + 2, -i + 4, w + 2 * i - 4, h + 2 * i - 4, 14 + i, 14 + i));
            }
            g2.setColor(Tema.KARTU);
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 10, 10));
            g2.setColor(Tema.GARIS);
            g2.draw(new RoundRectangle2D.Float(.5f, .5f, w - 2, h - 2, 10, 10));
            g2.setColor(warna);
            g2.fill(new RoundRectangle2D.Float(0, 0, 4, h - 1, 4, 4));
            g2.dispose();
        }
    }
}
