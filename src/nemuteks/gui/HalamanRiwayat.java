package nemuteks.gui;

import nemuteks.MesinPemindai;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.NodeList;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.util.PDFTextStripper;
import java.text.SimpleDateFormat;

public class HalamanRiwayat extends JPanel {

    private final Ui.DaftarVertikal daftar = new Ui.DaftarVertikal();
    private final JEditorPane penampil = new JEditorPane();
    private final JLabel lblFile = Ui.label(
            "Pilih laporan di sebelah kiri",
            Tema.MONO.deriveFont(13f),
            Tema.REDUP
    );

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

        judul.add(Ui.label(
                "Riwayat",
                Tema.SANS_SEMIBOLD.deriveFont(26f),
                Tema.TINTA
        ));

        judul.add(Box.createVerticalStrut(2));

        judul.add(Ui.label(
                "Laporan hasil pindai yang tersimpan di folder output.",
                Tema.SANS.deriveFont(14f),
                Tema.REDUP
        ));

        kepala.add(judul, BorderLayout.CENTER);

        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        kanan.setOpaque(false);

        Ui.Tombol muat = new Ui.Tombol(
                "Muat ulang", Ui.Gaya.TERANG_GARIS
        );

        Ui.Tombol folder = new Ui.Tombol(
                "Buka folder", Ui.Gaya.TERANG_GARIS
        ).ikon(Ui.FOLDER, false);

        muat.addActionListener(e -> muatUlang());

        folder.addActionListener(e -> {
            try {
                Desktop.getDesktop().open(
                        MesinPemindai.FOLDER_OUTPUT.getAbsoluteFile()
                );
            } catch (Exception ignored) { }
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

        Ui.PanelBulat kartu = new Ui.PanelBulat(
                new BorderLayout(0, 12),
                Tema.KARTU, Tema.GARIS, 10
        );

        kartu.setBorder(new EmptyBorder(16, 22, 14, 12));

        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.add(lblFile, BorderLayout.WEST);

        Ui.Tombol buka = new Ui.Tombol(
                "Buka file", Ui.Gaya.TERANG_GARIS
        ).ikon(Ui.KELUAR, false);

        buka.addActionListener(e -> {
            if (dipilih != null) {
                try {
                    Desktop.getDesktop().open(dipilih);
                } catch (Exception ignored) { }
            }
        });

        JPanel tombol = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 10, 0)
        );

        tombol.setOpaque(false);
        tombol.add(buka);
        bar.add(tombol, BorderLayout.EAST);

        kartu.add(bar, BorderLayout.NORTH);

        penampil.setEditable(false);
        penampil.setContentType("text/html");
        penampil.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        penampil.setBackground(Tema.KARTU);
        penampil.setBorder(new EmptyBorder(8, 8, 8, 8));
        penampil.setText(htmlLaporan(""));

