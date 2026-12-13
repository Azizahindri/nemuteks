
package nemuteks;

import java.awt.Color;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.apache.pdfbox.exceptions.COSVisitorException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.edit.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.PDTrueTypeFont;

public final class ReportWriter {

    private static final Locale ID = new Locale("id", "ID");
    private static final float PAGE_W = PDPage.PAGE_SIZE_A4.getWidth();
    private static final float PAGE_H = PDPage.PAGE_SIZE_A4.getHeight();
    private static final float MARGIN = 48f;
    private static final float BODY_BOTTOM = 62f;
    private static final float BODY_WIDTH = PAGE_W - (MARGIN * 2);

    private static final Color NAVY = new Color(29, 54, 78);
    private static final Color BLUE = new Color(47, 103, 145);
    private static final Color INK = new Color(38, 50, 62);
    private static final Color MUTED = new Color(103, 117, 131);
    private static final Color LINE = new Color(218, 226, 233);
    private static final Color PALE = new Color(244, 247, 250);
    private static final Color WHITE = Color.WHITE;

    public enum Format {
        PDF("pdf"), DOCX("docx");

        public final String ekstensi;

        Format(String ekstensi) {
            this.ekstensi = ekstensi;
        }

        @Override
        public String toString() {
            return name() + " (." + ekstensi + ")";
        }
    }

    private ReportWriter() { }

    public static File tulis(
            List<HasilScrape> semua, String kataKunci,
            Date waktu, File folder) throws Exception {
        return tulis(semua, kataKunci, waktu, folder, null, Format.PDF);
    }

    public static File tulis(
            List<HasilScrape> semua, String kataKunci,
            Date waktu, File folder, String namaPengguna) throws Exception {
        return tulis(semua, kataKunci, waktu,
                folder, namaPengguna, Format.PDF);
    }

    public static File tulis(
            List<HasilScrape> semua, String kataKunci,
            Date waktu, File folder, String namaPengguna,
            Format format) throws Exception {

        return tulisIsi(
                buatIsi(semua, kataKunci, waktu),
                folder, namaPengguna, waktu, format
        );
    }

    public static File tulisIsi(
            String isi, File folder, String namaPengguna,
            Date waktu, Format format) throws Exception {

        if (format == null) format = Format.PDF;
        if (waktu == null) waktu = new Date();

        if (!folder.exists() && !folder.mkdirs()) {
            throw new IOException(
                    "Folder output tidak bisa dibuat: " + folder.getPath()
            );
        }

        File file = buatFileUnik(folder, namaPengguna, waktu, format);

        try {
            if (format == Format.PDF) {
                tulisPdfFormal(isi, file);
            } else {
                tulisDocx(isi, file);
            }
            return file;

        } catch (Exception e) {
            file.delete();
            throw e;
        }
    }

    private static File buatFileUnik(
            File folder, String namaPengguna,
            Date waktu, Format format) throws IOException {

        String awalan = "laporan_";

        if (namaPengguna != null && !namaPengguna.trim().isEmpty()) {
            String aman = namaPengguna.trim().toLowerCase()
                    .replaceAll("[^a-z0-9]+", "-")
                    .replaceAll("^-|-$", "");

            if (!aman.isEmpty()) awalan += aman + "_";
        }

        String dasar = awalan
                + new SimpleDateFormat("yyyyMMdd_HHmmss").format(waktu);

        File file = new File(folder, dasar + "." + format.ekstensi);

        for (int nomor = 2; !file.createNewFile(); nomor++) {
            file = new File(
                    folder,
                    dasar + "_" + nomor + "." + format.ekstensi
            );
        }

        return file;
    }

    public static String buatIsi(
            List<HasilScrape> semua,
            String kataKunci,
            Date waktu) {

        List<HasilScrape> relevan = new ArrayList<HasilScrape>();
        List<HasilScrape> tidakRelevan = new ArrayList<HasilScrape>();
        List<HasilScrape> gagal = new ArrayList<HasilScrape>();

        for (HasilScrape h : semua) {
            if (!h.isBerhasil()) gagal.add(h);
            else if (h.isRelevan()) relevan.add(h);
            else tidakRelevan.add(h);
        }

        Collections.sort(relevan, new Comparator<HasilScrape>() {
            public int compare(HasilScrape a, HasilScrape b) {
                return Integer.compare(
                        b.getFrekuensi(), a.getFrekuensi()
                );
            }
        });

        NumberFormat angka = NumberFormat.getIntegerInstance(ID);
        StringBuilder isi = new StringBuilder();

        baris(isi, "LAPORAN HASIL PEMINDAIAN DAN ANALISIS WEB");
        baris(isi, "Kata Kunci Dicari : \"" + kataKunci + "\"");
        baris(isi, "Waktu Eksekusi    : " + formatWaktu(waktu));
        baris(isi, "Total Dipindai    : " + semua.size() + " sumber (URL/file)");
        baris(isi, "Sumber Relevan    : " + relevan.size() + " sumber (Ditemukan kecocokan)");
        baris(isi, "Sumber Tidak Relevan : " + tidakRelevan.size() + " sumber");
        baris(isi, "Sumber Gagal      : " + gagal.size() + " sumber");
        baris(isi, "");

        int nomor = 1;

        for (HasilScrape h : relevan) {
            baris(isi, "[" + nomor + "] RANKING #" + nomor);
            baris(isi, "- Judul Halaman : " + bersih(h.getJudul()));

            baris(isi,
                    (h.isLokal() ? "- File Sumber   : " : "- URL Sumber    : ")
                    + bersih(h.getUrl())
            );

            baris(isi, "- Jenis         : " + h.getJenis()
                    + (h.getHalaman() > 0
                        ? " (" + h.getHalaman() + " halaman)" : ""));

            baris(isi, "- Frekuensi     : Ditemukan "
                    + h.getFrekuensi() + " kali");

            baris(isi, "- Ukuran Teks   : "
                    + angka.format(h.getUkuranTeks()) + " karakter");

            baris(isi, "- Cuplikan Teks : " + bersih(h.getCuplikan()));
            baris(isi, "- Ringkasan Isi : " + bersih(h.getRingkasan()));
            baris(isi, "");

            nomor++;
        }

        if (!tidakRelevan.isEmpty()) {
            baris(isi, "SUMBER TIDAK RELEVAN");

            for (HasilScrape h : tidakRelevan) {
                baris(isi, "x " + h.getUrl());
            }

            baris(isi, "");
        }

        if (!gagal.isEmpty()) {
            baris(isi, "SUMBER GAGAL DIBACA");

            for (HasilScrape h : gagal) {
                baris(isi, " ! " + h.getUrl()
                        + " (" + h.getError() + ")");
            }
        }

        return isi.toString();
    }

