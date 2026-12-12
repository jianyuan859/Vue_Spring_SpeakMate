// speech.js —— 浏览器语音能力封装（朗读 + 实时听写）
//
// 用到的都是 Web Speech API，Chrome / Edge 原生支持：
//   speechSynthesis      文字转语音
//   SpeechRecognition    语音转文字
// 打电话模式的核心是「说完就听、听完就说」的循环，所以朗读要做成 Promise，
// 识别要拿到中间结果（边说你边看到字）。

export const canSpeak = typeof window !== 'undefined' && 'speechSynthesis' in window

/** 朗读并返回 Promise：读完（或被打断）后 resolve，供通话循环接着开麦克风 */
export function speakAsync(text, lang = 'en-US', rate = 0.95) {
  return new Promise((resolve) => {
    if (!canSpeak || !text) return resolve()
    window.speechSynthesis.cancel()
    const u = new SpeechSynthesisUtterance(text)
    u.lang = lang
    u.rate = rate
    try {
      const v = window.speechSynthesis.getVoices().find(x => x.lang && x.lang.toLowerCase().startsWith(lang.slice(0, 2)))
      if (v) u.voice = v
    } catch { }
    let done = false
    const finish = () => { if (!done) { done = true; resolve() } }
    u.onend = finish
    u.onerror = finish
    setTimeout(finish, Math.min(20000, 2500 + text.length * 90))
    window.speechSynthesis.speak(u)
  })
}

/** 兼容旧调用 */
export function speak(text, lang = 'en-US', rate = 0.95) {
  if (!canSpeak) throw new Error('当前浏览器不支持语音朗读，建议用 Chrome 或 Edge')
  speakAsync(text, lang, rate)
}

export function stopSpeak() {
  if (canSpeak) window.speechSynthesis.cancel()
}

export function recognizerCtor() {
  return window.SpeechRecognition || window.webkitSpeechRecognition || null
}

export const canListen = typeof window !== 'undefined' && !!recognizerCtor()

/**
 * 实时识别器：返回中间结果（边说话边出字），说完一句触发 onFinal。
 * onEnd 在识别自然结束时触发，调用方据此判断是「说完了」还是「没听到声音」。
 */
export function createLiveRecognizer({ lang = 'en-US', onPartial, onFinal, onEnd, onError }) {
  const Ctor = recognizerCtor()
  if (!Ctor) {
    onError && onError('当前浏览器不支持语音识别，请用 Chrome/Edge，或切到打字模式')
    return null
  }
  const rec = new Ctor()
  rec.lang = lang
  rec.interimResults = true
  rec.continuous = false
  rec.maxAlternatives = 1

  let finalText = ''
  let aborted = false

  rec.onresult = (e) => {
    let interim = ''
    for (let i = e.resultIndex; i < e.results.length; i++) {
      const r = e.results[i]
      if (r.isFinal) finalText += r[0].transcript
      else interim += r[0].transcript
    }
    if (interim) onPartial && onPartial(finalText + interim)
    if (finalText) onPartial && onPartial(finalText)
  }
  rec.onerror = (e) => {
    onError && onError(e.error)
  }
  rec.onend = () => {
    const text = finalText.trim()
    if (text) onFinal && onFinal(text)
    onEnd && onEnd({ text, aborted })
  }

  return {
    start() { finalText = ''; aborted = false; try { rec.start() } catch (e) { onError && onError(String(e)) } },
    stop() { aborted = true; try { rec.stop() } catch { } },
    abort() { aborted = true; try { rec.abort() } catch { } }
  }
}
