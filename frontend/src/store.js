// store.js —— 全局状态（不引 Vuex/Pinia，一个 reactive 对象够用）
import { reactive } from 'vue'

const LS_KEY = 'yuBanAI.prefs'

function loadPrefs() {
  try {
    return JSON.parse(localStorage.getItem(LS_KEY) || '{}')
  } catch {
    return {}
  }
}

const saved = loadPrefs()

export const store = reactive({
  view: 'home',

  userName: saved.userName || 'learner-' + Math.floor(Math.random() * 1000),
  lang: saved.lang || 'en',
  scene: saved.scene || 'daily',
  ttsRate: saved.ttsRate ?? 0.95,
  autoSpeak: saved.autoSpeak ?? true,

  languages: [],
  currentSessionId: null,
  viewingSessionId: null,
  health: null,
  llm: null
})

export function savePrefs() {
  localStorage.setItem(LS_KEY, JSON.stringify({
    userName: store.userName,
    lang: store.lang,
    scene: store.scene,
    ttsRate: store.ttsRate,
    autoSpeak: store.autoSpeak
  }))
}

export function go(view) {
  store.view = view
}

export function langByCode(code) {
  return store.languages.find(l => l.code === code) ||
    { code: 'en', cnName: '英语', nativeName: 'English', coachName: 'Emma', ttsLang: 'en-US', asrLang: 'en-US' }
}
