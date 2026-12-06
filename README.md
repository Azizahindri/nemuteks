# NemuTeks: Multi-Threaded Web Scraper & Keyword Search Engine

## Latar Belakang
Saat mencari referensi, kita sering mendapat banyak tautan web dan file PDF jurnal,
tetapi harus membuka dan membaca satu per satu untuk tahu apakah isinya relevan.
Cara ini lambat dan melelahkan.

**NemuTeks** mengotomatiskan proses tersebut. User memasukkan beberapa **sumber**
(link halaman web, link PDF, atau file PDF/TXT dari laptop) dan satu kata kunci.
Program memindai semua sumber **secara paralel (multithread)**, membaca isinya dengan
**Socket** dan **buffered stream**, lalu menghasilkan **laporan** yang hanya memuat sumber
yang relevan, diurutkan dari yang paling relevan dan dilengkapi cuplikan serta ringkasan isi.

Supaya bermanfaat untuk kerja kelompok, NemuTeks juga **multi-user**: satu laptop menjalankan
**Server Komunitas**, pengguna lain menyambung ke sana, lalu bisa **membagikan hasil pindai**
yang bagus dan **melihat hasil anggota lain** tanpa memindai ulang, lengkap dengan notifikasi langsung
dan daftar siapa yang sedang online.

## Pemetaan Konsep Wajib
| Konsep | Implementasi | File |
|---|---|---|
| **Multithreading** | `ExecutorService` fixed thread pool, 1 tugas per sumber (jumlah thread bisa diatur 1–10) | `MesinPemindai.java`, `ScraperTask.java` |
| **Socket (klien web)** | Request HTTP GET ditulis manual di atas `java.net.Socket` (`SSLSocket` untuk HTTPS), termasuk redirect dan *chunked transfer* | `HttpSocketClient.java` |
| **Socket (client-server)** | `ServerSocket` buatan sendiri + protokol Komunitas buatan sendiri; banyak pengguna tersambung bersamaan | `ServerNemuTeks.java`, `KlienKomunitas.java`, `Protokol.java` |
| **Stream** | `BufferedWriter`/`BufferedInputStream`/`BufferedReader` (HTTP), `FileInputStream` (file lokal), `BufferedWriter` (laporan), `DataInputStream`/`DataOutputStream` (protokol Komunitas & penyimpanan entri di server) | `HttpSocketClient.java`, `PembacaDokumen.java`, `ReportWriter.java`, `Protokol.java`, `RuangKomunitas.java` |
| **Sinkronisasi** | `synchronized` + `wait()` / `notifyAll()` pada **satu** objek bersama per bagian: `PenampungHasil` (pemindaian) dan `RuangKomunitas` (server) | `PenampungHasil.java`, `RuangKomunitas.java` |
| **Multi-user** | Satu thread per pengguna di server, notifikasi ke semua pengguna, daftar pengguna online | `ServerNemuTeks.java`, `RuangKomunitas.java` |

## Sinkronisasi & Pencegahan Deadlock
Objek bersama hanya ada **satu**, yaitu `PenampungHasil`, yang menyimpan hasil semua
thread. Polanya *producer-consumer*:
- **Producer** (thread pemindai): setelah selesai memproses satu sumber, memanggil
  `setor()` yang bersifat `synchronized`, menambah data, lalu `notifyAll()`.
- **Consumer** (thread koordinator): memanggil `tungguSemuaSelesai()` yang melakukan
  `wait()` di dalam loop `while (selesai < total)`.

Kenapa tidak mungkin deadlock:
1. **Hanya satu lock.** Deadlock butuh minimal dua resource yang saling ditunggu
   (*circular wait*). Program sengaja distruktur agar semua data bersama ada di satu
   objek, jadi siklus tunggu tidak bisa terbentuk.
2. **Lock dipegang sebentar.** Thread mengunduh dan memproses tanpa memegang lock.
   Lock hanya dipakai saat menyetor hasil dan mencatat log.
3. **`wait()` melepas lock**, sehingga thread pemindai tetap bisa menyetor
   selama koordinator menunggu.
