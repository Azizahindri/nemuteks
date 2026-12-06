package nemuteks.gui;

import nemuteks.MesinPemindai;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.*;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;

/**
 * Halaman Riwayat: daftar laporan .txt yang tersimpan di folder output/ laptop ini.
 * Setiap file dibaca dengan BufferedReader untuk mengambil kata kunci dan jumlah sumber relevan.
 */
public class HalamanRiwayat extends JPanel {

    private static final Charset UTF8 = Charset.forName("UTF-8");

    private final Ui.DaftarVertikal daftar = new Ui.DaftarVertikal();
    private final JTextArea penampil = new JTextArea();
    private final JLabel lblFile = Ui.label("Pilih laporan di sebelah kiri", Tema.MONO.deriveFont(13f), Tema.REDUP);
    private File dipilih;
    private Item itemDipilih;

    public HalamanRiwayat() {
        super(new BorderLayout(0, 18));
        setOpaque(false);
        setBorder(new EmptyBorder(26, 32, 22, 32));

        JPanel kepala = new JPanel(new BorderLayout(20, 0));
        kepala.setOpaque(false);
        JPanel judul = new JPanel();
        judul.setOpaque(false);
        judul.setLayout(new BoxLayout(judul, BoxLayout.Y_AXIS));
        judul.add(Ui.label("Riwayat", Tema.SANS_SEMIBOLD.deriveFont(26f), Tema.TINTA));
        judul.add(Box.createVerticalStrut(2));
        judul.add(Ui.label("Laporan hasil pindai yang tersimpan di laptop ini (folder output).",
                Tema.SANS.deriveFont(14f), Tema.REDUP));
        kepala.add(judul, BorderLayout.CENTER);
        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        kanan.setOpaque(false);
        Ui.Tombol muat = new Ui.Tombol("Muat ulang", Ui.Gaya.TERANG_GARIS);
        Ui.Tombol folder = new Ui.Tombol("Buka folder", Ui.Gaya.TERANG_GARIS).ikon(Ui.FOLDER, false);
        muat.addActionListener(e -> muatUlang());
        folder.addActionListener(e -> {
            try { Desktop.getDesktop().open(MesinPemindai.FOLDER_OUTPUT.getAbsoluteFile()); } catch (Exception ignored) { }
        });
        kanan.add(muat);
        kanan.add(folder);
        kepala.add(kanan, BorderLayout.EAST);
        add(kepala, BorderLayout.NORTH);

        JPanel isi = new JPanel(new BorderLayout(20, 0));
        isi.setOpaque(false);

        daftar.setBorder(new EmptyBorder(0, 0, 10, 10));
        JScrollPane spDaftar = new JScrollPane(daftar);
        spDaftar.setOpaque(false);
        spDaftar.getViewport().setOpaque(false);
        spDaftar.setPreferredSize(new Dimension(360, 100));
        Ui.scrollTipis(spDaftar, Tema.REDUP);
        isi.add(spDaftar, BorderLayout.WEST);

        Ui.PanelBulat kartu = new Ui.PanelBulat(new BorderLayout(0, 12), Tema.KARTU, Tema.GARIS, 10);
        kartu.setBorder(new EmptyBorder(16, 22, 14, 12));
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.add(lblFile, BorderLayout.WEST);
        Ui.Tombol buka = new Ui.Tombol("Buka file", Ui.Gaya.TERANG_GARIS).ikon(Ui.KELUAR, false);
        buka.addActionListener(e -> {
            if (dipilih != null) try { Desktop.getDesktop().open(dipilih); } catch (Exception ignored) { }
        });
        JPanel bk = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        bk.setOpaque(false);
        bk.add(buka);
        bar.add(bk, BorderLayout.EAST);
        kartu.add(bar, BorderLayout.NORTH);
        penampil.setEditable(false);
        penampil.setOpaque(false);
        penampil.setFont(Tema.MONO.deriveFont(13.5f));
        penampil.setForeground(Tema.TINTA);
        penampil.setSelectionColor(Tema.STABILO);
        penampil.setBorder(null);
        JScrollPane sp = new JScrollPane(penampil);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        Ui.scrollTipis(sp, Tema.REDUP);
        kartu.add(sp, BorderLayout.CENTER);
        isi.add(kartu, BorderLayout.CENTER);
        add(isi, BorderLayout.CENTER);

        muatUlang();
    }

