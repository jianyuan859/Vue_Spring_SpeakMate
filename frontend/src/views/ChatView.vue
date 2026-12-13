<!--
  views/ChatView.vue —— 陪练页：打电话式连续对话

  和别的页面不同，这一页没有聊天框堆叠，只有一个「通话界面」：
    大头像 + 呼吸光圈 + 状态文字（她在说话 / 轮到你说 / 她在想）
  流程：开始通话 -> 她说开场白 -> 自动开麦 -> 你说话 -> 自动发送 -> 她回话 -> 再开麦 …
  字幕不在这里刷屏，全部存进「我的 -> 历史对话 -> 字幕回看」。
-->
<template>
  <div class="call-page">
    <div class="call-card">
      <!-- 顶部：语种 + 计时 + 模型状态 -->
      <div class="top">
        <span class="pill">{{ lang.cnName }} · {{ sceneLabel }}</span>
        <span class="clock">{{ mmss }}</span>
        <span class="pill" :class="{ api: realApi }">{{ realApi ? '在线模型' : '本地模拟' }}</span>
      </div>

      <!-- 头像 + 状态 -->
      <div class="stage">
        <div :class="['ring', phase]">
          <span class="halo h1"></span>
          <span class="halo h2"></span>
          <div class="avatar">{{ coachName.slice(0, 1) }}</div>
        </div>
        <h2>{{ coachName }}</h2>
        <p class="status">{{ statusText }}</p>
        <p v-if="partial" class="partial">“{{ partial }}”</p>
        <p v-else class="partial ghost-text">{{ phaseHint }}</p>
      </div>

      <!-- 本轮评分小条（评分详情在「我的」里看） -->
      <div v-if="lastScore" class="score-strip">
        本轮 {{ lastScore.total }} 分 · 已聊 {{ rounds }} 轮
      </div>

      <!-- 控制区 -->
      <div class="controls">
        <template v-if="phase === 'idle' || phase === 'ended'">
          <button class="main-btn" @click="startCall">{{ phase === 'ended' ? '再打一通' : '开始通话' }}</button>
          <button v-if="sessionId" class="sub-btn" @click="openTranscript">看这段字幕</button>
        </template>

        <template v-else>
          <div class="ctl-item">
            <button class="round-btn" :class="{ off: muted }" @click="toggleMute">
              {{ muted ? '🔇' : '🎤' }}
            </button>
            <span>{{ muted ? '已静音' : '麦克风' }}</span>
          </div>

          <div class="ctl-item">
            <button class="hangup" @click="hangup">挂断</button>
            <span>结束通话</span>
          </div>

          <div class="ctl-item">
            <button class="round-btn" :class="{ off: !textMode }" @click="toggleText">
              ⌨️
            </button>
            <span>{{ textMode ? '打字中' : '打字模式' }}</span>
          </div>
        </template>
      </div>

      <!-- 打字模式：不方便说话时的备用通道 -->
      <div v-if="textMode && phase !== 'idle' && phase !== 'ended'" class="typing">
        <input
          v-model="draft"
          :placeholder="`用${lang.cnName}打一句…`"
          @keydown.enter="sendTyped"
        />
        <button :disabled="!draft.trim() || phase === 'thinking'" @click="sendTyped">发</button>
      </div>

      <p v-if="tip" class="tip">{{ tip }}</p>
      <p v-if="!canListen" class="tip">当前浏览器不支持语音识别，已自动切到打字模式（Chrome / Edge 支持）</p>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { api } from '../api'
import { canListen, createLiveRecognizer, speakAsync, stopSpeak } from '../speech'
import { go, langByCode, store } from '../store'

const sessionId = ref(null)
const greeting = ref('')
const phase = ref('idle')
const partial = ref('')
const tip = ref('')
const muted = ref(false)
const textMode = ref(!canListen)
const draft = ref('')
const rounds = ref(0)
const lastScore = ref(null)
const seconds = ref(0)
const realApi = computed(() => store.llm?.realEnabled === true)

let rec = null
let timerId = null
let token = 0

const lang = computed(() => langByCode(store.lang))
const coachName = computed(() => lang.value.coachName)
const sceneLabel = computed(() => ({ daily: '闲聊', interview: '面试', travel: '旅行', food: '约饭' }[store.scene] || '闲聊'))

const mmss = computed(() => {
  const m = String(Math.floor(seconds.value / 60)).padStart(2, '0')
  const s = String(seconds.value % 60).padStart(2, '0')
  return `${m}:${s}`
})

const statusText = computed(() => ({
  idle: '准备好了就拨过去',
  dialing: '正在接通…',
  coach: `${coachName.value} 正在说话`,
  listening: '轮到你了，直接说',
  thinking: '她在想怎么回你…',
  muted: '麦克风已静音',
  typing: '打字模式',
  ended: '通话已结束'
}[phase.value] || ''))

