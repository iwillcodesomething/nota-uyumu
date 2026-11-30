// Mikrofon örneklerini ana iş parçacığına 2048'lik bloklar hâlinde gönderir.
// Her blokla, bloğun ilk örneğinin ses bağlamı karesi (currentFrame) da gelir: zamanlama buna göre yapılır.
class NuMikrofon extends AudioWorkletProcessor {
  constructor() {
    super()
    this.buf = new Float32Array(2048)
    this.n = 0
    this.ilkKare = 0
  }
  process(inputs) {
    const ch = inputs[0] && inputs[0][0]
    if (ch) {
      for (let i = 0; i < ch.length; i++) {
        if (this.n === 0) this.ilkKare = currentFrame + i
        this.buf[this.n++] = ch[i]
        if (this.n === this.buf.length) {
          this.port.postMessage({ kare: this.ilkKare, veri: this.buf }, [this.buf.buffer])
          this.buf = new Float32Array(2048)
          this.n = 0
        }
      }
    }
    return true
  }
}
registerProcessor('nu-mikrofon', NuMikrofon)
