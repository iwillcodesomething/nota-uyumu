import { defineConfig, devices } from '@playwright/test'

const chromium = {
  permissions: ['microphone'],
  launchOptions: {
    args: ['--autoplay-policy=no-user-gesture-required', '--use-fake-ui-for-media-stream'],
    ...(process.env.PW_CHROMIUM ? { executablePath: process.env.PW_CHROMIUM } : {}),
  },
}

/**
 * KVKK onayı (src/onay.ts) bütün testlerde önceden verilmiş sayılır; testler onay penceresine takılmaz. Parti de
 * "Bilmiyorum" seçilmiş sayılır (Görev 6 D2: her eser ilk partiyle açılır, eski davranış); parti sorusunu
 * tests/ilk-acilis.spec.ts sınar.
 * Onayın kendisini sınayan tests/onay.spec.ts bu ön onayı kaldırır (test.use({ storageState: ONAYSIZ })).
 */
/** Yerelde aynı makinede paralel çalışan oturumlar çakışmasın diye kapı değiştirilebilir (PW_PORT); CI'da 4173. */
const PORT = process.env.PW_PORT ?? '4173'
const ADRES = `http://localhost:${PORT}`

const ONAYLI = {
  cookies: [],
  origins: [{ origin: ADRES, localStorage: [{ name: 'kvkk-onay', value: '1' }, { name: 'nu-parti', value: '?' }] }],
}

// Uçtan uca testler üretim derlemesi (vite preview) üzerinde koşar: service worker ve çevrimdışı çalışma da sınanır.
/**
 * GOREV-5 T12: deneysel hoparlör modunun testleri (@deneysel, K-024) zorunlu koşuda çalışmaz; WebKit'te benzetilmiş odanın
 * kalibrasyonu ara sıra "yankılı" buluyor (50 çalıştırmada 3). Ayrı, zorunlu olmayan CI işinde DENEYSEL=1 ile çalışır.
 */
const DENEYSEL = process.env.DENEYSEL === '1'

export default defineConfig({
  grep: DENEYSEL ? /@deneysel/ : undefined,
  grepInvert: DENEYSEL ? undefined : /@deneysel/,
  testDir: './tests',
  timeout: 90_000,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: `${ADRES}/`,
    locale: 'tr-TR',
    storageState: ONAYLI,
  },
  projects: [
    { name: 'masaustu', use: { ...devices['Desktop Chrome'], ...chromium } },
    { name: 'telefon', use: { ...devices['Pixel 7'], ...chromium } },
    // Safari motoru (iPhone görünümü). Yerelde WebKit kurulu değilse PW_WEBKIT=0 ile atlanır.
    ...(process.env.PW_WEBKIT === '0' ? [] : [{ name: 'iphone', use: { ...devices['iPhone 13'] } }]),
  ],
  webServer: { command: PORT === '4173' ? 'npm run preview' : `npx vite preview --port ${PORT} --strictPort`, url: `${ADRES}/`, reuseExistingServer: !process.env.CI, timeout: 60_000 },
})
