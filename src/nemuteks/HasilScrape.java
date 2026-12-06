package nemuteks;

/**
 * Model data: menyimpan hasil pemindaian satu URL.
 */
public class HasilScrape {

    private final String url;
    private String judul = "(Tanpa Judul)";
    private String metaDeskripsi = "";
    private String teksBersih = "";
    private int frekuensi = 0;
    private String cuplikan = "";
    private String ringkasan = "";
    private String namaThread = "";
    private long durasiMs = 0;
    private String error = null; // terisi jika URL gagal diakses
    private String jenis = "HTML";  // HTML, PDF, TXT
    private int halaman = 0;        // jumlah halaman (khusus PDF)
    private boolean lokal = false;  // true jika sumbernya file di komputer
    private int ukuranTeks = -1;    // dipakai di sisi klien, karena teks lengkap tidak ikut dikirim server

    public HasilScrape(String url) {
        this.url = url;
    }

    public boolean isBerhasil()  { return error == null; }
    public boolean isRelevan()   { return isBerhasil() && frekuensi > 0; }

    public String getUrl()                 { return url; }
    public String getJudul()               { return judul; }
    public void setJudul(String j)         { this.judul = j; }
    public String getMetaDeskripsi()       { return metaDeskripsi; }
    public void setMetaDeskripsi(String m) { this.metaDeskripsi = m; }
    public String getTeksBersih()          { return teksBersih; }
    public int getUkuranTeks()             { return ukuranTeks >= 0 ? ukuranTeks : teksBersih.length(); }
    public void setUkuranTeks(int u)       { this.ukuranTeks = u; }
    public void setTeksBersih(String t)    { this.teksBersih = t; }
    public int getFrekuensi()              { return frekuensi; }
    public void setFrekuensi(int f)        { this.frekuensi = f; }
    public String getCuplikan()            { return cuplikan; }
    public void setCuplikan(String c)      { this.cuplikan = c; }
    public String getRingkasan()           { return ringkasan; }
    public void setRingkasan(String r)     { this.ringkasan = r; }
    public String getNamaThread()          { return namaThread; }
    public void setNamaThread(String n)    { this.namaThread = n; }
    public long getDurasiMs()              { return durasiMs; }
    public void setDurasiMs(long d)        { this.durasiMs = d; }
    public String getError()               { return error; }
    public void setError(String e)         { this.error = e; }
    public String getJenis()               { return jenis; }
    public void setJenis(String j)         { this.jenis = j; }
    public int getHalaman()                { return halaman; }
    public void setHalaman(int h)          { this.halaman = h; }
    public boolean isLokal()               { return lokal; }
    public void setLokal(boolean l)        { this.lokal = l; }
}
