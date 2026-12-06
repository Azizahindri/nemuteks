package nemuteks;

import java.io.*;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.util.PDFTextStripper;
import org.apache.pdfbox.util.TextPosition;

/**
 * Mengubah isi mentah (byte) menjadi teks yang bisa dicari.
 * Mendukung tiga jenis: HTML (halaman web), PDF (jurnal/dokumen), dan TXT.
 *
 * Bagian PDF memakai library Apache PDFBox (folder lib/), karena format PDF
 * menyimpan teks dalam stream terkompresi yang rumit untuk dibaca manual.
 */
public class PembacaDokumen {

    private static final int MAKS_HALAMAN_PDF = 300;
    private static final Pattern META_CHARSET = Pattern.compile("<meta[^>]+charset\\s*=\\s*[\"']?([\\w-]+)",
            Pattern.CASE_INSENSITIVE);

    /** Hasil pembacaan satu dokumen. */
    public static class Dokumen {
        public String jenis = "HTML";     // HTML, PDF, TXT
        public String judul = "";
        public String meta = "";
        public String teks = "";
        public int halaman = 0;           // khusus PDF
        public String linkPdf = null;     // khusus HTML: link PDF asli jika halaman ini hanya penampil
    }

    private static final Pattern CITATION_PDF = Pattern.compile(
            "<meta[^>]+name\\s*=\\s*[\"']citation_pdf_url[\"'][^>]*content\\s*=\\s*[\"']([^\"']+)[\"']"
            + "|<meta[^>]+content\\s*=\\s*[\"']([^\"']+)[\"'][^>]*name\\s*=\\s*[\"']citation_pdf_url[\"']",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern IFRAME_PDF = Pattern.compile(
            "<iframe[^>]+src\\s*=\\s*[\"']([^\"']*(?:\\.pdf|/download/|file=)[^\"']*)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern LINK_UNDUH_OJS = Pattern.compile(
            "href\\s*=\\s*[\"']([^\"']*/article/download/[^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern PARAM_FILE = Pattern.compile("[?&]file=([^&#]+)");

    /** Link penampil OJS (.../article/view/ID/GALLEY) diubah ke link unduhan PDF-nya. */
    public static String keLinkUnduhan(String url) {
        return url.replaceFirst("(/article/)view(/\\d+/\\d+)(?=$|[?#/])", "$1download$2");
    }

    /** Mencari link PDF asli di halaman jurnal/penampil PDF. */
    static String cariLinkPdf(String html) {
        Matcher m = CITATION_PDF.matcher(html);
        if (m.find()) return m.group(1) != null ? m.group(1) : m.group(2);
        m = IFRAME_PDF.matcher(html);
        if (m.find()) {
            String src = m.group(1).replace("&amp;", "&");
            Matcher f = PARAM_FILE.matcher(src);          // penampil pdf.js: viewer.html?file=...
            if (f.find()) {
                try { return java.net.URLDecoder.decode(f.group(1), "UTF-8"); } catch (Exception ignored) { }
            }
            return src;
        }
        m = LINK_UNDUH_OJS.matcher(html);
        if (m.find()) return m.group(1).replace("&amp;", "&");
        return null;
    }

    /**
     * @param data         isi mentah
     * @param contentType  dari header HTTP (boleh kosong untuk file lokal)
     * @param namaSumber   URL atau path file, untuk menebak jenis dan judul cadangan
     */
    public static Dokumen baca(byte[] data, String contentType, String namaSumber) throws Exception {
        String ct = contentType == null ? "" : contentType.toLowerCase();
        String nama = namaSumber.toLowerCase();

        if (isPdf(data) || ct.contains("application/pdf")) {
            if (!isPdf(data)) throw new Exception("Isi yang diterima bukan PDF yang valid");
            return bacaPdf(data, namaSumber);
        }
        if (data.length > 2 && data[0] == 'P' && data[1] == 'K') {
            throw new Exception("Format belum didukung (hanya HTML, PDF, TXT)");
        }
        if (nama.endsWith(".txt") || ct.startsWith("text/plain")) {
            return bacaTeks(data, namaSumber);
        }
        return bacaHtml(data, ct);
    }

    // ------------------------------------------------------------------ PDF

    private static boolean isPdf(byte[] d) {
        int batas = Math.min(d.length - 4, 1024);   // "%PDF" bisa didahului beberapa byte sampah
        for (int i = 0; i < batas; i++) {
            if (d[i] == '%' && d[i + 1] == 'P' && d[i + 2] == 'D' && d[i + 3] == 'F') return true;
        }
        return false;
    }

    private static Dokumen bacaPdf(byte[] data, String namaSumber) throws Exception {
        PDDocument pdf = null;
        try {
            // Parser non-sekuensial lebih tahan terhadap PDF yang strukturnya kurang rapi.
            // Password kosong "" membuka PDF yang hanya diproteksi dari pengeditan.
            try {
                pdf = PDDocument.loadNonSeq(new ByteArrayInputStream(data), null, "");
            } catch (Exception e) {
                pdf = PDDocument.load(new ByteArrayInputStream(data));
            }
            Dokumen d = new Dokumen();
            d.jenis = "PDF";
            d.halaman = pdf.getNumberOfPages();

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setLineSeparator("\n");
            stripper.setPageEnd("\n\n");
            stripper.setEndPage(Math.min(d.halaman, MAKS_HALAMAN_PDF));
            String mentah = stripper.getText(pdf);
            d.teks = rapikanTeksPdf(mentah);
            if (d.teks.replaceAll("\\s", "").length() < 20) {
                throw new Exception("PDF tidak berisi teks (kemungkinan hasil scan/gambar)");
            }

            PDDocumentInformation info = pdf.getDocumentInformation();
            String judulMeta = info != null ? info.getTitle() : null;
            if (judulLayak(judulMeta)) {
                d.judul = judulMeta.trim();
            } else {
                String dariFont = judulDariUkuranFont(pdf);
                d.judul = dariFont != null ? dariFont : judulDariIsi(mentah, namaSumber);
            }
            // Jika judul menempel di awal paragraf pertama, pisahkan ke barisnya sendiri
            String judulBersih = d.judul.replace("\u2026", "");
            if (d.teks.startsWith(judulBersih + " ")) {
                d.teks = judulBersih + "\n" + d.teks.substring(judulBersih.length() + 1);
            }
            d.meta = info != null && info.getSubject() != null ? info.getSubject().trim() : "";
            return d;
        } finally {
            if (pdf != null) pdf.close();
        }
    }

    /**
     * Teks PDF dipotong per baris tampilan, bukan per kalimat. Baris-baris disusun
     * kembali menjadi paragraf: kata yang terpotong tanda hubung disambung, dan
     * baris pendek (judul, nama penulis, heading) dibiarkan berdiri sendiri
     * supaya tidak tercampur ke kalimat isi.
     */
    static String rapikanTeksPdf(String s) {
        s = s.replace("\r", "").replace('\u00A0', ' ');
        s = s.replaceAll("(\\p{L})-\\n(\\p{Ll})", "$1$2");      // "kecer-\ndasan" -> "kecerdasan"

        // Panjang baris "normal" = median panjang semua baris
        List<Integer> panjang = new ArrayList<Integer>();
        for (String b : s.split("\n")) {
            int n = b.trim().length();
            if (n > 0) panjang.add(n);
        }
        if (panjang.isEmpty()) return "";
        Integer[] arr = panjang.toArray(new Integer[0]);
        Arrays.sort(arr);
        int median = arr[arr.length / 2];

        StringBuilder hasil = new StringBuilder();
        for (String halaman : s.split("\\n{2,}")) {
            StringBuilder paragraf = new StringBuilder();
            String sebelum = null;
            for (String mentah : halaman.split("\n")) {
                String baris = mentah.replaceAll("\\s+", " ").trim();
                if (baris.isEmpty()) continue;
                boolean pisah = sebelum != null && (sebelum.length() < median * 0.6
                        || (sebelum.length() < median * 0.85
                            && (sebelum.matches(".*[.!?:]$") || Character.isUpperCase(baris.charAt(0)))));
                if (pisah) {
                    hasil.append(paragraf).append('\n');
                    paragraf.setLength(0);
                }
                if (paragraf.length() > 0) paragraf.append(' ');
                paragraf.append(baris);
                sebelum = baris;
            }
            if (paragraf.length() > 0) hasil.append(paragraf).append('\n');
        }
        return hasil.toString().trim();
    }

    /**
     * Judul jurnal biasanya ditulis dengan huruf paling besar di halaman pertama.
     * Stripper khusus ini mencatat ukuran font setiap potongan teks.
     */
    private static String judulDariUkuranFont(PDDocument pdf) {
        try {
            final List<String> teks = new ArrayList<String>();
            final List<Float> ukuran = new ArrayList<Float>();
            PDFTextStripper penangkap = new PDFTextStripper() {
                @Override
                protected void writeString(String t, List<TextPosition> posisi) throws IOException {
                    float maks = 0;
                    for (TextPosition p : posisi) maks = Math.max(maks, p.getFontSizeInPt());
                    teks.add(t.trim());
                    ukuran.add(maks);
                    super.writeString(t, posisi);
                }
            };
            penangkap.setStartPage(1);
            penangkap.setEndPage(1);
            penangkap.getText(pdf);

            float terbesar = 0;
            List<Float> semua = new ArrayList<Float>();
            for (int i = 0; i < teks.size(); i++) {
                if (teks.get(i).matches(".*\\p{L}{3,}.*")) {
                    terbesar = Math.max(terbesar, ukuran.get(i));
                    semua.add(ukuran.get(i));
                }
            }
            if (semua.isEmpty()) return null;
            Float[] urut = semua.toArray(new Float[0]);
            Arrays.sort(urut);
            float umum = urut[urut.length / 2];
            if (terbesar < umum * 1.15f) return null;      // tidak ada teks yang menonjol

            StringBuilder judul = new StringBuilder();
            boolean mulai = false;
            for (int i = 0; i < teks.size(); i++) {
                boolean besar = ukuran.get(i) >= terbesar - 0.5f && !teks.get(i).isEmpty();
                if (besar) {
                    if (judul.length() > 0) judul.append(' ');
                    judul.append(teks.get(i));
                    mulai = true;
                } else if (mulai) {
                    break;
                }
            }
            String j = judul.toString().replaceAll("\\s+", " ").trim();
            if (j.length() < 8 || !j.matches(".*\\p{L}{3,}.*")) return null;
            return j.length() > 200 ? j.substring(0, j.lastIndexOf(' ', 200)) + "\u2026" : j;
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean judulLayak(String j) {
        if (j == null) return false;
        String t = j.trim();
        String k = t.toLowerCase();
        return t.length() >= 8 && t.length() <= 250 && t.matches(".*\\p{L}{3,}.*")
                && !k.startsWith("microsoft word") && !k.endsWith(".doc") && !k.endsWith(".docx")
                && !k.endsWith(".pdf") && !k.equals("untitled");
    }

    /** Judul cadangan: baris awal yang wajar, atau nama file. */
    private static String judulDariIsi(String teks, String namaSumber) {
        String[] baris = teks.split("\n");
        for (int i = 0; i < Math.min(baris.length, 15); i++) {
            String t = baris[i].replaceAll("\\s+", " ").trim();
            if (t.length() >= 15 && t.length() <= 160 && t.matches(".*\\p{L}{4,}.*")) {
                return t.length() > 120 ? t.substring(0, t.lastIndexOf(' ', 120)) + "\u2026" : t;
            }
        }
        return namaFile(namaSumber);
    }

    // ------------------------------------------------------------------ TXT

    private static Dokumen bacaTeks(byte[] data, String namaSumber) throws IOException {
        Dokumen d = new Dokumen();
        d.jenis = "TXT";
        d.teks = bacaBaris(data, Charset.forName("UTF-8"));
        d.judul = namaFile(namaSumber);
        return d;
    }

    // ------------------------------------------------------------------ HTML

    private static Dokumen bacaHtml(byte[] data, String contentType) throws Exception {
        String html = bacaBaris(data, deteksiCharset(contentType, data));
        Dokumen d = new Dokumen();
        d.jenis = "HTML";
        d.judul = HtmlCleaner.ambilJudul(html);
        d.meta = HtmlCleaner.ambilMetaDeskripsi(html);
        d.teks = HtmlCleaner.bersihkan(html);
        String pdf = cariLinkPdf(html);
        if (pdf != null) d.linkPdf = pdf.replace("&amp;", "&").trim();

        String kecil = d.teks.toLowerCase();
        if (kecil.contains("unusual traffic") || kecil.contains("not a robot")
                || (d.teks.length() < 3000 && kecil.contains("captcha"))) {
            throw new Exception("Situs meminta verifikasi CAPTCHA (buka di browser, unduh manual)");
        }
        return d;
    }

    /** Membaca byte menjadi teks baris demi baris dengan BufferedReader (buffered stream). */
    private static String bacaBaris(byte[] data, Charset cs) throws IOException {
        StringBuilder sb = new StringBuilder(data.length);
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(new ByteArrayInputStream(data), cs), 8192)) {
            String baris;
            while ((baris = r.readLine()) != null) sb.append(baris).append('\n');
        }
        return sb.toString();
    }

    private static Charset deteksiCharset(String contentType, byte[] data) {
        String nama = null;
        if (contentType != null) {
            for (String b : contentType.split(";")) {
                b = b.trim();
                if (b.startsWith("charset=")) nama = b.substring(8).replace("\"", "");
            }
        }
        if (nama == null) {
            String awal;
            try { awal = new String(data, 0, Math.min(data.length, 4096), "ISO-8859-1"); }
            catch (UnsupportedEncodingException e) { awal = ""; }
            Matcher m = META_CHARSET.matcher(awal);
            if (m.find()) nama = m.group(1);
        }
        try {
            if (nama != null) return Charset.forName(nama);
        } catch (Exception ignored) { }
        return Charset.forName("UTF-8");
    }

    static String namaFile(String sumber) {
        String s = sumber.replace('\\', '/');
        int q = s.indexOf('?');
        if (q > 0) s = s.substring(0, q);
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        int i = s.lastIndexOf('/');
        return i >= 0 ? s.substring(i + 1) : s;
    }
}