4. **`setor()` dipanggil di blok `finally`** dan error ditangkap sebagai `Throwable`,
   jadi sumber yang gagal pun tetap menyetor dan koordinator tidak menunggu selamanya.
5. **GUI tidak menambah lock.** Pembaruan tampilan dikirim lewat `SwingUtilities.invokeLater`,
   yang tidak menunggu dan tidak mengambil lock lain.
6. **Ada timeout** (sambung 15 detik, server diam 45 detik, total 5 menit) sebagai pengaman tambahan.

### Ketahanan terhadap koneksi lambat
- **Coba ulang otomatis** sampai 2 kali (jeda 2 lalu 5 detik) untuk gangguan sementara:
  waktu habis, koneksi terputus, server sibuk (HTTP 5xx / 429). Error permanen seperti 404/403 tidak diulang.
- **Jeda bertahap per situs**: beberapa sumber dari situs yang sama dimulai bergantian tiap 0,5 detik
  agar tidak dianggap bot. Jeda dihitung sebelum thread berjalan, jadi tidak menambah lock.
- Setiap percobaan ulang tercatat di tab *Aktivitas thread*.

### Alur thread
| Thread | Di mana | Tugas |
|---|---|---|
| Event Dispatch Thread | aplikasi | semua urusan tampilan (GUI) |
| Koordinator | aplikasi | menjalankan `MesinPemindai`, lalu `wait()` di `PenampungHasil` |
| Thread-1 .. Thread-N | aplikasi | membaca sumber (Socket / file), lalu `setor()` + `notifyAll()` |
| Penerima | aplikasi | terus membaca pesan dari server Komunitas (termasuk notifikasi) |
| Pengirim | aplikasi | satu-satunya yang menulis ke socket server; tampilan tidak pernah menunggu jaringan |
| main | server | `ServerSocket.accept()` menunggu pengguna baru |
| Klien-N | server | satu per pengguna, membaca dan melayani permintaannya |
| Pengirim-N | server | satu per pengguna, mengambil pesan dari antrean lalu menulisnya ke socket |

## Komunitas (Multi-User, Client-Server)
```
 Laptop Andi (aplikasi)  ──┐
 Laptop Budi (aplikasi)  ──┼── Socket port 5050 ──▶  Laptop server (run-server.bat)
 Laptop Citra (aplikasi) ──┘   protokol NemuTeks       ServerSocket + 1 thread per pengguna
```
**Fitur:**
- **Bagikan hasil**: setelah memindai, klik **Bagikan ke Komunitas** (bisa ditambah catatan).
  Hasil, cuplikan, ringkasan, dan isi laporan dikirim ke server.
- **Halaman Komunitas**: daftar semua hasil yang dibagikan, bisa dicari; klik untuk melihat
  detail lengkap dan **Simpan laporan** ke laptop sendiri.
- **Notifikasi langsung**: saat ada yang membagikan, semua pengguna online langsung mendapat
  pemberitahuan (server mengirim tanpa diminta) dan menu Komunitas diberi tanda jumlah hasil baru.
- **Pengguna online**: daftar siapa saja yang sedang tersambung, diperbarui otomatis.
- **Tersimpan permanen**: server menyimpan setiap entri ke folder `komunitas/` dan memuatnya lagi saat dinyalakan.

**Protokol buatan sendiri** (`Protokol.java`): setiap pesan berbentuk `[int panjang][byte tipe][isi]`,
ditulis dengan `DataOutputStream` dan dibaca dengan `DataInputStream`.

| Arah | Pesan | Isi |
|---|---|---|
| Aplikasi → Server | `HALO` | versi protokol, nama pengguna |
| Server → Aplikasi | `SAMBUT`, `DAFTAR`, `ONLINE` | nomor sesi & nama, daftar entri, siapa yang online |
| Aplikasi → Server | `MINTA_DAFTAR`, `MINTA_ENTRI`, `BAGIKAN`, `KELUAR` | permintaan pengguna |
| Server → Aplikasi | `ENTRI`, `BAGIKAN_OK`, `GALAT` | jawaban permintaan |
| Server → **semua** | `ENTRI_BARU`, `ONLINE` | notifikasi langsung |

