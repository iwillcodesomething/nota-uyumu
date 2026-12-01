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
  // Yeni sürüm etkinleşince söylenir (eski sayfa açık kalırsa kodu eski kalır; enhance-pwa "eski dağıtım yok").
  // İlk kurulumdaki devralma (önceden denetleyici yokken) yeni sürüm değildir.
  const oncedenDenetleniyordu = !!navigator.serviceWorker.controller
  navigator.serviceWorker.addEventListener('controllerchange', () => { if (oncedenDenetleniyordu) bildir(M.genel.yeniSurum) })
  window.addEventListener('load', () => { navigator.serviceWorker.register('./sw.js').catch(() => { /* özel pencere vb. */ }) })
}