const phaseHint = computed(() => ({
  idle: '点下面的按钮开始，像打电话一样，一句接一句聊',
  dialing: '',
  coach: '不用等，听完直接接话就行',
  listening: '说完停一下，她会自己接上',
  thinking: '',
  muted: '点麦克风图标恢复',
  typing: '输入后回车发送',
  ended: '这段对话已经存进「我的」，可以去回看字幕和评分'
}[phase.value] || ''))

function startTimer() {
  seconds.value = 0
  clearInterval(timerId)
  timerId = setInterval(() => { seconds.value++ }, 1000)
}

async function ensureSession() {
  if (sessionId.value) return
  const data = await api.createSession({ userName: store.userName, lang: store.lang, scene: store.scene })
  sessionId.value = data.sessionId
  store.currentSessionId = data.sessionId
  greeting.value = data.greeting || ''
}

/** 开始/继续通话 */
async function startCall() {
  tip.value = ''
  muted.value = false
  const my = ++token
  phase.value = 'dialing'
  startTimer()
  try {
    await ensureSession()
    if (my !== token) return
    const opener = greeting.value || 'Hi!'
    await speak(opener)
    if (my !== token) return
    listen()
  } catch (e) {
    tip.value = e.message
    phase.value = 'ended'
  }
}

function speak(text) {
  phase.value = 'coach'
  return speakAsync(text, lang.value.ttsLang, store.ttsRate)
}

/** 开麦：说完一句自动进入下一轮 */
function listen() {
  if (muted.value) { phase.value = 'muted'; return }
  if (textMode.value || !canListen) { phase.value = 'typing'; return }
  const my = token
  partial.value = ''
  let handled = false
  rec = createLiveRecognizer({
    lang: lang.value.asrLang,
    onPartial: (t) => { partial.value = t },
    onFinal: (t) => { handled = true; sendTurn(t) },
    onEnd: () => {
      if (!handled && phase.value === 'listening' && !muted.value && my === token) {
        setTimeout(() => {
          if (phase.value === 'listening' && !muted.value && my === token) listen()
        }, 700)
      }
    },
    onError: (err) => {
      if (err === 'not-allowed' || err === 'service-not-allowed') {
        tip.value = '没有麦克风权限，浏览器地址栏里允许一下，或切打字模式'
        textMode.value = true
        phase.value = 'typing'
      }
    }
  })
  if (!rec) { textMode.value = true; phase.value = 'typing'; return }
  phase.value = 'listening'
  rec.start()
}

async function sendTurn(text) {
  if (!text || !sessionId.value) return
  const my = token
  rec && rec.abort()
  phase.value = 'thinking'
  partial.value = ''
  try {
    const reply = await api.send(sessionId.value, text)
    if (my !== token) return
    rounds.value++
    lastScore.value = reply
    await speak(reply.reply)
    if (my !== token) return
    listen()
  } catch (e) {
    tip.value = e.message
    phase.value = 'ended'
  }
}

function sendTyped() {
  const t = draft.value.trim()
  if (!t) return
  draft.value = ''
  sendTurn(t)
}

function toggleMute() {
  muted.value = !muted.value
  if (muted.value) {
    rec && rec.abort()
    phase.value = 'muted'
  } else {
    listen()
  }
}

function toggleText() {
  textMode.value = !textMode.value
  if (textMode.value) {
    rec && rec.abort()
    phase.value = 'typing'
  } else {
    listen()
  }
}

function hangup() {
  token++
  stopSpeak()
  rec && rec.abort()
  rec = null
  clearInterval(timerId)
  phase.value = 'ended'
  partial.value = ''
}

function openTranscript() {
  if (!sessionId.value) return
  store.viewingSessionId = sessionId.value
  go('transcript')
}

onMounted(async () => {
  if (store.currentSessionId) {
    sessionId.value = store.currentSessionId
    try {
      const msgs = await api.history(sessionId.value)
      const lastCoach = [...msgs].reverse().find(m => m.role === 'assistant')
      greeting.value = lastCoach ? lastCoach.content : 'Hi again!'
      rounds.value = msgs.filter(m => m.role === 'user').length
    } catch { }
  }
})

onUnmounted(() => {
  token++
  stopSpeak()
  rec && rec.abort()
  clearInterval(timerId)
})
</script>

<style scoped>
.call-page { max-width: 720px; margin: 0 auto; }

