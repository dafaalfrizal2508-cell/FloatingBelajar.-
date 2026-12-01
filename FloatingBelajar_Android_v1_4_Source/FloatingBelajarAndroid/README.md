# FloatingBelajar Android v1.4

Project Android native Kotlin untuk floating assistant:
- Bubble RB yang bisa digeser.
- Panel mengambang yang bisa dipindahkan dan diubah ukurannya.
- Input soal manual.
- Pilih foto soal dari galeri (maks. 1 foto); AI membaca soal pada foto lalu membahasnya.
- Kerangka pembahasan lokal.
- Integrasi AI Responses API melalui backend HTTPS.
- Token aplikasi untuk melindungi endpoint backend.
- Opsi pencarian referensi web.

## Build APK
1. Buka folder project ini di Android Studio.
2. Pastikan Android SDK 35 terpasang dan Gradle Sync berhasil.
3. Pilih Build > Build Bundle(s) / APK(s) > Build APK(s).
4. APK debug ada di `app/build/outputs/apk/debug/app-debug.apk`.

## Deploy backend
Ikuti `backend/README.md`. Jangan memasukkan API key OpenAI ke APK atau repository publik.

## Hubungkan AI
Masukkan URL endpoint HTTPS dan token aplikasi pada panel floating. Token harus sama dengan `APP_API_TOKEN` di server.

## Foto soal
Tekan tombol "Pilih foto soal dari galeri" di panel. Panel akan tersembunyi sementara, pilih foto, lalu panel muncul lagi dengan pratinjau foto. Tekan Tanya AI; jawaban diawali "Soal yang terbaca" supaya hasil baca foto bisa dicek dulu. Foto diperkecil otomatis (maks. 1600 px). Model di `OPENAI_MODEL` harus mendukung input gambar.

## Batasan
Aplikasi hanya memproses soal yang diketik atau fotonya dipilih sendiri oleh pengguna dari galeri. Foto dikirim ke backend lalu ke penyedia AI; jangan pilih foto yang berisi data pribadi. Tidak membaca layar aplikasi lain, tidak memakai Accessibility/OCR untuk mengambil soal, dan tidak melewati login atau Anti-Cheat Soal Pintar.