    // Membuat dokumen PDF dengan tata letak formal.
    private static void tulisPdfFormal(String isi, File file)
            throws IOException {

        ParsedReport report = parseReport(isi);
        PDDocument dokumen = new PDDocument();

        try {
            PDFont regular = loadFont(
                    dokumen, "assets/fonts/FiraSans-Regular.ttf",
                    PDType1Font.HELVETICA
            );

            PDFont medium = loadFont(
                    dokumen, "assets/fonts/FiraSans-Medium.ttf",
                    PDType1Font.HELVETICA_BOLD
            );

            PDFont bold = loadFont(
                    dokumen, "assets/fonts/FiraSans-SemiBold.ttf",
                    PDType1Font.HELVETICA_BOLD
            );

            PdfLayout layout = new PdfLayout(
                    dokumen, regular, medium, bold
            );

            layout.newPage(false);

            renderCover(layout, report);
            renderResults(layout, report);
            renderLists(layout, report);

            layout.closePage();

            try {
                dokumen.save(file);
            } catch (COSVisitorException e) {
                throw new IOException("Gagal menyimpan PDF.", e);
            }

        } finally {
            dokumen.close();
        }
    }

    // Memakai Fira Sans dari assets dan menyediakan font cadangan.
    private static PDFont loadFont(
            PDDocument doc, String path, PDFont fallback) {

        File file = new File(path);

        if (!file.isFile()) return fallback;

        try {
            return PDTrueTypeFont.loadTTF(doc, file);
        } catch (Exception e) {
            return fallback;
        }
    }

    // Halaman pembuka laporan.
    private static void renderCover(
            PdfLayout p, ParsedReport r) throws IOException {

        p.text("LAPORAN HASIL", MARGIN, 93,
                p.medium, 10, BLUE);

        p.text("PEMINDAIAN DAN ANALISIS WEB",
                MARGIN, 112, p.bold, 22, NAVY);

        p.text(
                "Hasil penelusuran konten dari sumber web dan dokumen lokal",
                MARGIN, 143, p.regular, 9.5f, MUTED
        );

        p.line(MARGIN, 165, PAGE_W - MARGIN, 165, BLUE, 2.2f);

        float boxY = 184;

        p.box(MARGIN, boxY, BODY_WIDTH, 82, PALE, LINE);

        p.text("INFORMASI PEMINDAIAN",
                MARGIN + 14, boxY + 12, p.bold, 8, BLUE);

        p.text("KATA KUNCI",
                MARGIN + 14, boxY + 32, p.medium, 7, MUTED);

        p.text(
                r.keyword.isEmpty() ? "-" : r.keyword,
                MARGIN + 14, boxY + 45, p.bold, 11, INK
        );

        p.text("WAKTU PELAKSANAAN",
                MARGIN + 280, boxY + 32, p.medium, 7, MUTED);

        p.text(
                r.time.isEmpty() ? "-" : r.time,
                MARGIN + 280, boxY + 45, p.bold, 9.5f, INK
        );

        float cardY = 282;
        float gap = 9;
        float cardW = (BODY_WIDTH - gap * 3) / 4;

        statCard(p, MARGIN, cardY, cardW,
                "TOTAL SUMBER", Integer.toString(r.total), NAVY);

        statCard(p, MARGIN + cardW + gap, cardY, cardW,
                "RELEVAN", Integer.toString(r.relevant), BLUE);

        statCard(p, MARGIN + (cardW + gap) * 2, cardY, cardW,
                "TIDAK RELEVAN", Integer.toString(r.notRelevant), MUTED);

        statCard(p, MARGIN + (cardW + gap) * 3, cardY, cardW,
                "GAGAL", Integer.toString(r.failed), MUTED);

        float y = 369;

        p.sectionTitle("RINGKASAN EKSEKUTIF", y);
        y += 24;

        String summary =
                "Pemindaian dilakukan terhadap " + r.total
                + " sumber untuk kata kunci \""
                + (r.keyword.isEmpty() ? "-" : r.keyword) + "\". "
                + r.relevant + " sumber memuat kecocokan dengan kata kunci, "
                + r.notRelevant + " sumber tidak memuat kecocokan, dan "
                + r.failed + " sumber tidak berhasil dibaca. "
                + "Hasil relevan disusun berdasarkan frekuensi "
                + "kemunculan kata kunci.";

        y = p.paragraph(
                summary, MARGIN, y, BODY_WIDTH,
                p.regular, 9.5f, INK, 14.5f
        );

        p.y = Math.max(y + 24, 475);

        p.sectionTitle("HASIL PEMINDAIAN", p.y);
        p.y += 24;
    }

