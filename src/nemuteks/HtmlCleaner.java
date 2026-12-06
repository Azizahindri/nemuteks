package nemuteks;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Membersihkan HTML mentah menjadi teks biasa,
 * serta mengambil judul halaman dan meta description.
 */
public class HtmlCleaner {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.DOTALL;

    private static final Pattern TITLE = Pattern.compile("<title[^>]*>(.*?)</title>", FLAGS);
    private static final Pattern META_DESC = Pattern.compile(
            "<meta[^>]+(?:name|property)\\s*=\\s*[\"'](?:description|og:description)[\"'][^>]*>", FLAGS);
    private static final Pattern CONTENT_ATTR = Pattern.compile("content\\s*=\\s*[\"']([^\"']*)[\"']", FLAGS);

    // Bagian yang tidak berisi teks bacaan
    private static final Pattern BLOK_BUANG = Pattern.compile(
            "<(script|style|noscript|head|svg|nav|footer|header|form|iframe)\\b[^>]*>.*?</\\1>", FLAGS);
    private static final Pattern KOMENTAR = Pattern.compile("<!--.*?-->", Pattern.DOTALL);
    // Tag penutup blok -> jadi pemisah baris supaya kalimat tidak menempel
    private static final Pattern TAG_BLOK = Pattern.compile(
            "</?(p|div|br|li|ul|ol|h[1-6]|tr|td|th|table|section|article|blockquote)[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern TAG_LAIN = Pattern.compile("<[^>]+>");

    public static String ambilJudul(String html) {
        Matcher m = TITLE.matcher(html);
        return m.find() ? rapikan(decodeEntity(m.group(1))) : "(Tanpa Judul)";
    }

    public static String ambilMetaDeskripsi(String html) {
        Matcher m = META_DESC.matcher(html);
        if (m.find()) {
            Matcher c = CONTENT_ATTR.matcher(m.group());
            if (c.find()) return rapikan(decodeEntity(c.group(1)));
        }
        return "";
    }

    /** Mengubah HTML menjadi teks bersih (tanpa tag), baris per baris. */
    public static String bersihkan(String html) {
        String s = KOMENTAR.matcher(html).replaceAll(" ");
        s = BLOK_BUANG.matcher(s).replaceAll(" ");
        s = TAG_BLOK.matcher(s).replaceAll("\n");
        s = TAG_LAIN.matcher(s).replaceAll(" ");
        s = decodeEntity(s);

        StringBuilder hasil = new StringBuilder();
        for (String baris : s.split("\n")) {
            String b = rapikan(baris);
            if (!b.isEmpty()) hasil.append(b).append('\n');
        }
        return hasil.toString().trim();
    }

    private static String rapikan(String s) {
        return s.replaceAll("[\\s\\u00A0]+", " ").trim();
    }

    private static String decodeEntity(String s) {
        s = s.replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'")
             .replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">")
             .replace("&ndash;", "-").replace("&mdash;", "-").replace("&hellip;", "...");
        // entity angka, mis. &#8217; atau &#x2019;
        Matcher m = Pattern.compile("&#(x?)([0-9a-fA-F]+);").matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String ganti;
            try {
                int kode = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16);
                ganti = new String(Character.toChars(kode));
            } catch (Exception e) {
                ganti = " ";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(ganti));
        }
        m.appendTail(sb);
        return sb.toString().replace("&amp;", "&");
    }
}