/* 通话卡：深色渐变，和其余浅色页面区分开 */
.call-card {
  position: relative;
  background: radial-gradient(120% 130% at 50% 0%, #10403a 0%, #08211c 55%, #04120f 100%);
  color: #e2e8f0;
  border-radius: 24px;
  padding: 20px 22px 26px;
  min-height: 560px;
  display: flex;
  flex-direction: column;
  box-shadow: 0 26px 60px rgba(4, 18, 15, .45);
  overflow: hidden;
}

.top { display: flex; align-items: center; justify-content: space-between; font-size: 11px; }
.pill {
  padding: 4px 10px; border-radius: 999px;
  background: rgba(148, 163, 184, .16); color: #cbd5e1;
}
.pill.api { background: rgba(34, 197, 94, .18); color: #86efac; }
.clock { color: #94a3b8; font-variant-numeric: tabular-nums; letter-spacing: 1px; }

.stage { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6px; }
.stage h2 { margin: 14px 0 0; font-size: 20px; color: #f8fafc; }

/* 头像外圈的呼吸光圈 */
.ring { position: relative; width: 132px; height: 132px; display: grid; place-items: center; }
.avatar {
  width: 108px; height: 108px; border-radius: 50%;
  background: linear-gradient(140deg, #22c9a6, #0b7a5c);
  display: grid; place-items: center;
  font-size: 40px; font-weight: 700; color: #fff;
  box-shadow: 0 14px 34px rgba(10, 120, 92, .45);
  z-index: 2;
}
.halo {
  position: absolute; inset: 0; border-radius: 50%;
  border: 1px solid rgba(45, 212, 191, .45);
  opacity: 0;
}
/* 说话时两圈错开扩散，像声波 */
.ring.coach .halo, .ring.listening .halo { animation: pulse 2.2s ease-out infinite; }
.ring.listening .halo { border-color: rgba(34, 197, 94, .55); }
.ring.coach .h2 { animation-delay: 1.1s; }
.ring.listening .h2 { animation-delay: 1.1s; }
@keyframes pulse {
  0% { transform: scale(1); opacity: .7; }
  100% { transform: scale(1.55); opacity: 0; }
}

.status { margin: 6px 0 0; font-size: 13px; color: #9fe4d0; }
.partial {
  margin: 10px 18px 0; min-height: 22px; font-size: 15px;
  color: #f8fafc; text-align: center; line-height: 1.6;
}
.ghost-text { color: #64748b; font-size: 12px; }

.score-strip {
  text-align: center; font-size: 12px; color: #94a3b8;
  border-top: 1px solid rgba(148, 163, 184, .16);
  padding-top: 10px; margin-top: 6px;
}

.controls { display: flex; align-items: flex-start; justify-content: center; gap: 26px; margin-top: 22px; }
.ctl-item { display: flex; flex-direction: column; align-items: center; gap: 7px; }
.ctl-item span { font-size: 10px; color: #7c9c93; letter-spacing: .3px; }
.main-btn {
  border: none; cursor: pointer; border-radius: 999px;
  background: linear-gradient(135deg, #14b8a6, #0b7a5c);
  color: #fff; font-size: 15px; font-weight: 600;
  padding: 14px 42px; box-shadow: 0 12px 28px rgba(79, 70, 229, .4);
}
.sub-btn {
  border: 1px solid rgba(148, 163, 184, .3); background: transparent;
  color: #cbd5e1; border-radius: 999px; padding: 12px 20px; font-size: 13px; cursor: pointer;
}
.hangup {
  width: 74px; height: 74px; border-radius: 50%; border: none; cursor: pointer;
  background: #ef4444; color: #fff; font-size: 13px; font-weight: 600;
  box-shadow: 0 10px 24px rgba(239, 68, 68, .45);
}
.round-btn {
  width: 52px; height: 52px; border-radius: 50%; cursor: pointer;
  border: 1px solid rgba(148, 163, 184, .3);
  background: rgba(148, 163, 184, .12); color: #e2e8f0; font-size: 18px;
}
.round-btn.off { background: rgba(239, 68, 68, .18); border-color: rgba(239, 68, 68, .4); }

.typing { display: flex; gap: 8px; margin-top: 14px; }
.typing input {
  flex: 1; border-radius: 12px; border: 1px solid rgba(148, 163, 184, .3);
  background: rgba(15, 23, 42, .6); color: #f1f5f9; padding: 11px 14px; font-size: 14px; outline: none;
}
.typing button {
  border: none; border-radius: 12px; padding: 0 20px; cursor: pointer;
  background: #0e9f78; color: #fff; font-size: 14px;
}
.typing button:disabled { opacity: .45; cursor: not-allowed; }

.tip { margin: 12px 0 0; text-align: center; font-size: 12px; color: #fbbf24; }

@media (max-width: 640px) {
  .call-card { min-height: 520px; border-radius: 18px; padding: 16px; }
  .ring { width: 112px; height: 112px; }
  .avatar { width: 92px; height: 92px; font-size: 34px; }
}
</style>
