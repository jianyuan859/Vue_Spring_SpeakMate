<!--
  views/TranscriptView.vue —— 一段对话的详情：双方字幕 + 评分总结 + 翻译

  版式：浅色卡片 + 聊天气泡流（她靠左、我靠右），顶部一条工具带控制「翻译成什么语言」。
  翻译是"事后翻"：点一次把整段字幕批量发到 /api/translate，结果挂在每句下面。
-->
<template>
  <div class="detail">
    <!-- 顶部工具带 -->
    <div class="bar">
      <button class="back" @click="go('mine')">← 我的</button>

      <div class="title">
        <b>{{ meta.langName || '对话' }} · {{ sceneLabel }}</b>
        <span>{{ meta.coachName || 'AI' }} · {{ fmt(meta.startedAt) }} · {{ meta.messageCount || 0 }} 条</span>
      </div>

      <div class="ops">
        <button class="ghost" :class="{ on: onlyCoach }" @click="onlyCoach = !onlyCoach">
          {{ onlyCoach ? '只看她说' : '双方字幕' }}
        </button>
        <button class="ghost" @click="replay">{{ playing ? '■ 停止' : '▶ 连播' }}</button>
      </div>
    </div>

    <!-- 翻译工具 -->
    <div class="trans-bar">
      <label class="switch">
        <input type="checkbox" v-model="showTrans" @change="onToggleTrans" />
        <span class="track" :class="{ on: showTrans }"><span class="knob"></span></span>
        <span class="switch-text">{{ showTrans ? '隐藏译文' : '显示译文' }}</span>
      </label>

      <div class="trans-right">
        <span class="t-label">翻译成</span>
        <select v-model="target" @change="onTargetChange">
          <option v-for="l in targets" :key="l.code" :value="l.code">{{ l.cnName }}</option>
        </select>
        <button class="mini-btn" :disabled="translating" @click="onTranslateClick">
          {{ translating ? '翻译中…' : '翻译这段' }}
        </button>
      </div>
    </div>

    <p v-if="transNote" class="note">{{ transNote }}</p>
    <p v-if="tip" class="tip">{{ tip }}</p>

    <!-- 评分总结卡 -->
    <section v-if="summary.rounds" class="summary">
      <div class="sm-score">
        <div class="big-ring" :style="{ '--p': (summary.avgTotal * 10) + '%' }">
          <span>{{ summary.avgTotal }}</span>
        </div>
        <div class="sm-score-text">
          <b>{{ summary.level }}</b>
          <span>{{ summary.rounds }} 轮 · {{ summary.minutes }} 分钟</span>
        </div>
      </div>

      <div class="dims">
        <div class="dim" v-for="d in dims" :key="d.key">
          <span class="d-name">{{ d.label }}</span>
          <span class="d-track"><span class="d-fill" :style="{ width: (summary[d.key] * 10) + '%' }"></span></span>
          <b>{{ summary[d.key] }}</b>
        </div>
      </div>

      <div class="sm-side">
        <span class="tag">最好 {{ summary.best }}</span>
        <span class="tag">最低 {{ summary.worst }}</span>
        <span class="tag brand">短板 {{ summary.weakest }}</span>
        <p class="advice">{{ summary.advice }}</p>
      </div>
    </section>

    <!-- 字幕气泡流 -->
    <div class="bubbles scroll-area">
      <div v-for="(m, i) in shown" :key="m.id || i" :class="['row', m.role]">
        <div class="avatar">{{ m.role === 'user' ? '我' : (meta.coachName || 'AI').slice(0, 1) }}</div>

        <div class="bubble-wrap">
          <div class="b-head">
            <span class="who">{{ m.role === 'user' ? '我' : (meta.coachName || 'AI') }}</span>
            <span class="ts">{{ clock(m.createdAt) }}</span>
            <span v-if="m.round" class="round">第 {{ m.round }} 轮</span>
            <span v-if="m.score" :class="['pill-score', cls(m.score.total)]">{{ m.score.total }} 分</span>
            <span class="b-ops">
              <button class="mini" @click="speakIt(m.content)">🔊</button>
              <button class="mini" @click="copy(m.content)">复制</button>
            </span>
          </div>

          <p class="line">{{ m.content }}</p>

          <!-- 译文：只在开关打开且这一句有译文时出现 -->
          <p v-if="showTrans && trans[realIndex(i)]" class="trans">
            <span class="t-mark">译</span>{{ trans[realIndex(i)] }}
          </p>
          <p v-else-if="showTrans && transLoaded && trans[realIndex(i)] === null" class="trans muted">
            离线词表没覆盖到这句，接入在线模型后可翻译
          </p>

          <p v-if="m.role === 'user' && m.score && m.score.comment" class="comment">{{ m.score.comment }}</p>
        </div>
      </div>

      <div v-if="!rows.length" class="empty">这段对话还没有内容。</div>
    </div>

    <div class="foot">
      <span>{{ summary.rounds }} 轮评分 · 平均 {{ summary.avgTotal }} 分</span>
      <button class="cta" @click="resume">再聊这段</button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import { speak, stopSpeak } from '../speech'
