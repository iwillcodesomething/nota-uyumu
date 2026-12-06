// Üretim: node scripts/kontrol_opus_uret.mjs /tmp/bas.wav && ffmpeg -i /tmp/bas.wav -ac 1 -ar 16000 -c:a libopus -b:a 24k -application voip -map_metadata -1 -fflags +bitexact web/tests/veri/whatsapp-bas-3-6.opus
// Sentetik "WhatsApp sesli mesajı": yardimci.ts soylenmisKayit ile aynı sentez (Bas ölçü 3–6, ölçü 4'ün 2. notası 2 yarım ses tiz)
import { writeFileSync } from 'node:fs'
const BAS = [48, 50, 52, 53, 55, 53, 52, 50, 52, 55, 57, 55, 53, 52, 50, 47, 48, 50, 52, 53, 55, 53, 52, 50, 52, 55, 57, 55, 53, 52, 50, 48]
const midiler = BAS.slice(8, 24).map((m, k) => (k === 5 ? m + 2 : m))
const hiz = 22050
const x = new Float32Array(Math.floor((0.8 + midiler.length * 0.5 + 0.8) * hiz))
midiler.forEach((m, k) => {
  const i0 = Math.floor((0.8 + k * 0.5) * hiz), uzun = 0.47
  let faz = 0
  for (let i = i0; i < Math.min(x.length, i0 + Math.floor(uzun * hiz)); i++) {
    const t = (i - i0) / hiz
    const vib = 30 * Math.min(1, Math.max(0, (t - 0.15) / 0.15)) * Math.sin(2 * Math.PI * 5.5 * t)
    faz += (2 * Math.PI * 440 * Math.pow(2, (m - 69 + vib / 100) / 12)) / hiz
    const z = Math.min(1, t / 0.03) * Math.min(1, Math.max(0, (uzun - t) / 0.04))
    let v = 0
    for (let h = 1; h <= 6; h++) v += Math.sin(h * faz) / h
    x[i] += 0.25 * z * v
  }
})
let d = 5
const genlik = Math.pow(10, -55 / 20)
for (let i = 0; i < x.length; i++) { d = (Math.imul(1664525, d) + 1013904223) >>> 0; x[i] += genlik * (d / 4294967296 - 0.5) }
const b = new ArrayBuffer(44 + x.length * 2), v = new DataView(b)
const yaz = (o, t) => { for (let i = 0; i < t.length; i++) v.setUint8(o + i, t.charCodeAt(i)) }
yaz(0, 'RIFF'); v.setUint32(4, 36 + x.length * 2, true); yaz(8, 'WAVEfmt '); v.setUint32(16, 16, true)
v.setUint16(20, 1, true); v.setUint16(22, 1, true); v.setUint32(24, hiz, true); v.setUint32(28, hiz * 2, true)
v.setUint16(32, 2, true); v.setUint16(34, 16, true); yaz(36, 'data'); v.setUint32(40, x.length * 2, true)
x.forEach((s, i) => v.setInt16(44 + i * 2, Math.max(-1, Math.min(1, s)) * 32767, true))
writeFileSync(process.argv[2], new Uint8Array(b))