**Sinkronisasi di server:** semua data bersama (daftar entri + daftar pengguna online) ada di
**satu objek** `RuangKomunitas` dengan method `synchronized`, sesuai prinsip "jangan ada dua resource".
Saat menyiarkan notifikasi, objek ini **tidak menulis ke socket** (yang bisa macet bila jaringan
seseorang lambat). Pesan hanya dimasukkan ke antrean milik tiap pengguna dengan `offer()` yang tidak
pernah menunggu, lalu thread `Pengirim-N` milik pengguna itu yang menuliskannya ke socket di luar lock.
Jadi tidak ada thread yang memegang lock sambil menunggu jaringan, dan tidak ada dua lock yang saling menunggu.

**Keamanan & validasi:** nama yang sama otomatis dibedakan ("andi (2)"), hanya hasil dengan sumber relevan
yang bisa dibagikan, catatan maksimal 500 karakter, ukuran pesan dibatasi 8 MB, dan pengguna yang diam
30 menit diputus otomatis.

## Sumber yang Didukung
| Sumber | Contoh | Cara dibaca |
|---|---|---|
| Halaman web | `https://id.wikipedia.org/wiki/Kecerdasan_buatan` | Socket → HTML dibersihkan dari tag |
| Link PDF | `https://arxiv.org/pdf/1706.03762` | Socket → teks diekstrak dengan PDFBox |
| File PDF di laptop | `C:\Dokumen\jurnal.pdf` | FileInputStream → PDFBox |
| File TXT / HTML di laptop | `C:\Dokumen\catatan.txt` | FileInputStream → BufferedReader |

Program mengenali PDF dari isinya (tanda `%PDF`), bukan hanya dari nama file.
PDF yang diproteksi dari pengeditan tetap bisa dibaca.

**Link jurnal (OJS) & halaman penampil PDF:** link seperti `.../article/view/738/235` sebenarnya
halaman *penampil* PDF di browser, bukan file PDF-nya. NemuTeks otomatis:
1. mengubah link penampil OJS `.../article/view/ID/GALLEY` menjadi `.../article/download/ID/GALLEY`;
2. jika yang didapat halaman HTML yang mencantumkan PDF asli (tag `citation_pdf_url`, iframe
   penampil pdf.js, atau tombol unduh OJS), PDF tersebut diunduh dan dibaca.

**Kode HTTP tidak standar (mis. 468):** berasal dari firewall situs yang menolak program
non-browser. Bukan bug program; unduh PDF lewat browser lalu gunakan **Tambah file**.

**Catatan Google Scholar:** halaman pencarian Scholar dan banyak situs penerbit
(ResearchGate, ScienceDirect, dll.) **memblokir program non-browser** (CAPTCHA atau HTTP 403).
NemuTeks akan menampilkan alasannya. Solusinya: unduh PDF-nya lewat browser, lalu masukkan
lewat tombol **Tambah file PDF / TXT** (atau seret filenya ke kotak input).
Link PDF langsung yang terbuka tanpa login (mis. arXiv, repositori kampus, jurnal OJS) bisa dibaca langsung.

## Tampilan (GUI)
Gaya bersih dan terang seperti aplikasi web: latar putih/abu muda, aksen biru tua, navbar di atas.
- **Navbar**: menu **Pindai**, **Komunitas**, **Riwayat**, dan status koneksi di kanan
  (klik untuk menyambung atau memutus koneksi ke server).
- **Pindai**: kartu formulir di kiri (kata kunci, URL & file, *Tambah file*, *Daftar .txt*,
  *Isi contoh*, seret-lepas file, jumlah thread, **Mulai pindai** / `Ctrl+Enter`); di kanan
  statistik langsung, progress bar, dan tab:
  - **Hasil**: kartu per sumber relevan (peringkat, judul, jenis & halaman, tautan, frekuensi,
    bar relevansi, cuplikan dengan kata kunci distabilo, ringkasan) + sumber yang tidak lolos.
  - **Aktivitas thread**: status tiap sumber secara langsung dan log per thread
    (termasuk `setor()` → `notifyAll()` dan percobaan ulang).
  - **Laporan .txt**: isi laporan, tombol Salin, Buka file, Folder output.
  - Tombol **Bagikan ke Komunitas** setelah pemindaian selesai.