    /** Membaca ulang isi folder output/. */
    public void muatUlang() {
        daftar.removeAll();
        File[] files = MesinPemindai.FOLDER_OUTPUT.listFiles(new FilenameFilter() {
            public boolean accept(File d, String n) { return n.endsWith(".txt"); }
        });
        List<File> urut = files == null ? new ArrayList<File>() : new ArrayList<File>(Arrays.asList(files));
        Collections.sort(urut, new Comparator<File>() {
            public int compare(File a, File b) { return Long.compare(b.lastModified(), a.lastModified()); }
        });
        for (File f : urut) {
            Item it = new Item(f, bacaInfo(f));
            daftar.add(it);
            daftar.add(Box.createVerticalStrut(8));
        }
        if (urut.isEmpty()) {
            JLabel l = Ui.label("Belum ada laporan. Hasil pindai akan muncul di sini.", Tema.SANS.deriveFont(14f), Tema.REDUP);
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            daftar.add(l);
        }
        daftar.revalidate();
        daftar.repaint();
        if (!urut.isEmpty() && (dipilih == null || !dipilih.exists())) {
            pilih((Item) daftar.getComponent(0));
        }
    }

    private void pilih(Item it) {
        if (itemDipilih != null) itemDipilih.setWarna(Tema.KARTU, Tema.GARIS);
        itemDipilih = it;
        it.setWarna(Tema.AKSEN_MUDA, Tema.AKSEN);
        dipilih = it.file;
        lblFile.setText(it.file.getName());
        lblFile.setForeground(Tema.TINTA_2);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(it.file), UTF8))) {
            StringBuilder sb = new StringBuilder();
            String baris;
            while ((baris = r.readLine()) != null) sb.append(baris).append('\n');
            penampil.setText(sb.toString());
            penampil.setCaretPosition(0);
        } catch (IOException e) {
            penampil.setText("Gagal membaca file: " + e.getMessage());
        }
    }

    /** Mengambil kata kunci & jumlah sumber dari bagian kepala laporan. */
    private static String[] bacaInfo(File f) {
        String kunci = "(tanpa kata kunci)", total = "", relevan = "";
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), UTF8))) {
            String baris;
            for (int i = 0; i < 15 && (baris = r.readLine()) != null; i++) {
                if (baris.startsWith("Kata Kunci Dicari")) kunci = nilai(baris).replace("\"", "");
                else if (baris.startsWith("Total Dipindai") || baris.startsWith("Total URL Dipindai")) total = angkaAwal(nilai(baris));
                else if (baris.startsWith("Sumber Relevan") || baris.startsWith("URL Relevan")) relevan = angkaAwal(nilai(baris));
            }
        } catch (IOException ignored) { }
        return new String[] { kunci, total, relevan };
    }

    private static String nilai(String baris) {
        int i = baris.indexOf(':');
        return i < 0 ? "" : baris.substring(i + 1).trim();
    }

    private static String angkaAwal(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) { if (Character.isDigit(c)) sb.append(c); else if (sb.length() > 0) break; }
        return sb.toString();
    }

    private class Item extends Ui.PanelBulat {
        final File file;

        Item(File f, String[] info) {
            super(null, Tema.KARTU, Tema.GARIS, 10);
            this.file = f;
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(new EmptyBorder(12, 16, 12, 16));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            JLabel j = Ui.label("“" + info[0] + "”", Tema.SANS_SEMIBOLD.deriveFont(15f), Tema.TINTA);
            add(j);
            add(Box.createVerticalStrut(3));
            String waktu = new SimpleDateFormat("d MMM yyyy, HH:mm", new Locale("id", "ID")).format(new Date(f.lastModified()));
            String ket = info[2].isEmpty() ? waktu : waktu + "  ·  " + info[2] + " relevan dari " + info[1];
            add(Ui.label(ket, Tema.SANS.deriveFont(13f), Tema.REDUP));
            MouseAdapter ma = new MouseAdapter() {
                public void mouseClicked(MouseEvent e) { pilih(Item.this); }
            };
            addMouseListener(ma);
            for (Component c : getComponents()) c.addMouseListener(ma);
        }

        @Override public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }
}
