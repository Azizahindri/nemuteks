package nemuteks.gui;

import nemuteks.HasilScrape;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Menyusun daftar kartu hasil (sumber relevan + sumber yang tidak lolos).
 * Dipakai bersama oleh halaman Pindai dan halaman detail Komunitas.
 */
public final class TampilanHasil {

    private TampilanHasil() { }

    public static void isi(Ui.DaftarVertikal daftar, String kataKunci, List<HasilScrape> semua) {
        daftar.removeAll();

        List<HasilScrape> relevan = new ArrayList<HasilScrape>();
        List<HasilScrape> tersaring = new ArrayList<HasilScrape>();
        for (HasilScrape h : semua) (h.isRelevan() ? relevan : tersaring).add(h);
        Collections.sort(relevan, new Comparator<HasilScrape>() {
            public int compare(HasilScrape a, HasilScrape b) { return b.getFrekuensi() - a.getFrekuensi(); }
        });

        if (relevan.isEmpty()) {
            Ui.PanelBulat kosong = new Ui.PanelBulat(new BorderLayout(0, 6), Tema.KARTU, Tema.GARIS, 10);
            kosong.setBorder(new EmptyBorder(22, 24, 22, 24));
            kosong.add(Ui.label("Kata kunci tidak ditemukan di sumber mana pun.", Tema.SANS_SEMIBOLD.deriveFont(17f), Tema.TINTA),
                    BorderLayout.NORTH);
            kosong.add(Ui.label("Coba kata kunci yang lebih umum, periksa ejaannya, atau tambahkan sumber lain.",
                    Tema.SANS.deriveFont(14f), Tema.TINTA_2), BorderLayout.CENTER);
            kosong.setAlignmentX(Component.LEFT_ALIGNMENT);
            kosong.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
            daftar.add(kosong);
        } else {
            JLabel ket = Ui.label(relevan.size() + " sumber memuat “" + kataKunci
                    + "”, diurutkan dari frekuensi tertinggi", Tema.SANS.deriveFont(13.5f), Tema.REDUP);
            ket.setAlignmentX(Component.LEFT_ALIGNMENT);
            daftar.add(ket);
            daftar.add(Box.createVerticalStrut(12));
            int maks = relevan.get(0).getFrekuensi();
            for (int i = 0; i < relevan.size(); i++) {
                daftar.add(new KartuHasil(i + 1, relevan.get(i), kataKunci, maks));
                daftar.add(Box.createVerticalStrut(12));
            }
        }

        if (!tersaring.isEmpty()) {
            daftar.add(Box.createVerticalStrut(12));
            JLabel o = Ui.overline("Tidak lolos penyaringan (" + tersaring.size() + ")", Tema.REDUP);
            o.setAlignmentX(Component.LEFT_ALIGNMENT);
            daftar.add(o);
            daftar.add(Box.createVerticalStrut(8));
            Ui.PanelBulat kartu = new Ui.PanelBulat(null, Tema.KARTU, Tema.GARIS, 10) {
                public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
            };
            kartu.setLayout(new BoxLayout(kartu, BoxLayout.Y_AXIS));
            kartu.setBorder(new EmptyBorder(4, 20, 4, 20));
            kartu.setAlignmentX(Component.LEFT_ALIGNMENT);
            for (int i = 0; i < tersaring.size(); i++) {
                kartu.add(barisTersaring(tersaring.get(i), i == tersaring.size() - 1));
            }
            daftar.add(kartu);
        }
        daftar.add(Box.createVerticalStrut(10));
        daftar.revalidate();
        daftar.repaint();
        SwingUtilities.invokeLater(() -> {
            daftar.revalidate();
            daftar.scrollRectToVisible(new Rectangle(0, 0, 1, 1));
        });
    }

    private static JComponent barisTersaring(HasilScrape h, final boolean terakhir) {
        JPanel b = new JPanel(new BorderLayout(14, 0)) {
            @Override protected void paintComponent(Graphics g) {
                if (!terakhir) {
                    g.setColor(Tema.GARIS_HALUS);
                    g.fillRect(0, getHeight() - 1, getWidth(), 1);
                }
            }
        };
        b.setOpaque(false);
        b.setPreferredSize(new Dimension(100, 46));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        boolean gagal = !h.isBerhasil();
        Ui.Chip chip = new Ui.Chip(gagal ? "gagal" : "tidak relevan",
                gagal ? Tema.MERAH_MUDA : Tema.GARIS_HALUS, gagal ? Tema.MERAH : Tema.TINTA_2,
                Tema.SANS_MEDIUM.deriveFont(12f));
        JPanel kiriChip = new JPanel(new GridBagLayout());
        kiriChip.setOpaque(false);
        kiriChip.setPreferredSize(new Dimension(104, 46));
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.weightx = 1;
        kiriChip.add(chip, c);
        b.add(kiriChip, BorderLayout.WEST);
        b.add(KartuHasil.labelTautan(h.getUrl()), BorderLayout.CENTER);
        String alasan = gagal ? h.getError() : (h.getJudul() + " · 0 kecocokan");
        if (alasan == null) alasan = "";
        b.add(Ui.label(alasan.length() > 60 ? alasan.substring(0, 59) + "…" : alasan,
                Tema.SANS.deriveFont(13f), Tema.REDUP), BorderLayout.EAST);
        return b;
    }
}