- **Komunitas**: hasil yang dibagikan semua pengguna, pencarian, daftar pengguna online, detail entri.
- **Riwayat**: laporan yang tersimpan di folder `output/` laptop ini.
- **Notifikasi** di pojok kanan bawah untuk kabar dari server.

## Cara Kerja Ringkasan Isi
Ringkasan dibuat **ekstraktif**: program tidak mengarang kalimat baru, tetapi memilih 3 kalimat
asli dari dokumen.
1. Jika ada meta description yang memuat kata kunci, meta itu dipakai.
2. Jika tidak, teks dipecah menjadi kalimat (judul & heading dilewati), lalu tiap kalimat diberi skor:
   **+3** jika memuat kata kunci, **+1** untuk setiap kata penting (bukan stopword) yang muncul
   ≥ 3 kali di dokumen, **+1** jika berada di 20% awal dokumen.
3. Tiga kalimat dengan skor tertinggi diambil, lalu disusun sesuai urutan aslinya.

Untuk PDF, baris-baris hasil ekstraksi disusun ulang menjadi paragraf (kata yang terpotong
tanda hubung disambung), dan judul dideteksi dari teks berukuran font terbesar di halaman pertama.

## Struktur Proyek
```
NemuTeks/
├── src/nemuteks/
│   ├── Main.java             -> SATU-SATUNYA method main (aplikasi default, --cli, --server)
│   ├── MesinPemindai.java    -> thread pool + tunggu hasil + tulis laporan
│   ├── ScraperTask.java      -> tugas per thread: ambil isi, cari kata kunci, setor hasil
│   ├── HttpSocketClient.java -> HTTP GET manual lewat Socket + buffered stream
│   ├── PembacaDokumen.java   -> ubah isi mentah jadi teks (HTML / PDF / TXT)
│   ├── PenampungHasil.java   -> objek bersama pemindaian: synchronized + wait/notifyAll
│   ├── PencariKata.java      -> pencocokan kata kunci sebagai kata utuh (regex)
│   ├── Summarizer.java       -> pembuat ringkasan isi (ekstraktif)
│   ├── ReportWriter.java     -> tulis laporan .txt (BufferedWriter)
│   ├── HasilScrape.java, HtmlCleaner.java, PemindaiListener.java
│   ├── jaringan/             -> Komunitas (client-server)
│   │   ├── ServerNemuTeks.java  -> ServerSocket, thread per pengguna, antrean pengirim
│   │   ├── RuangKomunitas.java  -> objek bersama server (entri + pengguna online), simpan ke file
│   │   ├── KlienKomunitas.java  -> sisi aplikasi: thread Penerima & Pengirim
│   │   ├── Protokol.java        -> format pesan (DataInputStream / DataOutputStream)
│   │   └── EntriKomunitas.java  -> model hasil yang dibagikan
│   └── gui/                  -> tampilan Swing (NemuTeksApp, HalamanKomunitas, HalamanRiwayat,
│                                KartuHasil, PanelAktivitas, TampilanHasil, Dialog, Notifikasi, Ui, Tema)
├── lib/                      -> PDFBox + dependensinya (lisensi Apache 2.0 / MIT, lihat lib/README.txt)
├── assets/fonts/             -> font Fira Sans & Anonymous Pro (lisensi OFL)
├── contoh_web/               -> halaman HTML & PDF contoh untuk demo offline
├── output/                   -> laporan hasil pindai (+ contoh_laporan.txt)
├── .vscode/                  -> konfigurasi Run (F5): Aplikasi / Server Komunitas / Konsol
├── urls.txt, urls_offline.txt
├── run.bat / run-server.bat / run-cli.bat   -> Windows
└── run.sh                    -> Linux/macOS: `sh run.sh`, `sh run.sh server`, `sh run.sh cli ...`
```
Saat dijalankan, aplikasi membuat `nemuteks.properties` (nama & alamat server terakhir) dan
server membuat folder `komunitas/` (entri yang dibagikan).