        JScrollPane sp = new JScrollPane(penampil);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);

        Ui.scrollTipis(sp, Tema.REDUP);
        kartu.add(sp, BorderLayout.CENTER);

        isi.add(kartu, BorderLayout.CENTER);
        add(isi, BorderLayout.CENTER);

        muatUlang();
    }

    public void muatUlang() {
        daftar.removeAll();
        dipilih = null;
        itemDipilih = null;

        File[] files = MesinPemindai.FOLDER_OUTPUT.listFiles(
                new FilenameFilter() {
                    public boolean accept(File folder, String nama) {
                        nama = nama.toLowerCase(Locale.ROOT);

                        return nama.endsWith(".pdf")
                                || nama.endsWith(".docx")
                                || nama.endsWith(".txt");
                    }
                }
        );

        List<File> urut = files == null
                ? new ArrayList<File>()
                : new ArrayList<File>(Arrays.asList(files));

        Collections.sort(urut, new Comparator<File>() {
            public int compare(File a, File b) {
                return Long.compare(
                        b.lastModified(), a.lastModified()
                );
            }
        });

        for (File file : urut) {
            Item item = new Item(file, bacaInfo(file));
            daftar.add(item);
            daftar.add(Box.createVerticalStrut(8));
        }

        if (urut.isEmpty()) {
            JLabel kosong = Ui.label(
                    "Belum ada laporan.",
                    Tema.SANS.deriveFont(14f),
                    Tema.REDUP
            );

            kosong.setAlignmentX(Component.LEFT_ALIGNMENT);
            daftar.add(kosong);
        }

        daftar.revalidate();
        daftar.repaint();

        if (!urut.isEmpty()) {
            pilih((Item) daftar.getComponent(0));
        } else {
            lblFile.setText("Belum ada laporan");
            penampil.setText(htmlLaporan(""));
        }
    }

    private void pilih(Item item) {
        if (itemDipilih != null) {
            itemDipilih.setWarna(Tema.KARTU, Tema.GARIS);
        }

        itemDipilih = item;
        item.setWarna(Tema.AKSEN_MUDA, Tema.AKSEN);

        dipilih = item.file;

        lblFile.setText(item.file.getName());
        lblFile.setForeground(Tema.TINTA_2);

        try {
            penampil.setText(htmlLaporan(bacaIsi(item.file)));
            penampil.setCaretPosition(0);
        } catch (Exception e) {
            penampil.setText(htmlLaporan(
                    "Gagal membaca laporan: " + e.getMessage()
            ));
        }
    }

    private static String htmlLaporan(String isi) {
        StringBuilder html = new StringBuilder();
        html.append("<html><head><style>")
            .append("body{font-family:Arial,sans-serif;color:#26323E;background:#FFFFFF;")
            .append("font-size:10pt;margin:8px 12px;}")
            .append("h1{font-size:19pt;color:#1D364E;margin:4px 0 5px;}")
            .append("h2{font-size:11pt;color:#1D364E;border-bottom:1px solid #DAE2E9;")
            .append("padding-bottom:6px;margin-top:22px;}")
            .append(".sub{color:#677583;font-size:9pt;margin-bottom:16px;}")
            .append(".meta{background:#F4F7FA;border:1px solid #DAE2E9;")
            .append("padding:10px 12px;margin:12px 0;border-radius:6px;}")
            .append(".stats{background:#F4F7FA;border:1px solid #DAE2E9;")
            .append("padding:10px 12px;margin:8px 0;border-radius:6px;}")
            .append(".label{font-size:8pt;color:#677583;font-weight:bold;}")
            .append(".value{font-size:11pt;color:#1D364E;font-weight:bold;}")
            .append(".record{border:1px solid #DAE2E9;padding:10px 12px;")
            .append("margin:10px 0;border-radius:6px;}")
            .append(".recordTitle{font-size:11pt;font-weight:bold;color:#26323E;}")
            .append(".url{font-size:8pt;color:#2F6791;}")
            .append(".muted{font-size:9pt;color:#677583;}")
            .append("p{line-height:1.45;margin:6px 0;}")
            .append("</style></head><body>");

        String[] lines = (isi == null ? "" : isi).split("\\r?\\n");
        boolean adaIsi = false;
        boolean dalamRecord = false;

        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            adaIsi = true;

            if (line.startsWith("LAPORAN HASIL")) {
                html.append("<div class='sub'>NemuTeks · WEB CONTENT ANALYSIS</div>")
                    .append("<h1>PEMINDAIAN DAN ANALISIS WEB</h1>");
            } else if (line.startsWith("Kata Kunci Dicari")
                    || line.startsWith("Waktu Eksekusi")) {
                html.append("<div class='meta'><p>")
                    .append("<span class='label'>")
                    .append(escapeHtml(sebelumDuaTitik(line)))
                    .append("</span><br><b>")
                    .append(escapeHtml(nilai(line)))
                    .append("</b></p></div>");
            } else if (line.startsWith("Total Dipindai")
                    || line.startsWith("Sumber Relevan")
                    || line.startsWith("Sumber Tidak Relevan")
                    || line.startsWith("Sumber Gagal")) {
                html.append("<div class='stats'><span class='label'>")
                    .append(escapeHtml(sebelumDuaTitik(line)))
                    .append("</span><br><span class='value'>")
                    .append(escapeHtml(nilai(line)))
                    .append("</span></div>");
            } else if (line.matches("^\\[\\d+\\].*")) {
                if (dalamRecord) html.append("</div>");
                dalamRecord = true;
                html.append("<div class='record'><div class='label'>")
                    .append(escapeHtml(line.replaceAll("^\\[(\\d+)\\].*", "HASIL RELEVAN  $1")))
                    .append("</div>");
            } else if (line.startsWith("SUMBER TIDAK RELEVAN")
                    || line.startsWith("SUMBER GAGAL DIBACA")) {
                if (dalamRecord) {
                    html.append("</div>");
                    dalamRecord = false;
                }
                html.append("<h2>").append(escapeHtml(line)).append("</h2>");
            } else if (line.startsWith("- Judul Halaman")) {
                html.append("<p class='recordTitle'>")
                    .append(escapeHtml(nilai(line))).append("</p>");
            } else if (line.startsWith("- URL Sumber")
                    || line.startsWith("- File Sumber")) {
                html.append("<p class='url'>")
                    .append(escapeHtml(nilai(line))).append("</p>");
            } else if (line.startsWith("- ")) {
                html.append("<p><span class='label'>")
                    .append(escapeHtml(sebelumDuaTitik(line.substring(2))))
                    .append("</span> ")
                    .append(escapeHtml(nilai(line.substring(2))))
                    .append("</p>");
            } else if (line.startsWith("x ") || line.startsWith("! ")) {
                html.append("<p class='muted'>")
                    .append(escapeHtml(line.substring(2))).append("</p>");
            } else {
                html.append("<p>").append(escapeHtml(line)).append("</p>");
            }
        }

        if (dalamRecord) html.append("</div>");
        if (!adaIsi) {
            html.append("<h1>Pratinjau laporan</h1>")
                .append("<p class='muted'>Pilih laporan di sebelah kiri untuk melihat isinya.</p>");
        }
        html.append("</body></html>");
        return html.toString();
    }

    private static String sebelumDuaTitik(String teks) {
        int p = teks.indexOf(':');
        return p < 0 ? teks : teks.substring(0, p).trim();
    }

    private static String escapeHtml(String teks) {
        if (teks == null) return "";
        return teks.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String bacaIsi(File file) throws Exception {
        String nama = file.getName().toLowerCase(Locale.ROOT);

        if (nama.endsWith(".pdf")) {
            PDDocument dokumen = PDDocument.load(file);

            try {
                return new PDFTextStripper().getText(dokumen);
            } finally {
                dokumen.close();
            }
        }

        if (nama.endsWith(".docx")) {
            try (ZipFile zip = new ZipFile(file)) {
                ZipEntry bagian = zip.getEntry("word/document.xml");

                if (bagian == null) {
                    throw new IOException(
                            "Isi dokumen DOCX tidak ditemukan."
                    );
                }

                DocumentBuilderFactory factory =
                        DocumentBuilderFactory.newInstance();

                factory.setFeature(
                        "http://apache.org/xml/features/disallow-doctype-decl",
                        true
                );

                factory.setFeature(
                        "http://xml.org/sax/features/external-general-entities",
                        false
                );

                factory.setFeature(
                        "http://xml.org/sax/features/external-parameter-entities",
                        false
                );

                org.w3c.dom.Document xml;

                try (InputStream input = zip.getInputStream(bagian)) {
                    xml = factory.newDocumentBuilder().parse(input);
                }

                NodeList paragraf =
                        xml.getElementsByTagName("w:p");

                StringBuilder hasil = new StringBuilder();

                for (int i = 0; i < paragraf.getLength(); i++) {
                    NodeList teks = (
                            (org.w3c.dom.Element) paragraf.item(i)
                    ).getElementsByTagName("w:t");

                    for (int j = 0; j < teks.getLength(); j++) {
                        hasil.append(teks.item(j).getTextContent());
                    }

                    hasil.append('\n');
                }

                return hasil.toString();
            }
        }

        return new String(
                java.nio.file.Files.readAllBytes(file.toPath()),
                StandardCharsets.UTF_8
        );
    }

    private static String[] bacaInfo(File file) {
        String kunci = "(tanpa kata kunci)";
        String total = "";
        String relevan = "";

        try (BufferedReader pembaca = new BufferedReader(
                new StringReader(bacaIsi(file)))) {

            String baris;

            for (int i = 0;
                 i < 18 && (baris = pembaca.readLine()) != null;
                 i++) {

                if (baris.startsWith("Kata Kunci Dicari")) {
                    kunci = nilai(baris).replace("\"", "");
                }

                if (baris.startsWith("Total Dipindai")
                        || baris.startsWith("Total URL Dipindai")) {
                    total = angkaAwal(nilai(baris));
                }

                if (baris.startsWith("Sumber Relevan")
                        || baris.startsWith("URL Relevan")) {
                    relevan = angkaAwal(nilai(baris));
                }
            }

        } catch (Exception ignored) { }

        return new String[]{kunci, total, relevan};
    }

    private static String nilai(String baris) {
        int posisi = baris.indexOf(':');

        return posisi < 0
                ? ""
                : baris.substring(posisi + 1).trim();
    }

    private static String angkaAwal(String teks) {
        StringBuilder hasil = new StringBuilder();

        for (char c : teks.toCharArray()) {
            if (Character.isDigit(c)) {
                hasil.append(c);
            } else if (hasil.length() > 0) {
                break;
            }
        }

        return hasil.toString();
    }

    private class Item extends Ui.PanelBulat {
        final File file;

        Item(File file, String[] info) {
            super(null, Tema.KARTU, Tema.GARIS, 10);

            this.file = file;

            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(new EmptyBorder(12, 16, 12, 16));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JLabel judul = Ui.label(
                    "\"" + info[0] + "\"",
                    Tema.SANS_SEMIBOLD.deriveFont(15f),
                    Tema.TINTA
            );

            add(judul);
            add(Box.createVerticalStrut(3));

            String waktu = new SimpleDateFormat(
                    "d MMM yyyy, HH:mm",
                    new Locale("id", "ID")
            ).format(new Date(file.lastModified()));

            String keterangan = info[2].isEmpty()
                    ? waktu
                    : waktu + " · " + info[2]
                    + " relevan dari " + info[1];

            add(Ui.label(
                    keterangan,
                    Tema.SANS.deriveFont(13f),
                    Tema.REDUP
            ));

            MouseAdapter klik = new MouseAdapter() {
                public void mouseClicked(MouseEvent e) {
                    pilih(Item.this);
                }
            };

            addMouseListener(klik);

            for (Component komponen : getComponents()) {
                komponen.addMouseListener(klik);
            }
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(
                    Integer.MAX_VALUE,
                    getPreferredSize().height
            );
        }
    }
}