package nemuteks;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PencariKata {

    private PencariKata() { }
    public static Pattern pola(String kataKunci) {
        String[] kata = kataKunci.trim().split("\\s+");
        StringBuilder sb = new StringBuilder("(?<![\\p{L}\\p{N}])");   
        for (int i = 0; i < kata.length; i++) {
            sb.append(Pattern.quote(kata[i]));
        }
        sb.append("(?![\\p{L}\\p{N}])");                                
        return Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    public static int hitung(String teks, String kataKunci) {
        if (kataKunci.trim().isEmpty()) return 0;
        Matcher m = pola(kataKunci).matcher(teks);
        int jumlah = 0;
        while (m.find()) jumlah++;
        return jumlah;
    }

    public static boolean ada(String teks, String kataKunci) {
        return !kataKunci.trim().isEmpty() && pola(kataKunci).matcher(teks).find();
    }
}