    private static void statCard(
            PdfLayout p, float x, float y, float w,
            String label, String value, Color accent) throws IOException {

        p.box(x, y, w, 63, WHITE, LINE);
        p.box(x, y, 3, 63, accent, accent);

        p.text(label, x + 11, y + 10,
                p.medium, 6.4f, MUTED);

        p.text(value, x + 11, y + 27,
                p.bold, 19, accent);
    }

    // Menampilkan detail setiap sumber yang relevan.
    private static void renderResults(
            PdfLayout p, ParsedReport report) throws IOException {

        if (report.records.isEmpty()) {
            p.paragraph(
                    "Tidak ditemukan sumber yang memuat kata kunci yang dicari.",
                    MARGIN, p.y, BODY_WIDTH,
                    p.regular, 9.5f, MUTED, 14
            );

            p.y += 38;
            return;
        }

        int nomor = 1;

        for (SourceRecord item : report.records) {

            float titleW = BODY_WIDTH - 70;

            List<String> titleLines = wrap(
                    item.title.isEmpty()
                            ? "Sumber tanpa judul" : item.title,
                    p.bold, 11.5f, titleW
            );

            List<String> urlLines = wrap(
                    item.source, p.regular, 8f, BODY_WIDTH - 12
            );

            List<String> excerptLines = wrap(
                    item.excerpt, p.regular, 8.7f, BODY_WIDTH - 20
            );

            List<String> summaryLines = wrap(
                    item.summary, p.regular, 8.7f, BODY_WIDTH - 20
            );

            float estimate =
                    20 + titleLines.size() * 15
                    + 8 + urlLines.size() * 11
                    + 22 + 17
                    + (excerptLines.isEmpty()
                        ? 0 : 13 + excerptLines.size() * 12)
                    + (summaryLines.isEmpty()
                        ? 0 : 13 + summaryLines.size() * 12)
                    + 22;

            p.ensure(estimate + 5);

            float startY = p.y;

            p.box(MARGIN, startY, BODY_WIDTH, 24, PALE, PALE);

            p.text(
                    String.format(Locale.ROOT, "%02d", nomor),
                    MARGIN + 10, startY + 5, p.bold, 10, BLUE
            );

            p.text(
                    "HASIL RELEVAN",
                    MARGIN + 36, startY + 7, p.medium, 7.2f, NAVY
            );

            p.text(
                    item.frequency.isEmpty() ? "" : item.frequency,
                    PAGE_W - MARGIN - 150, startY + 7,
                    p.medium, 7.2f, MUTED
            );

            p.y = startY + 34;

            for (String line : titleLines) {
                p.ensure(15);
                p.text(line, MARGIN + 2, p.y,
                        p.bold, 11.5f, INK);
                p.y += 15;
            }

            if (!item.source.isEmpty()) {
                p.y += 2;

                for (String line : urlLines) {
                    p.ensure(11);
                    p.text(line, MARGIN + 2, p.y,
                            p.regular, 8f, BLUE);
                    p.y += 11;
                }
            }

            p.y += 7;

            float metaY = p.y;
            float colW = BODY_WIDTH / 3;

            drawMeta(p, MARGIN + 2, metaY,
                    "JENIS SUMBER", item.type, colW - 5);

            drawMeta(p, MARGIN + colW, metaY,
                    "FREKUENSI", item.frequency, colW - 5);

            drawMeta(p, MARGIN + colW * 2, metaY,
                    "UKURAN TEKS", item.textSize, colW - 5);

            p.y += 33;

            if (!item.excerpt.isEmpty()) {
                p.text("CUPLIKAN", MARGIN + 2, p.y,
                        p.bold, 7.2f, BLUE);

                p.y += 13;

                p.y = p.paragraph(
                        item.excerpt, MARGIN + 2, p.y,
                        BODY_WIDTH - 4, p.regular,
                        8.7f, INK, 12.5f
                ) + 7;
            }

            if (!item.summary.isEmpty()) {
                p.text("RINGKASAN", MARGIN + 2, p.y,
                        p.bold, 7.2f, BLUE);

                p.y += 13;

                p.y = p.paragraph(
                        item.summary, MARGIN + 2, p.y,
                        BODY_WIDTH - 4, p.regular,
                        8.7f, INK, 12.5f
                ) + 7;
            }

            p.line(
                    MARGIN, p.y + 2,
                    PAGE_W - MARGIN, p.y + 2,
                    LINE, 0.7f
            );

            p.y += 17;
            nomor++;
        }
    }

