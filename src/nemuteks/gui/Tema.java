package nemuteks.gui;

import java.awt.*;
import java.awt.font.TextAttribute;
import java.io.File;
import java.net.URL;
import java.util.Collections;

/**
 * Palet warna dan tipografi NemuTeks.
 * Gaya: bersih & terang ala aplikasi web (latar putih/abu muda, aksen biru tua).
 */
public final class Tema {

    private Tema() { }

    // ---------- Warna dasar ----------
    public static final Color KERTAS      = new Color(0xF5F6F8);   // latar halaman
    public static final Color KARTU       = Color.WHITE;           // permukaan kartu
    public static final Color GARIS       = new Color(0xE1E4E8);
    public static final Color GARIS_HALUS = new Color(0xEEF0F3);
    public static final Color TINTA       = new Color(0x1C2330);   // teks utama
    public static final Color TINTA_2     = new Color(0x3D4757);   // teks sekunder
    public static final Color REDUP       = new Color(0x6B7480);   // teks keterangan

    // ---------- Aksen biru tua ----------
    public static final Color AKSEN       = new Color(0x1F4E8C);
    public static final Color AKSEN_HOVER = new Color(0x2A5FA6);
    public static final Color AKSEN_TUA   = new Color(0x173C6C);
    public static final Color AKSEN_MUDA  = new Color(0xE7EEF8);

    // ---------- Status ----------
    public static final Color STABILO     = new Color(0xFFEFA8);
    public static final Color HIJAU       = new Color(0x1A7F4B);
    public static final Color HIJAU_MUDA  = new Color(0xE3F4EA);
    public static final Color MERAH       = new Color(0xB42318);
    public static final Color MERAH_MUDA  = new Color(0xFDECEA);

    // ---------- Panel formulir (dulu panel samping gelap, kini kartu putih) ----------
    public static final Color SAMPING        = KARTU;
    public static final Color SAMPING_INPUT  = new Color(0xFAFBFC);
    public static final Color SAMPING_GARIS  = new Color(0xD5DAE1);
    public static final Color SAMPING_TEKS   = TINTA;
    public static final Color SAMPING_REDUP  = REDUP;
    public static final Color PLACEHOLDER    = new Color(0x9AA2AD);

    // ---------- Konsol log (tetap gelap agar mudah dibaca) ----------
    public static final Color LOG_LATAR = new Color(0x111827);
    public static final Color LOG_TEKS  = new Color(0xE5E7EB);
    public static final Color LOG_REDUP = new Color(0x8B93A1);

    // ---------- Font ----------
    // SERIF* dipertahankan sebagai nama lama, tetapi kini memakai sans-serif (tanpa huruf berkait).
    public static Font SANS, SANS_MEDIUM, SANS_SEMIBOLD, SERIF, SERIF_REG, SERIF_ITALIC, MONO, MONO_BOLD;

    /** Memuat font dari folder assets/fonts (berlisensi OFL), dengan cadangan font sistem. */
    public static void muatFont() {
        SANS          = muat("FiraSans-Regular.ttf",    pilih("Segoe UI", "Helvetica Neue", "SansSerif"), Font.PLAIN);
        SANS_MEDIUM   = muat("FiraSans-Medium.ttf",     pilih("Segoe UI Semibold", "Segoe UI", "SansSerif"), Font.PLAIN);
        SANS_SEMIBOLD = muat("FiraSans-SemiBold.ttf",   pilih("Segoe UI", "SansSerif"), Font.BOLD);
        MONO          = muat("AnonymousPro-Regular.ttf", pilih("Consolas", "Menlo", "Monospaced"), Font.PLAIN);
        MONO_BOLD     = muat("AnonymousPro-Bold.ttf",   pilih("Consolas", "Menlo", "Monospaced"), Font.BOLD);
        SERIF = SANS_SEMIBOLD;
        SERIF_REG = SANS;
        SERIF_ITALIC = SANS;
    }

    private static Font muat(String namaFile, String cadangan, int gayaCadangan) {
        for (File f : kandidatFile(namaFile)) {
            if (f != null && f.isFile()) {
                try {
                    Font font = Font.createFont(Font.TRUETYPE_FONT, f);
                    GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
                    return font.deriveFont(14f);
                } catch (Exception ignored) { }
            }
        }
        return new Font(cadangan, gayaCadangan, 14);
    }

    /** Cari assets/fonts di folder kerja, atau relatif terhadap lokasi file .class. */
    private static File[] kandidatFile(String nama) {
        File dariKerja = new File("assets/fonts/" + nama);
        File dariKelas = null;
        try {
            URL lokasi = Tema.class.getProtectionDomain().getCodeSource().getLocation();
            File bin = new File(lokasi.toURI());
            dariKelas = new File(bin.getParentFile(), "assets/fonts/" + nama);
        } catch (Exception ignored) { }
        return new File[] { dariKerja, dariKelas };
    }

    private static String pilih(String... nama) {
        java.util.List<String> ada = java.util.Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String n : nama) if (ada.contains(n)) return n;
        return nama[nama.length - 1];
    }

    /** Font dengan jarak antar huruf (tracking). */
    public static Font berjarak(Font f, float ukuran, float jarak) {
        return f.deriveFont(ukuran).deriveFont(Collections.singletonMap(TextAttribute.TRACKING, jarak));
    }

    /** Aktifkan anti-aliasing pada Graphics2D. */
    public static Graphics2D halus(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return g2;
    }

    public static Color alfa(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }
}
