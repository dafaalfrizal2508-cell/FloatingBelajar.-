import crypto from "node:crypto";
import express from "express";
import OpenAI from "openai";
import rateLimit from "express-rate-limit";

const app = express();
app.disable("x-powered-by");
app.use(express.json({ limit: "6mb" }));
app.use(rateLimit({
  windowMs: 60_000,
  limit: 20,
  standardHeaders: "draft-7",
  legacyHeaders: false,
  message: { error: "Terlalu banyak permintaan. Coba lagi sebentar." }
}));

const apiKey = process.env.OPENAI_API_KEY;
const appToken = process.env.APP_API_TOKEN;
const model = process.env.OPENAI_MODEL || "gpt-6.2-sol";

if (!apiKey || !appToken) {
  console.error("Set OPENAI_API_KEY dan APP_API_TOKEN sebagai environment variables.");
  process.exit(1);
}
const client = new OpenAI({ apiKey });

const ALLOWED_IMAGE_TYPES = new Set(["image/jpeg", "image/png", "image/webp"]);
const MAX_IMAGE_BASE64_CHARS = 5_000_000; // sekitar 3,7 MB data foto

function authorized(req) {
  const header = req.get("authorization") || "";
  const supplied = header.startsWith("Bearer ") ? header.slice(7) : "";
  const a = Buffer.from(supplied);
  const b = Buffer.from(appToken);
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

app.get("/health", (_req, res) => res.json({ ok: true }));

app.post("/api/solve", async (req, res) => {
  if (!authorized(req)) return res.status(401).json({ error: "Token aplikasi tidak valid." });

  try {
    const question = String(req.body?.question || "").trim();
    const webSearch = req.body?.webSearch === true;
    const imageBase64 = typeof req.body?.imageBase64 === "string" ? req.body.imageBase64 : "";
    const imageMime = String(req.body?.imageMime || "image/jpeg");
    const hasImage = imageBase64.length > 0;

    if (!question && !hasImage) return res.status(400).json({ error: "Soal belum diisi." });
    if (question.length > 12000) return res.status(413).json({ error: "Soal terlalu panjang (maksimal 12.000 karakter)." });
    if (hasImage) {
      if (!ALLOWED_IMAGE_TYPES.has(imageMime)) {
        return res.status(400).json({ error: "Format foto tidak didukung. Gunakan JPEG, PNG, atau WebP." });
      }
      if (imageBase64.length > MAX_IMAGE_BASE64_CHARS) {
        return res.status(413).json({ error: "Foto terlalu besar. Pilih foto yang lebih kecil." });
      }
      if (!/^[A-Za-z0-9+/]+={0,2}$/.test(imageBase64)) {
        return res.status(400).json({ error: "Data foto tidak valid." });
      }
    }

    const instructions = [
      "Kamu adalah tutor belajar SMA berbahasa Indonesia.",
      "Jelaskan dengan bahasa sederhana, runtut, dan tidak mengarang data.",
      "Untuk soal hitungan: tulis diketahui, ditanya, rumus, substitusi angka, langkah hitung, dan kesimpulan.",
      "Jika soal kurang data atau ambigu, jelaskan apa yang kurang.",
      "Utamakan pemahaman konsep, bukan hanya jawaban akhir."
    ];
    if (hasImage) {
      instructions.push(
        "Soal diberikan dalam bentuk foto.",
        "Awali jawaban dengan bagian 'Soal yang terbaca:' berisi transkripsi soal dari foto, termasuk pilihan jawaban, tabel, atau keterangan gambar yang relevan.",
        "Jika ada bagian yang buram, terpotong, atau tidak terbaca, sebutkan dengan jelas dan jangan menebak.",
        "Jika foto tidak berisi soal, katakan itu apa adanya.",
        "Setelah transkripsi, lanjutkan dengan pembahasan."
      );
    }

    const content = [
      { type: "input_text", text: question || "Baca dan bahas soal yang ada pada foto ini." }
    ];
    if (hasImage) {
      content.push({
        type: "input_image",
        image_url: `data:${imageMime};base64,${imageBase64}`,
        detail: "high"
      });
    }

    const response = await client.responses.create({
      model,
      instructions: instructions.join(" "),
      input: [{ role: "user", content }],
      ...(webSearch ? { tools: [{ type: "web_search" }] } : {}),
      max_output_tokens: hasImage ? 1800 : 1200
    });
    res.json({ answer: response.output_text || "Model tidak menghasilkan teks jawaban." });
  } catch (error) {
    console.error("AI request failed:", error?.message || error);
    res.status(500).json({ error: "Gagal memproses soal. Periksa konfigurasi server atau coba lagi." });
  }
});

app.use((err, _req, res, _next) => {
  if (err?.type === "entity.too.large") {
    return res.status(413).json({ error: "Foto terlalu besar. Pilih foto yang lebih kecil." });
  }
  if (err?.type === "entity.parse.failed") {
    return res.status(400).json({ error: "Format permintaan tidak valid." });
  }
  console.error("Unhandled error:", err?.message || err);
  res.status(500).json({ error: "Terjadi kesalahan pada server." });
});

const port = Number(process.env.PORT || 3000);
app.listen(port, () => console.log(`FloatingBelajar backend aktif pada port ${port}`));
