import './styles.css'
import { baslat, bildir } from './ui'

window.addEventListener('unhandledrejection', (e) => {
  console.error(e.reason)
  bildir('Beklenmeyen bir hata oldu. Sayfayı yenileyip tekrar dene.')
})

void baslat()

// Çevrimdışı çalışma: yalnızca üretim derlemesinde ve güvenli bağlamda (HTTPS / localhost)
if ('serviceWorker' in navigator && import.meta.env.PROD) {
  window.addEventListener('load', () => { navigator.serviceWorker.register('./sw.js').catch(() => { /* özel pencere vb. */ }) })
}