## Cara Menjalankan
Syarat: **JDK 8 atau lebih baru** (disarankan JDK 17+ agar tampilan tajam di layar HiDPI).
Cek dengan `javac -version`. Ekstrak proyek ke folder biasa (mis. `C:\tubes\NemuTeks`), jangan di dalam zip.

**Windows**
- Aplikasi: klik dua kali `run.bat`
- Server Komunitas: klik dua kali `run-server.bat` (port bawaan 5050, atau `run-server.bat 6000`)
- Konsol: `run-cli.bat` (interaktif) atau `run-cli.bat "Kecerdasan Buatan" urls.txt`

**VS Code**: buka folder `NemuTeks` (File → Open Folder), pastikan *Extension Pack for Java*
terpasang, lalu tekan **F5** dan pilih **NemuTeks (Aplikasi)**, **NemuTeks (Server Komunitas)**, atau **NemuTeks (Konsol)**.

**Linux/macOS**: `sh run.sh` (aplikasi), `sh run.sh server`, atau `sh run.sh cli "Kecerdasan Buatan" urls.txt`

**Manual** (Windows memakai `;`, Linux/macOS memakai `:` sebagai pemisah classpath):
```
javac -encoding UTF-8 -cp "lib/*" -d bin src/nemuteks/*.java src/nemuteks/jaringan/*.java src/nemuteks/gui/*.java
java -cp "bin;lib/*" nemuteks.Main                                 (aplikasi)
java -cp "bin;lib/*" nemuteks.Main --server 5050                   (server Komunitas)
java -cp "bin;lib/*" nemuteks.Main --cli "Kecerdasan Buatan" urls.txt   (konsol)
```
Laporan tersimpan di folder `output/` dengan nama `laporan_YYYYMMDD_HHMMSS.txt`.

### Demo multi-user (Komunitas)
1. **Laptop server**: jalankan `run-server.bat`. Jendela server menampilkan alamat, mis. `192.168.1.5:5050`.
   Jika Windows menanyakan izin jaringan untuk Java, pilih **Allow access**.
2. **Setiap laptop pengguna** (boleh juga laptop server itu sendiri): jalankan `run.bat`, klik
   **Offline · Hubungkan** di kanan atas, isi nama dan alamat server (`localhost` jika di laptop yang sama).
3. Pengguna A memindai sesuatu lalu klik **Bagikan ke Komunitas** → pengguna lain langsung mendapat
   notifikasi dan hasilnya muncul di halaman **Komunitas**.
4. Di jendela server terlihat log siapa yang tersambung, membagikan, dan keluar.

Semua laptop harus berada di jaringan yang sama (Wi-Fi/hotspot yang sama). Untuk demo dengan satu laptop,
jalankan `run-server.bat` lalu buka `run.bat` dua kali dengan nama berbeda.

### Demo offline (jika Wi-Fi kampus bermasalah)
1. Buka terminal di folder `contoh_web`, jalankan `python -m http.server 8000`.
2. Jalankan `run.bat`, klik **Daftar .txt**, pilih `urls_offline.txt`, isi kata kunci
   `Kecerdasan Buatan`, lalu klik **Mulai pindai**.
3. Untuk mencoba file lokal: klik **Tambah file PDF / TXT**, pilih
   `contoh_web/artikel-ai-pendidikan.pdf`.

Hasilnya: halaman HTML dan PDF relevan diurutkan, 1 tidak relevan (resep), dan 1 gagal (404).

## Catatan
- Pencarian mencocokkan **kata utuh** (kelas `PencariKata`), tidak peka huruf besar/kecil:
  "buatan" cocok dengan "Buatan," tetapi tidak dengan "buatannya"; frasa tetap cocok walau
  terpisah spasi ganda atau pergantian baris. Tidak ada pencocokan sinonim.
- PDF hasil scan (berisi gambar, bukan teks) tidak bisa dibaca karena butuh OCR.
- Beberapa situs memuat isi lewat JavaScript, sehingga teks yang terbaca bisa lebih sedikit
  dari yang terlihat di browser.
- Font di `assets/fonts` berlisensi SIL Open Font License; jika folder ini hilang, aplikasi
  otomatis memakai font sistem.