import { go, store } from '../store'

const id = store.viewingSessionId
const meta = ref({})
const rows = ref([])
const summary = ref({})
const onlyCoach = ref(false)
const tip = ref('')
const playing = ref(false)

/* ---------------- 翻译 ---------------- */
const targets = [
  { code: 'zh', cnName: '中文' },
  { code: 'en', cnName: '英语' },
  { code: 'ja', cnName: '日语' },
  { code: 'ko', cnName: '韩语' },
  { code: 'fr', cnName: '法语' },
  { code: 'de', cnName: '德语' },
  { code: 'es', cnName: '西班牙语' }
]
const target = ref(localStorage.getItem('yuBanAI.transTarget') || 'zh')
const showTrans = ref(localStorage.getItem('yuBanAI.showTrans') === '1')
const translating = ref(false)
const transLoaded = ref(false)
const transNote = ref('')
const trans = ref({})

const dims = [
  { key: 'avgGrammar', label: '语法' },
  { key: 'avgFluency', label: '流利度' },
  { key: 'avgVocabulary', label: '词汇' }
]

const sceneLabel = computed(() =>
  ({ daily: '日常闲聊', interview: '面试练习', travel: '旅行场景', food: '约饭' }[meta.value.scene] || '日常闲聊'))

const shown = computed(() => onlyCoach.value ? rows.value.filter(m => m.role === 'assistant') : rows.value)

/** 气泡里显示的是过滤后的列表，翻译表是按原始行存的，要换算回去 */
function realIndex(viewIndex) {
  if (!onlyCoach.value) return viewIndex
  const targetRow = shown.value[viewIndex]
  return rows.value.findIndex(r => r === targetRow)
}

