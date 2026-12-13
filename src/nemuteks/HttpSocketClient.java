package nemuteks;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.SSLSocketFactory;

public class HttpSocketClient {

    private static final int TIMEOUT_SAMBUNG_MS = 15000; 
    private static final int TIMEOUT_BACA_MS = 45000;     
    private static final int MAKS_REDIRECT = 6;
    private static final int MAKS_UKURAN = 40 * 1024 * 1024; // 40 MB

    private static final Pattern META_REFRESH = Pattern.compile(
            "<meta[^>]+http-equiv\\s*=\\s*[\"']?refresh[\"']?[^>]*content\\s*=\\s*[\"'][^\"']*url\\s*=\\s*([^\"'>]+)",
            Pattern.CASE_INSENSITIVE);

    public static class Unduhan {
        public final byte[] data;
        public final String contentType;
        public final String urlAkhir;

        Unduhan(byte[] data, String contentType, String urlAkhir) {
            this.data = data;
            this.contentType = contentType == null ? "" : contentType.toLowerCase();
            this.urlAkhir = urlAkhir;
        }
    }

    public static Unduhan ambil(String alamat) throws Exception {
        URL url = new URL(alamat);
        for (int i = 0; i <= MAKS_REDIRECT; i++) {
            Respons r = kirimGet(url);
            if (r.status >= 300 && r.status < 400 && r.header.containsKey("location")) {
                url = new URL(url, r.header.get("location").trim()); 
                continue;
            }
            if (r.status >= 400) throw new Exception("HTTP " + r.status);

            String ct = r.header.get("content-type");
            if (r.body.length < 20000 && (ct == null || ct.contains("html"))) {
                Matcher m = META_REFRESH.matcher(new String(r.body, "ISO-8859-1"));
                if (m.find()) {
                    url = new URL(url, m.group(1).trim().replace("&amp;", "&"));
                    continue;
                }
            }
            return new Unduhan(r.body, ct, url.toString());
        }
        throw new Exception("Terlalu banyak pengalihan (redirect)");
    }

    private static class Respons {
        int status;
        Map<String, String> header = new HashMap<String, String>();
        byte[] body = new byte[0];
    }

    private static Respons kirimGet(URL url) throws Exception {
        boolean https = url.getProtocol().equalsIgnoreCase("https");
        String host = url.getHost();
        int port = url.getPort() != -1 ? url.getPort() : (https ? 443 : 80);
        String path = url.getFile().isEmpty() ? "/" : url.getFile();

        // buka socket
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), TIMEOUT_SAMBUNG_MS);
        socket.setSoTimeout(TIMEOUT_BACA_MS);
        if (https) {
            socket = ((SSLSocketFactory) SSLSocketFactory.getDefault())
                    .createSocket(socket, host, port, true);
        }

        try {
            // kirim req lewat output stream
            BufferedWriter out = new BufferedWriter(
                    new OutputStreamWriter(socket.getOutputStream(), "ISO-8859-1"));
            out.write("GET " + path + " HTTP/1.1\r\n");
            out.write("Host: " + host + (url.getPort() != -1 ? ":" + port : "") + "\r\n");
            out.write("User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) NemuTeks/1.0\r\n");
            out.write("Accept: text/html,application/xhtml+xml,application/pdf;q=0.9,text/plain;q=0.8,*/*;q=0.5\r\n");
            out.write("Accept-Language: id,en;q=0.8\r\n");
            out.write("Connection: close\r\n");
            out.write("\r\n");
            out.flush();

            // baca header input stream
            BufferedInputStream in = new BufferedInputStream(socket.getInputStream(), 8192);
            Respons r = new Respons();
            String barisStatus = bacaBaris(in);             // contoh: "HTTP/1.1 200 OK"
            if (barisStatus == null) throw new IOException("Server tidak mengirim respons");
            String[] bagian = barisStatus.split(" ");
            r.status = Integer.parseInt(bagian[1]);

            String baris;
            while ((baris = bacaBaris(in)) != null && !baris.isEmpty()) {
                int titikDua = baris.indexOf(':');
                if (titikDua > 0) {
                    r.header.put(baris.substring(0, titikDua).trim().toLowerCase(),
                                 baris.substring(titikDua + 1).trim());
                }
            }
            if (r.status >= 300 && r.status < 400) return r; 

            // baca body input stream
            if ("chunked".equalsIgnoreCase(r.header.get("transfer-encoding"))) {
                r.body = decodeChunked(in);
            } else {
                r.body = bacaSemua(in);
            }
            return r;
        } finally {
            socket.close();
        }
    }

    static byte[] bacaSemua(InputStream in) throws IOException {
        ByteArrayOutputStream hasil = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) != -1) {
            hasil.write(buffer, 0, n);
            if (hasil.size() > MAKS_UKURAN) throw new IOException("Ukuran file melebihi 40 MB");
        }
        return hasil.toByteArray();
    }

    private static String bacaBaris(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') buf.write(b);
        }
        if (b == -1 && buf.size() == 0) return null;
        return buf.toString("ISO-8859-1");
    }

    private static byte[] decodeChunked(InputStream in) throws IOException {
        ByteArrayOutputStream hasil = new ByteArrayOutputStream();
        while (true) {
            String ukuranHex = bacaBaris(in);
            if (ukuranHex == null) break;
            int titikKoma = ukuranHex.indexOf(';');
            if (titikKoma >= 0) ukuranHex = ukuranHex.substring(0, titikKoma);
            if (ukuranHex.trim().isEmpty()) continue;
            int ukuran = Integer.parseInt(ukuranHex.trim(), 16);
            if (ukuran == 0) break;
            byte[] potongan = new byte[ukuran];
            int terbaca = 0;
            while (terbaca < ukuran) {
                int n = in.read(potongan, terbaca, ukuran - terbaca);
                if (n == -1) return hasil.toByteArray();
                terbaca += n;
            }
            hasil.write(potongan);
            if (hasil.size() > MAKS_UKURAN) throw new IOException("Ukuran file melebihi 40 MB");
            bacaBaris(in); 
        }
        return hasil.toByteArray();
    }
}