    private static void drawMeta(
            PdfLayout p, float x, float y,
            String label, String value, float maxW) throws IOException {

        p.text(label, x, y, p.medium, 6.5f, MUTED);

        String v = value == null || value.trim().isEmpty()
                ? "-" : value;

        List<String> lines = wrap(v, p.regular, 8.2f, maxW);

        p.text(lines.get(0), x, y + 11,
                p.medium, 8.2f, INK);
    }

    // Daftar sumber yang tidak relevan dan gagal dibaca.
    private static void renderLists(
            PdfLayout p, ParsedReport r) throws IOException {

        if (!r.notRelevantSources.isEmpty()) {
            p.ensure(45);
            p.sectionTitle("SUMBER TIDAK RELEVAN", p.y);
            p.y += 22;

            for (String source : r.notRelevantSources) {
                p.y = p.paragraph(
                        "- " + source, MARGIN + 2, p.y,
                        BODY_WIDTH - 4, p.regular,
                        8.3f, MUTED, 12f
                ) + 4;
            }

            p.y += 14;
        }

        if (!r.failedSources.isEmpty()) {
            p.ensure(45);
            p.sectionTitle("SUMBER GAGAL DIBACA", p.y);
            p.y += 22;

            for (String source : r.failedSources) {
                p.y = p.paragraph(
                        "- " + source, MARGIN + 2, p.y,
                        BODY_WIDTH - 4, p.regular,
                        8.3f, MUTED, 12f
                ) + 4;
            }
        }

        p.ensure(35);
        p.y += 10;

        p.line(
                MARGIN, p.y,
                PAGE_W - MARGIN, p.y,
                LINE, 0.8f
        );

        p.y += 13;

        p.text(
                "Laporan dibuat secara otomatis oleh NemuTeks.",
                MARGIN, p.y, p.regular, 8, MUTED
        );
    }

    // Pengatur halaman, margin, header, footer, dan teks.
    private static class PdfLayout {

        final PDDocument doc;
        final PDFont regular;
        final PDFont medium;
        final PDFont bold;

        PDPage page;
        PDPageContentStream stream;
        float y;
        int pageNumber;

        PdfLayout(
                PDDocument doc,
                PDFont regular,
                PDFont medium,
                PDFont bold) {

            this.doc = doc;
            this.regular = regular;
            this.medium = medium;
            this.bold = bold;
        }

        void newPage(boolean continuation) throws IOException {
            closePage();

            page = new PDPage(PDPage.PAGE_SIZE_A4);
            doc.addPage(page);
            pageNumber++;

            stream = new PDPageContentStream(doc, page);

            stream.setNonStrokingColor(NAVY);
            stream.fillRect(0, PAGE_H - 7, PAGE_W, 7);

            text("NemuTeks", MARGIN, 24,
                    bold, 12, NAVY);

            text(
                    "WEB CONTENT ANALYSIS",
                    PAGE_W - MARGIN - 130, 27,
                    medium, 7, MUTED
            );

            line(
                    MARGIN, 49,
                    PAGE_W - MARGIN, 49,
                    LINE, 0.8f
            );

            line(
                    MARGIN, PAGE_H - 49,
                    PAGE_W - MARGIN, PAGE_H - 49,
                    LINE, 0.8f
            );

            text(
                    "NemuTeks  |  Laporan Pemindaian dan Analisis Web",
                    MARGIN, PAGE_H - 36,
                    regular, 7, MUTED
            );

            String label = "Halaman " + pageNumber;

            float labelWidth = width(label, regular, 7);

            text(
                    label, PAGE_W - MARGIN - labelWidth,
                    PAGE_H - 36, regular, 7, MUTED
            );

            y = 72;
        }

        void closePage() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }

        void ensure(float height) throws IOException {
            if (y + height > PAGE_H - BODY_BOTTOM) {
                newPage(true);
            }
        }

        void text(
                String value, float x, float top,
                PDFont font, float size, Color color) throws IOException {

            if (stream == null) return;

            String safe = safePdf(value, font);

            stream.beginText();
            stream.setFont(font, size);
            stream.setNonStrokingColor(color);
            stream.moveTextPositionByAmount(
                    x, PAGE_H - top - size
            );
            stream.drawString(safe);
            stream.endText();
        }

        void box(
                float x, float top, float w, float h,
                Color fill, Color border) throws IOException {

            stream.setNonStrokingColor(fill);
            stream.fillRect(
                    x, PAGE_H - top - h, w, h
            );

            if (border != null) {
                stream.setStrokingColor(border);
                stream.setLineWidth(0.65f);
                stream.addRect(
                        x, PAGE_H - top - h, w, h
                );
                stream.stroke();
            }
        }

        void line(
                float x1, float top1, float x2, float top2,
                Color color, float thickness) throws IOException {

            stream.setStrokingColor(color);
            stream.setLineWidth(thickness);

            stream.drawLine(
                    x1, PAGE_H - top1,
                    x2, PAGE_H - top2
            );
        }

        void sectionTitle(String title, float top) throws IOException {
            text(title, MARGIN, top, bold, 9, NAVY);

            line(
                    MARGIN, top + 16,
                    PAGE_W - MARGIN, top + 16,
                    LINE, 0.8f
            );
        }

