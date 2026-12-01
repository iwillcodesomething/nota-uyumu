import './styles.css'
import { baslat, bildir } from './ui'
import { M } from './metinler'

window.addEventListener('unhandledrejection', (e) => {
  console.error(e.reason)
  bildir(M.genel.beklenmeyenHata)
})

void baslat()

// Çevrimdışı çalışma: yalnızca üretim derlemesinde ve güvenli bağlamda (HTTPS / localhost)
if ('serviceWorker' in navigator && import.meta.env.PROD) {
  window.addEventListener('load', () => { navigator.serviceWorker.register('./sw.js').catch(() => { /* özel pencere vb. */ }) })
}
