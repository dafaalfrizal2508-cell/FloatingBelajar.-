# Backend AI FloatingBelajar

Backend Node.js untuk menghubungkan APK ke OpenAI Responses API.

## Deploy via Render
1. Buat repository GitHub dan unggah folder `backend` sebagai root repository, atau sesuaikan Root Directory saat membuat Web Service.
2. Buka https://render.com/ lalu buat **New > Web Service** dari repository.
3. Build command: `npm install`; Start command: `npm start`.
4. Tambahkan environment variables:
   - `OPENAI_API_KEY`: API key dari OpenAI Platform.
   - `APP_API_TOKEN`: token acak panjang (minimal 32 karakter), rahasiakan.
   - `OPENAI_MODEL`: `gpt-6.2-sol` (bisa diganti model yang tersedia di akun API).
5. Deploy dan cek `https://alamat-server/health`. Hasil sehat: `{"ok":true}`.
6. Endpoint aplikasi adalah `https://alamat-server/api/solve`.

## Hubungkan APK
Di panel FloatingBelajar:
- URL backend: `https://alamat-server/api/solve`
- Token aplikasi: isi sama persis dengan `APP_API_TOKEN` di Render.
- Tempel soal, pilih apakah AI boleh mencari referensi web, lalu tekan Tanya AI.

## Kontrak API
POST `/api/solve`
Header `Authorization: Bearer <APP_API_TOKEN>`
JSON:
```json
{ "question": "Jelaskan hukum Archimedes", "webSearch": false }
```
Opsional untuk foto soal (`question` boleh kosong jika ada foto):
```json
{ "question": "", "webSearch": false, "imageBase64": "<base64 tanpa prefix>", "imageMime": "image/jpeg" }
```
Format foto: JPEG, PNG, atau WebP; maksimal sekitar 3,7 MB. Model harus mendukung input gambar.
Balasan:
```json
{ "answer": "..." }
```

## Biaya dan keamanan
- API key hanya berada di server, bukan APK.
- Token aplikasi wajib untuk setiap request.
- Rate limit 20 request/menit per alamat IP dan batas input 12.000 karakter.
- Web search opsional dan dapat menambah biaya. Periksa harga API sebelum mengaktifkannya.
- Untuk penggunaan publik, tambahkan autentikasi pengguna dan kuota per akun.