function fmt(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

function clock(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const p = (n) => String(n).padStart(2, '0')
  return `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

function cls(v) {
  return v >= 8 ? 'good' : v >= 6 ? 'mid' : 'low'
}

/* ---------------- 翻译动作 ---------------- */

function onToggleTrans() {
  localStorage.setItem('yuBanAI.showTrans', showTrans.value ? '1' : '0')
  if (showTrans.value && !transLoaded.value) translate()
}

function onTargetChange() {
  localStorage.setItem('yuBanAI.transTarget', target.value)
  trans.value = {}
  transLoaded.value = false
  transNote.value = ''
  if (showTrans.value) translate()
}

/** 点"翻译这段"时顺手打开开关，避免用户以为按钮没反应 */
function onTranslateClick() {
  if (!showTrans.value) {
    showTrans.value = true
    localStorage.setItem('yuBanAI.showTrans', '1')
  }
  translate()
}

/** 一次把整段字幕发过去，回来的是等长数组；null 表示这句离线翻不了 */
async function translate() {
  if (!rows.value.length) return
  translating.value = true
  transNote.value = ''
  try {
    const texts = rows.value.map(r => r.content || '')
    const res = await api.translate({
      texts,
      target: target.value,
      source: meta.value.lang || store.lang,
      coachName: meta.value.coachName || ''
    })
    const map = {}
    const list = res.translations || []
    rows.value.forEach((_, i) => {
      map[i] = list[i] == null || list[i] === '' ? null : list[i]
    })
    trans.value = map
    transLoaded.value = true
    transNote.value = res.note || ''
  } catch (e) {
    transNote.value = '翻译失败：' + e.message
  } finally {
    translating.value = false
  }
}

/* ---------------- 其它操作 ---------------- */

function speakIt(text) {
  try {
    speak(text, meta.value.ttsLang || 'en-US', store.ttsRate)
  } catch (e) {
    tip.value = e.message
  }
}

async function copy(text) {
  try {
    await navigator.clipboard.writeText(text)
    tip.value = '已复制'
    setTimeout(() => { if (tip.value === '已复制') tip.value = '' }, 1200)
  } catch {
    tip.value = '当前浏览器不允许写剪贴板'
  }
}

/** 连播：一句接一句，播放中再点一次就停 */
function replay() {
  if (playing.value) { playing.value = false; stopSpeak(); return }
  playing.value = true
  const list = shown.value.map(m => m.content)
  let i = 0
  const next = () => {
    if (!playing.value || i >= list.length) { playing.value = false; return }
    const u = new SpeechSynthesisUtterance(list[i++])
    u.lang = meta.value.ttsLang || 'en-US'
    u.rate = store.ttsRate
    u.onend = next
    window.speechSynthesis.speak(u)
  }
  window.speechSynthesis.cancel()
  next()
}

function resume() {
  store.lang = meta.value.lang || store.lang
  store.scene = meta.value.scene || store.scene
  store.currentSessionId = id
  go('chat')
}

/**
 * 一次拿全：元信息 + 消息 + 逐轮评分 + 总结。
 * 把「第 N 轮」标到用户那句上，字幕才对得上号。
 */
onMounted(async () => {
  if (!id) { tip.value = '没有选中的对话'; return }
  try {
    const d = await api.sessionDetail(id)
    meta.value = d.meta
    summary.value = d.summary || {}
    const scores = d.scores || []
    let round = 0
    rows.value = (d.messages || []).map((m) => {
      if (m.role === 'user') {
        round++
        return { ...m, round, score: scores[round - 1] || null }
      }
      return { ...m }
    })
    if (showTrans.value) translate()
  } catch (e) {
    tip.value = e.message
  }
})
</script>

<style scoped>
.detail { max-width: 860px; margin: 0 auto; }

/* ---------- 顶部工具带 ---------- */
.bar { display: flex; align-items: center; gap: 14px; flex-wrap: wrap; }
.back { border: none; background: none; color: var(--muted); font-size: 12px; padding: 0; }
.back:hover { color: var(--ink); }
.title { display: flex; flex-direction: column; line-height: 1.3; }
.title b { font-size: 15px; }
.title span { font-size: 11px; color: var(--muted); }
.ops { margin-left: auto; display: flex; gap: 6px; }
.ghost {
  border: 1px solid var(--line); background: #fff; color: var(--ink-2);
  border-radius: 10px; padding: 6px 12px; font-size: 11px;
}
.ghost.on { border-color: var(--brand); color: var(--brand-deep); background: var(--brand-soft); }

/* ---------- 翻译条 ---------- */
.trans-bar {
  display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap;
  margin: 14px 0 6px; padding: 10px 14px;
  background: #fff; border: 1px solid var(--line); border-radius: 14px;
}
.trans-right { display: flex; align-items: center; gap: 8px; }
.t-label { font-size: 11px; color: var(--muted); }
select {
  border: 1px solid var(--line); border-radius: 9px; padding: 5px 10px;
  font-size: 11px; color: var(--ink-2); background: #fff;
}
.mini-btn {
  border: 1px solid #bfe6d8; background: var(--brand-soft); color: var(--brand-deep);
  border-radius: 9px; padding: 5px 12px; font-size: 11px;
}
.mini-btn:disabled { opacity: .45; cursor: not-allowed; }

/* 开关 */
.switch { display: inline-flex; align-items: center; gap: 8px; cursor: pointer; }
.switch input { display: none; }
.switch .track {
  width: 38px; height: 22px; border-radius: 999px; background: #dbe7e2; position: relative; transition: .2s;
}
.switch .knob {
  position: absolute; width: 16px; height: 16px; left: 3px; top: 3px;
  background: #fff; border-radius: 50%; transition: .2s; box-shadow: 0 1px 3px rgba(0, 0, 0, .2);
}
.switch input:checked + .track,
.switch .track.on { background: var(--brand); }
.switch input:checked + .track .knob,
.switch .track.on .knob { transform: translateX(16px); }
.switch-text { font-size: 12px; color: var(--ink-2); }

.note { margin: 6px 2px 0; font-size: 11px; color: var(--muted); }
.tip { color: var(--warn); font-size: 12px; margin: 6px 2px 0; }

/* ---------- 评分总结 ---------- */
.summary {
  display: grid; grid-template-columns: 200px 1fr 190px; gap: 20px; align-items: center;
  background: linear-gradient(120deg, #ffffff, #f6fbf9);
  border: 1px solid var(--line); border-radius: 18px;
  padding: 18px 20px; margin: 12px 0 14px;
}
.sm-score { display: flex; align-items: center; gap: 12px; }
.big-ring {
  width: 62px; height: 62px; border-radius: 50%; flex: none;
  display: grid; place-items: center;
  background: conic-gradient(var(--brand) var(--p), #e6efeb 0);
  position: relative;
}
.big-ring::before { content: ''; position: absolute; inset: 5px; background: #fff; border-radius: 50%; }
.big-ring span { position: relative; font-size: 20px; font-weight: 700; color: var(--brand-deep); }
.sm-score-text { display: flex; flex-direction: column; line-height: 1.35; }
.sm-score-text b { font-size: 13px; }
.sm-score-text span { font-size: 11px; color: var(--muted); }

.dims { display: flex; flex-direction: column; gap: 9px; }
.dim { display: flex; align-items: center; gap: 10px; font-size: 11px; color: var(--ink-2); }
.d-name { width: 40px; }
.d-track { flex: 1; height: 7px; background: #eaf2ee; border-radius: 6px; overflow: hidden; }
.d-fill { display: block; height: 100%; border-radius: 6px; background: linear-gradient(90deg, #4dd4b0, #0e9f78); }
.dim b { width: 20px; text-align: right; color: var(--ink); }

.sm-side { display: flex; flex-wrap: wrap; gap: 5px; align-content: flex-start; }
.advice { width: 100%; margin: 4px 0 0; font-size: 11px; line-height: 1.65; color: var(--muted); }

/* ---------- 气泡流 ---------- */
.bubbles { max-height: 56vh; overflow-y: auto; padding: 6px 4px 4px 0; }

.row { display: flex; gap: 10px; margin-bottom: 14px; }
.row.user { flex-direction: row-reverse; }

.avatar {
  flex: none; width: 32px; height: 32px; border-radius: 11px;
  display: grid; place-items: center; font-size: 12px; font-weight: 700;
  background: #eef3f1; color: var(--ink-2);
}
.row.user .avatar { background: linear-gradient(140deg, #22c9a6, #0b7a5c); color: #fff; }

.bubble-wrap { max-width: 78%; display: flex; flex-direction: column; }
.row.user .bubble-wrap { align-items: flex-end; }

.b-head { display: flex; align-items: center; gap: 7px; font-size: 10px; color: var(--muted); margin-bottom: 4px; }
.b-head .who { color: var(--ink-2); font-weight: 600; font-size: 11px; }
.ts { font-variant-numeric: tabular-nums; }
.round { color: #9aaba5; }
.pill-score { border-radius: 999px; padding: 1px 7px; font-size: 10px; }
.pill-score.good { background: #e6f7ef; color: #0f7a52; }
.pill-score.mid { background: #fdf3e2; color: #a5670d; }
.pill-score.low { background: #fdeceb; color: #b23636; }

.b-ops { display: flex; gap: 4px; opacity: 0; transition: .15s; }
.row:hover .b-ops { opacity: 1; }
.mini {
  border: 1px solid var(--line); background: #fff; color: var(--muted);
  border-radius: 7px; padding: 1px 6px; font-size: 10px; line-height: 1.5;
}

/* 气泡本体：她说的是白底描边，我说的是青绿浅底 */
.line {
  margin: 0; padding: 11px 14px; border-radius: 14px;
  background: #fff; border: 1px solid var(--line);
  font-size: 15px; line-height: 1.7; color: var(--ink);
  border-top-left-radius: 5px;
  white-space: pre-wrap; word-break: break-word;
}
.row.user .line {
  background: linear-gradient(180deg, #eafaf4, #e2f6ee);
  border-color: #cdeade;
  border-top-left-radius: 14px; border-top-right-radius: 5px;
}

/* 译文：气泡下面一行小字，前面一个小"译"标记 */
.trans {
  margin: 6px 2px 0; font-size: 12px; line-height: 1.7; color: #3f5f55;
}
.trans.muted { color: #9aaba5; font-style: italic; }
.t-mark {
  display: inline-grid; place-items: center;
  width: 15px; height: 15px; margin-right: 6px; border-radius: 5px;
  background: var(--brand-soft); color: var(--brand-deep); font-size: 9px;
  vertical-align: 1px;
}

.comment { margin: 5px 2px 0; font-size: 11px; color: var(--muted); }
.empty { color: var(--muted); font-size: 12px; text-align: center; padding: 30px; }

/* ---------- 底部 ---------- */
.foot {
  display: flex; align-items: center; justify-content: space-between;
  border-top: 1px solid var(--line); margin-top: 12px; padding-top: 14px;
  font-size: 11px; color: var(--muted);
}
.cta {
  border: none; border-radius: 11px; padding: 9px 18px; font-size: 12px; color: #fff;
  background: linear-gradient(135deg, #14b8a6, #0b7a5c);
  box-shadow: 0 8px 18px rgba(11, 122, 92, .24);
}

@media (max-width: 820px) {
  .summary { grid-template-columns: 1fr; gap: 14px; }
  .bubble-wrap { max-width: 86%; }
}
</style>