        float paragraph(
                String value, float x, float top, float maxWidth,
                PDFont font, float size, Color color,
                float lineHeight) throws IOException {

            List<String> lines = wrap(value, font, size, maxWidth);
            float current = Math.max(top, y);

            for (String line : lines) {
                if (current + lineHeight > PAGE_H - BODY_BOTTOM) {
                    newPage(true);
                    current = y;
                }

                text(line, x, current, font, size, color);

                current += lineHeight;
                y = current;
            }

            return y;
        }
    }

    private static class SourceRecord {
        String title = "";
        String source = "";
        String type = "";
        String frequency = "";
        String textSize = "";
        String excerpt = "";
        String summary = "";
    }

    private static class ParsedReport {
        String title = "LAPORAN HASIL PEMINDAIAN DAN ANALISIS WEB";
        String keyword = "";
        String time = "";

        int total;
        int relevant;
        int notRelevant;
        int failed;

        List<SourceRecord> records =
                new ArrayList<SourceRecord>();

        List<String> notRelevantSources =
                new ArrayList<String>();

        List<String> failedSources =
                new ArrayList<String>();
    }

    // Mengubah teks laporan menjadi bagian-bagian yang dapat ditata.
    private static ParsedReport parseReport(String isi) {
        ParsedReport r = new ParsedReport();

        String[] lines = isi.split("\\r?\\n", -1);

        SourceRecord active = null;
        String activeField = null;
        String listMode = "";

        for (String raw : lines) {
            String line = raw.trim();

            if (line.isEmpty()) {
                activeField = null;
                continue;
            }

            if (line.startsWith("LAPORAN HASIL")) {
                r.title = line;
            }

            if (line.startsWith("Kata Kunci Dicari")) {
                r.keyword = unquote(afterColon(line));
            }

            if (line.startsWith("Waktu Eksekusi")) {
                r.time = afterColon(line);
            }

            if (line.startsWith("Total Dipindai")) {
                r.total = firstNumber(afterColon(line));
            }

            if (line.startsWith("Sumber Relevan")) {
                r.relevant = firstNumber(afterColon(line));
            }

            if (line.startsWith("Sumber Tidak Relevan")) {
                r.notRelevant = firstNumber(afterColon(line));
            }

            if (line.startsWith("Sumber Gagal")) {
                r.failed = firstNumber(afterColon(line));
            }

            if (line.matches("^\\[\\d+\\]\\s+RANKING.*$")) {
                active = new SourceRecord();
                r.records.add(active);
                activeField = null;
                listMode = "";
                continue;
            }

            if (line.startsWith("SUMBER TIDAK RELEVAN")) {
                active = null;
                activeField = null;
                listMode = "notRelevant";
                continue;
            }

            if (line.startsWith("SUMBER GAGAL DIBACA")) {
                active = null;
                activeField = null;
                listMode = "failed";
                continue;
            }

            if (active != null
                    && (line.startsWith("- ") || line.startsWith("• "))) {

                int colon = line.indexOf(':');

                if (colon > 2) {
                    String key = line.substring(2, colon)
                            .trim().toLowerCase(Locale.ROOT);

                    String value = line.substring(colon + 1).trim();

                    activeField = key;
                    setField(active, key, value);
                }

                continue;
            }

            if (active != null && activeField != null
                    && !line.startsWith("SUMBER ")) {

                appendField(active, activeField, line);
                continue;
            }

            if (listMode.equals("notRelevant")
                    && (line.startsWith("x ") || line.startsWith("• "))) {

                r.notRelevantSources.add(line.substring(2).trim());

            } else if (listMode.equals("failed")
                    && (line.startsWith("! ") || line.startsWith("• "))) {

                r.failedSources.add(line.substring(2).trim());
            }
        }

        if (r.notRelevant == 0 && !r.notRelevantSources.isEmpty()) {
            r.notRelevant = r.notRelevantSources.size();
        }

        if (r.failed == 0 && !r.failedSources.isEmpty()) {
            r.failed = r.failedSources.size();
        }

        if (r.total == 0) {
            r.total = r.relevant + r.notRelevant + r.failed;
        }

        return r;
    }

    private static void setField(
            SourceRecord r, String key, String value) {

        if (key.startsWith("judul")) {
            r.title = value;
        } else if (key.startsWith("url") || key.startsWith("file")) {
            r.source = value;
        } else if (key.startsWith("jenis")) {
            r.type = value;
        } else if (key.startsWith("frekuensi")) {
            r.frequency = value;
        } else if (key.startsWith("ukuran")) {
            r.textSize = value;
        } else if (key.startsWith("cuplikan")) {
            r.excerpt = value;
        } else if (key.startsWith("ringkasan")) {
            r.summary = value;
        }
    }

    private static void appendField(
            SourceRecord r, String key, String value) {

        if (key.startsWith("cuplikan")) {
            r.excerpt = join(r.excerpt, value);
        } else if (key.startsWith("ringkasan")) {
            r.summary = join(r.summary, value);
        } else if (key.startsWith("judul")) {
            r.title = join(r.title, value);
        } else if (key.startsWith("url") || key.startsWith("file")) {
            r.source = join(r.source, value);
        }
    }

    private static String join(String a, String b) {
        return a == null || a.isEmpty()
                ? b : a + " " + b;
    }

    private static String afterColon(String line) {
        int p = line.indexOf(':');
        return p < 0 ? "" : line.substring(p + 1).trim();
    }

    private static String unquote(String text) {
        if (text.length() >= 2
                && text.startsWith("\"")
                && text.endsWith("\"")) {
            return text.substring(1, text.length() - 1);
        }

        return text;
    }

    private static int firstNumber(String text) {
        StringBuilder digits = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (Character.isDigit(c)) {
                digits.append(c);
            } else if (digits.length() > 0) {
                break;
            }
        }

        try {
            return Integer.parseInt(digits.toString());
        } catch (Exception e) {
            return 0;
        }
    }

    private static List<String> wrap(
            String value, PDFont font,
            float size, float maxWidth) throws IOException {

        String text = safePdf(
                value == null ? "" : value, font
        ).trim();

        if (text.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> lines = new ArrayList<String>();
        StringBuilder current = new StringBuilder();

        for (String word : text.split("\\s+")) {
            String candidate = current.length() == 0
                    ? word : current + " " + word;

            if (current.length() > 0
                    && width(candidate, font, size) > maxWidth) {

                lines.add(current.toString());
                current.setLength(0);
            }

            if (width(word, font, size) <= maxWidth) {
                if (current.length() > 0) current.append(' ');
                current.append(word);

            } else {
                for (int i = 0; i < word.length(); i++) {
                    String oneMore =
                            current.toString() + word.charAt(i);

                    if (current.length() > 0
                            && width(oneMore, font, size) > maxWidth) {

                        lines.add(current.toString());
                        current.setLength(0);
                    }

                    current.append(word.charAt(i));
                }
            }
        }

        if (current.length() > 0) {
            lines.add(current.toString());
        }

        return lines;
    }

    private static float width(
            String text, PDFont font, float size) throws IOException {

        return font.getStringWidth(text) / 1000f * size;
    }

    private static String safePdf(
            String text, PDFont font) throws IOException {

        StringBuilder out = new StringBuilder();

        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            String ch = new String(Character.toChars(cp));

            if (cp == 0x2022) ch = "-";
            else if (cp == 0x2013 || cp == 0x2014 || cp == 0x2212) ch = "-";
            else if (cp == 0x2018 || cp == 0x2019) ch = "'";
            else if (cp == 0x201C || cp == 0x201D) ch = "\"";
            else if (cp == 0x2026) ch = "...";

            try {
                font.getStringWidth(ch);
                out.append(ch);
            } catch (Exception e) {
                out.append('?');
            }

            i += Character.charCount(cp);
        }

        return out.toString();
    }

    private static void tulisDocx(String isi, File file)
            throws IOException {

        ParsedReport r = parseReport(isi);
        StringBuilder body = new StringBuilder();

        body.append("<w:p><w:pPr><w:pStyle w:val=\"SmallLabel\"/></w:pPr>")
                .append(docxRun("LAPORAN HASIL")).append("</w:p>");
        body.append("<w:p><w:pPr><w:pStyle w:val=\"Title\"/></w:pPr>")
                .append(docxRun("PEMINDAIAN DAN ANALISIS WEB")).append("</w:p>");
        body.append("<w:p><w:pPr><w:pStyle w:val=\"Subtitle\"/></w:pPr>")
                .append(docxRun("Hasil penelusuran konten dari sumber web dan dokumen lokal"))
                .append("</w:p>");

        body.append(docxHeading("INFORMASI PEMINDAIAN"));
        body.append(docxTable(new String[][] {
            {"KATA KUNCI", r.keyword.isEmpty() ? "-" : r.keyword,
             "WAKTU PELAKSANAAN", r.time.isEmpty() ? "-" : r.time}
        }, new int[] {1800, 4100, 1900, 4100}, false));

        body.append(docxHeading("RINGKASAN HASIL"));
        body.append(docxTable(new String[][] {
            {"TOTAL SUMBER", String.valueOf(r.total),
             "RELEVAN", String.valueOf(r.relevant)},
            {"TIDAK RELEVAN", String.valueOf(r.notRelevant),
             "GAGAL DIBACA", String.valueOf(r.failed)}
        }, new int[] {2500, 1500, 2500, 1500}, true));

        String summary = "Pemindaian dilakukan terhadap " + r.total
                + " sumber untuk kata kunci \""
                + (r.keyword.isEmpty() ? "-" : r.keyword) + "\". "
                + r.relevant + " sumber memuat kecocokan dengan kata kunci, "
                + r.notRelevant + " sumber tidak memuat kecocokan, dan "
                + r.failed + " sumber tidak berhasil dibaca. "
                + "Hasil relevan disusun berdasarkan frekuensi kemunculan kata kunci.";
        body.append(docxParagraph(summary, "BodyText"));

        body.append(docxHeading("HASIL PEMINDAIAN"));
        if (r.records.isEmpty()) {
            body.append(docxParagraph(
                    "Tidak ditemukan sumber yang memuat kata kunci yang dicari.",
                    "BodyText"));
        }

        int nomor = 1;
        for (SourceRecord item : r.records) {
            body.append(docxHeading(String.format(
                    Locale.ROOT, "%02d  |  HASIL RELEVAN", nomor)));

            body.append(docxParagraph(
                    item.title.isEmpty() ? "Sumber tanpa judul" : item.title,
                    "ResultTitle"));

            if (!item.source.isEmpty()) {
                body.append(docxParagraph(item.source, "SourceLink"));
            }

            body.append(docxTable(new String[][] {
                {"JENIS SUMBER", valueOrDash(item.type),
                 "FREKUENSI", valueOrDash(item.frequency),
                 "UKURAN TEKS", valueOrDash(item.textSize)}
            }, new int[] {1800, 2300, 1500, 1800, 1600, 1800}, false));

            if (!item.excerpt.isEmpty()) {
                body.append(docxSubheading("CUPLIKAN"));
                body.append(docxParagraph(item.excerpt, "BodyText"));
            }

            if (!item.summary.isEmpty()) {
                body.append(docxSubheading("RINGKASAN"));
                body.append(docxParagraph(item.summary, "BodyText"));
            }
            nomor++;
        }

        if (!r.notRelevantSources.isEmpty()) {
            body.append(docxHeading("SUMBER TIDAK RELEVAN"));
            for (String source : r.notRelevantSources) {
                body.append(docxParagraph("- " + source, "SmallText"));
            }
        }

        if (!r.failedSources.isEmpty()) {
            body.append(docxHeading("SUMBER GAGAL DIBACA"));
            for (String source : r.failedSources) {
                body.append(docxParagraph("- " + source, "SmallText"));
            }
        }

        body.append(docxParagraph(
                "Laporan dibuat secara otomatis oleh NemuTeks.",
                "SmallText"));

        String document =
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<w:body>" + body
                + "<w:sectPr>"
                + "<w:headerReference w:type=\"default\" r:id=\"rId2\"/>"
                + "<w:footerReference w:type=\"default\" r:id=\"rId3\"/>"
                + "<w:pgSz w:w=\"11906\" w:h=\"16838\"/>"
                + "<w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" "
                + "w:left=\"1134\" w:header=\"500\" w:footer=\"500\"/>"
                + "</w:sectPr></w:body></w:document>";

        String styles =
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:docDefaults><w:rPrDefault><w:rPr>"
                + "<w:rFonts w:ascii=\"Calibri\" w:hAnsi=\"Calibri\"/>"
                + "<w:sz w:val=\"20\"/><w:color w:val=\"26323E\"/>"
                + "</w:rPr></w:rPrDefault><w:pPrDefault><w:pPr>"
                + "<w:spacing w:after=\"100\" w:line=\"276\" w:lineRule=\"auto\"/>"
                + "</w:pPr></w:pPrDefault></w:docDefaults>"
                + docxStyle("Normal", "", "Calibri", "20", "26323E", false, "100")
                + docxStyle("Title", "Normal", "Calibri", "34", "1D364E", true, "80")
                + docxStyle("Subtitle", "Normal", "Calibri", "19", "677583", false, "220")
                + docxStyle("Heading1", "Normal", "Calibri", "22", "1D364E", true, "180")
                + docxStyle("Heading2", "Normal", "Calibri", "18", "2F6791", true, "100")
                + docxStyle("SmallLabel", "Normal", "Calibri", "16", "2F6791", true, "30")
                + docxStyle("ResultTitle", "Normal", "Calibri", "22", "26323E", true, "60")
                + docxStyle("SourceLink", "Normal", "Calibri", "16", "2F6791", false, "80")
                + docxStyle("BodyText", "Normal", "Calibri", "19", "26323E", false, "100")
                + docxStyle("SmallText", "Normal", "Calibri", "16", "677583", false, "60")
                + "</w:styles>";

        String header =
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<w:hdr xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:p><w:pPr><w:pBdr><w:bottom w:val=\"single\" w:sz=\"6\" "
                + "w:space=\"6\" w:color=\"DAE2E9\"/></w:pBdr>"
                + "<w:jc w:val=\"right\"/></w:pPr>"
                + docxRun("NemuTeks  |  WEB CONTENT ANALYSIS")
                + "</w:p></w:hdr>";

        String footer =
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<w:ftr xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:p><w:pPr><w:pBdr><w:top w:val=\"single\" w:sz=\"6\" "
                + "w:space=\"6\" w:color=\"DAE2E9\"/></w:pBdr>"
                + "<w:jc w:val=\"right\"/></w:pPr>"
                + docxRun("Laporan Pemindaian dan Analisis Web  |  Halaman ")
                + "<w:fldSimple w:instr=\"PAGE\"><w:r><w:rPr><w:color w:val=\"677583\"/>"
                + "<w:sz w:val=\"16\"/></w:rPr><w:t>1</w:t></w:r></w:fldSimple>"
                + "</w:p></w:ftr>";

        try (ZipOutputStream zip = new ZipOutputStream(
                new BufferedOutputStream(new FileOutputStream(file)))) {

            entri(zip, "[Content_Types].xml",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
                    + "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>"
                    + "<Override PartName=\"/word/header1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml\"/>"
                    + "<Override PartName=\"/word/footer1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml\"/>"
                    + "</Types>");

            entri(zip, "_rels/.rels",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>"
                    + "</Relationships>");

            entri(zip, "word/_rels/document.xml.rels",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
                    + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/header\" Target=\"header1.xml\"/>"
                    + "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer\" Target=\"footer1.xml\"/>"
                    + "</Relationships>");

            entri(zip, "word/document.xml", document);
            entri(zip, "word/styles.xml", styles);
            entri(zip, "word/header1.xml", header);
            entri(zip, "word/footer1.xml", footer);
        }
    }

    private static String docxRun(String value) {
        return "<w:r><w:t xml:space=\"preserve\">" + xml(value)
                + "</w:t></w:r>";
    }

    private static String docxParagraph(String value, String style) {
        return "<w:p><w:pPr><w:pStyle w:val=\"" + style
                + "\"/></w:pPr>" + docxRun(value) + "</w:p>";
    }

    private static String docxHeading(String value) {
        return docxParagraph(value, "Heading1");
    }

    private static String docxSubheading(String value) {
        return docxParagraph(value, "Heading2");
    }

    private static String valueOrDash(String value) {
        return value == null || value.trim().isEmpty() ? "-" : value;
    }

    private static String docxStyle(
            String id, String basedOn, String font, String size,
            String color, boolean bold, String after) {
        String base = basedOn.isEmpty() ? "" :
                "<w:basedOn w:val=\"" + basedOn + "\"/>";
        return "<w:style w:type=\"paragraph\" w:styleId=\"" + id + "\">"
                + "<w:name w:val=\"" + id + "\"/>" + base
                + "<w:pPr><w:spacing w:after=\"" + after
                + "\" w:line=\"276\" w:lineRule=\"auto\"/></w:pPr>"
                + "<w:rPr><w:rFonts w:ascii=\"" + font
                + "\" w:hAnsi=\"" + font + "\"/><w:sz w:val=\""
                + size + "\"/><w:color w:val=\"" + color + "\"/>"
                + (bold ? "<w:b/>" : "")
                + "</w:rPr></w:style>";
    }

    private static String docxTable(
            String[][] rows, int[] widths, boolean emphasizeValues) {
        StringBuilder out = new StringBuilder();
        out.append("<w:tbl><w:tblPr><w:tblW w:w=\"0\" w:type=\"auto\"/>")
                .append("<w:tblBorders>")
                .append("<w:top w:val=\"single\" w:sz=\"4\" w:color=\"DAE2E9\"/>")
                .append("<w:left w:val=\"single\" w:sz=\"4\" w:color=\"DAE2E9\"/>")
                .append("<w:bottom w:val=\"single\" w:sz=\"4\" w:color=\"DAE2E9\"/>")
                .append("<w:right w:val=\"single\" w:sz=\"4\" w:color=\"DAE2E9\"/>")
                .append("<w:insideH w:val=\"single\" w:sz=\"4\" w:color=\"DAE2E9\"/>")
                .append("<w:insideV w:val=\"single\" w:sz=\"4\" w:color=\"DAE2E9\"/>")
                .append("</w:tblBorders></w:tblPr>");

        for (String[] row : rows) {
            out.append("<w:tr>");
            for (int i = 0; i < row.length; i++) {
                String value = row[i] == null ? "" : row[i];
                boolean label = i % 2 == 0;
                String fill = label ? "F4F7FA" : "FFFFFF";
                String color = label ? "677583" : "26323E";
                String size = label ? "15" : (emphasizeValues ? "25" : "17");
                out.append("<w:tc><w:tcPr><w:tcW w:w=\"")
                        .append(widths[Math.min(i, widths.length - 1)])
                        .append("\" w:type=\"dxa\"/><w:shd w:fill=\"")
                        .append(fill).append("\"/></w:tcPr>")
                        .append("<w:p><w:pPr><w:spacing w:after=\"40\"/></w:pPr>")
                        .append("<w:r><w:rPr><w:rFonts w:ascii=\"Calibri\" w:hAnsi=\"Calibri\"/>")
                        .append("<w:sz w:val=\"").append(size)
                        .append("\"/><w:color w:val=\"").append(color).append("\"/>")
                        .append(label ? "<w:b/>" : "")
                        .append("</w:rPr><w:t xml:space=\"preserve\">")
                        .append(xml(value)).append("</w:t></w:r></w:p></w:tc>");
            }
            out.append("</w:tr>");
        }
        out.append("</w:tbl><w:p><w:pPr><w:spacing w:after=\"80\"/></w:pPr></w:p>");
        return out.toString();
    }

    private static void entri(
            ZipOutputStream zip, String nama, String isi)
            throws IOException {

        zip.putNextEntry(new ZipEntry(nama));
        zip.write(isi.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String xml(String teks) {
        return teks.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static String formatWaktu(Date waktu) {
        String tgl = new SimpleDateFormat(
                "d MMMM yyyy, HH:mm", ID
        ).format(waktu);

        int offset = TimeZone.getDefault()
                .getOffset(waktu.getTime()) / 3600000;

        String zona;

        switch (offset) {
            case 7: zona = "WIB"; break;
            case 8: zona = "WITA"; break;
            case 9: zona = "WIT"; break;
            default: zona = TimeZone.getDefault().getID();
        }

        return tgl + " " + zona;
    }

    private static String bersih(String value) {
        return value == null
                ? ""
                : value.replace('\r', ' ')
                       .replace('\n', ' ')
                       .trim();
    }

    private static void baris(StringBuilder isi, String teks) {
        isi.append(teks).append(System.lineSeparator());
    }
}
