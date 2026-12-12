<!--
  views/HomeView.vue —— 首页：选语言、选场景、拨过去

  版式：左边一大块"选择区"（语言网格 + 场景卡片），右边一张常驻的"开始通话"卡。
  和「我的」的纵向资料流、详情页的聊天气泡流都不一样。
-->
<template>
  <div class="home">
    <section class="hero">
      <span class="eyebrow">HELLO · {{ store.userName }}</span>
      <h1>今天，想和谁说说话？</h1>
      <p>7 种语言、4 个场景。选好之后拨过去，她先开口，你说一句她接一句。</p>
    </section>

    <div class="layout">
      <!-- 左：选择区 -->
      <section class="picker">
        <div class="block-head">
          <b>选一种语言</b>
          <span>{{ store.languages.length }} 种可用</span>
        </div>

        <div class="lang-grid">
          <button
            v-for="l in store.languages"
            :key="l.code"
            :class="['lang', { on: store.lang === l.code }]"
            @click="pickLang(l.code)"
          >
            <span class="flag">{{ flag(l.code) }}</span>
            <span class="names">
              <b>{{ l.cnName }}</b>
              <i>{{ l.nativeName }}</i>
            </span>
            <span class="coach">和 {{ l.coachName }}</span>
            <span class="check">✓</span>
          </button>

          <div v-if="!store.languages.length" class="empty">正在读取语种清单…</div>
        </div>

        <div class="block-head">
          <b>选一个场景</b>
          <span>决定她开场说什么</span>
        </div>

        <div class="scene-grid">
          <button
            v-for="s in scenes"
            :key="s.key"
            :class="['scene', { on: store.scene === s.key }]"
            @click="pickScene(s.key)"
          >
            <span class="ico">{{ s.emoji }}</span>
            <b>{{ s.label }}</b>
            <i>{{ s.desc }}</i>
          </button>
        </div>
      </section>

      <!-- 右：开始通话 -->
      <aside class="start">
        <div class="start-card">
          <span class="mini-label">准备拨通</span>

          <div class="who">
            <div class="avatar">{{ coach.slice(0, 1) }}</div>
            <div class="who-text">
              <b>{{ coach }}</b>
              <span>{{ currentLang.cnName }} · {{ sceneLabel }}</span>
            </div>
          </div>

          <button class="cta" :disabled="!store.languages.length" @click="startChat">
            拨通 {{ coach }} 的电话
          </button>

          <p class="note">进入后点「开始通话」：她先说，你接话，一轮接一轮。字幕不在这刷屏，全部存进「我的」。</p>

          <ul class="points">
            <li><span>①</span>戴耳机，说话别等提示音</li>
            <li><span>②</span>一句说完停一下，她会自己接</li>
            <li><span>③</span>聊完在「我的」看字幕和评分</li>
          </ul>
        </div>
      </aside>
    </div>

    <!-- 最近的会话 -->
    <section v-if="recent.length" class="recent">
      <div class="recent-head">
        <b>接着上次聊</b>
        <button class="link" @click="go('mine')">全部记录 →</button>
      </div>
      <div class="recent-grid">
        <button v-for="r in recent" :key="r.id" class="rcard" @click="openTranscript(r.id)">
          <span class="r-top">
            <span class="tag brand">{{ r.langName }}</span>
            <span class="r-score" :class="scoreClass(r.avgScore)">{{ r.avgScore || '—' }}<i>分</i></span>
          </span>
          <b class="r-last">{{ r.lastMessage || '（还没开始聊）' }}</b>
          <span class="r-meta">{{ fmt(r.startedAt) }} · {{ r.rounds }} 轮 · {{ r.minutes }} 分钟</span>
        </button>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import { go, langByCode, savePrefs, store } from '../store'

const scenes = [
  { key: 'daily', label: '日常闲聊', desc: '聊聊今天过得怎么样', emoji: '☕' },
  { key: 'interview', label: '面试练习', desc: '自我介绍与追问', emoji: '💼' },
  { key: 'travel', label: '旅行场景', desc: '问路、点单、订房', emoji: '✈️' },
  { key: 'food', label: '约饭聊天', desc: '聊吃的、约时间', emoji: '🍜' }
]

const FLAG = { en: '🇬🇧', ja: '🇯🇵', ko: '🇰🇷', fr: '🇫🇷', de: '🇩🇪', es: '🇪🇸', zh: '🇨🇳' }

const recent = ref([])

const currentLang = computed(() => langByCode(store.lang))
const coach = computed(() => currentLang.value.coachName)
const sceneLabel = computed(() => scenes.find(s => s.key === store.scene)?.label || '日常闲聊')

function flag(code) {
  return FLAG[code] || '🌐'
}

function pickLang(code) {
  store.lang = code
  savePrefs()
}

function pickScene(key) {
  store.scene = key
  savePrefs()
}

/** 新建会话后直接进陪练页；会话 id 通过 store 传过去 */
function startChat() {
  store.currentSessionId = null
  go('chat')
}

function openTranscript(id) {
  store.viewingSessionId = id
  go('transcript')
}

function scoreClass(v) {
  if (!v) return 'none'
  return v >= 8 ? 'good' : v >= 6 ? 'mid' : 'low'
}

function fmt(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const p = (n) => String(n).padStart(2, '0')
  return `${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

onMounted(async () => {
  if (!store.languages.length) {
    try { store.languages = await api.languages() } catch { }
  }
  try {
    const all = await api.listSessions(store.userName)
    recent.value = all.slice(0, 3)
  } catch {
    recent.value = []
  }
})
</script>

<style scoped>
.home { max-width: 1060px; margin: 0 auto; }

/* ---------- 抬头 ---------- */
.hero { padding: 6px 0 20px; }
.eyebrow {
  display: inline-block; margin-bottom: 8px;
  font-size: 10px; letter-spacing: 1.6px; color: var(--brand);
  background: var(--brand-soft); padding: 3px 10px; border-radius: 999px;
}
.hero h1 { margin: 0; font-size: 30px; letter-spacing: -.6px; line-height: 1.3; }
.hero p { margin: 8px 0 0; font-size: 13px; color: var(--muted); }

/* ---------- 双栏 ---------- */
.layout { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 18px; align-items: start; }

.block-head {
  display: flex; align-items: baseline; justify-content: space-between;
  margin: 4px 0 10px;
}
.block-head b { font-size: 13px; }
.block-head span { font-size: 11px; color: var(--muted); }

/* 语言卡：网格排，选中左上加一圈青绿描边 */
.lang-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.lang {
  position: relative; display: flex; align-items: center; gap: 12px;
  padding: 13px 14px; border-radius: 14px; text-align: left;
  background: var(--card); border: 1.5px solid var(--line);
  transition: .16s;
}
.lang:hover { border-color: #b9dfd2; transform: translateY(-1px); box-shadow: var(--shadow); }
.lang.on { border-color: var(--brand); background: linear-gradient(180deg, #f2fbf7, #fff); }
.flag { font-size: 22px; line-height: 1; }
.names { display: flex; flex-direction: column; line-height: 1.3; }
.names b { font-size: 14px; }
.names i { font-size: 11px; color: var(--muted); font-style: normal; }
.coach { margin-left: auto; font-size: 11px; color: #9aaba5; }
.check {
  position: absolute; top: -7px; right: -7px; width: 20px; height: 20px;
  border-radius: 50%; background: var(--brand); color: #fff;
  font-size: 11px; display: none; place-items: center;
}
.lang.on .check { display: grid; }

.empty { grid-column: 1 / -1; color: var(--muted); font-size: 13px; text-align: center; padding: 22px; }

/* 场景卡：2x2，图标在左、说明在下 */
.scene-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.scene {
  display: grid; grid-template-columns: 34px 1fr; grid-template-rows: auto auto;
  column-gap: 10px; align-items: center; text-align: left;
  padding: 12px 14px; border-radius: 14px;
  background: var(--card-2); border: 1.5px solid var(--line);
  transition: .16s;
}
.scene:hover { border-color: #cfe3da; }
.scene.on { border-color: var(--brand); background: var(--brand-soft); }
.scene .ico { grid-row: span 2; font-size: 20px; }
.scene b { font-size: 13px; }
.scene i { font-size: 11px; color: var(--muted); font-style: normal; }

/* ---------- 右侧开始卡 ---------- */
.start { position: sticky; top: 86px; }
.start-card {
  background: linear-gradient(180deg, #ffffff 0%, #f7fbf9 100%);
  border: 1px solid var(--line); border-radius: 20px;
  padding: 20px; box-shadow: var(--shadow);
}
.mini-label { font-size: 10px; letter-spacing: 1.4px; color: var(--muted); }
.who { display: flex; align-items: center; gap: 12px; margin: 14px 0 18px; }
.avatar {
  width: 50px; height: 50px; border-radius: 16px;
  display: grid; place-items: center; font-size: 20px; font-weight: 700; color: #fff;
  background: linear-gradient(140deg, #22c9a6, #0b7a5c);
  box-shadow: 0 8px 18px rgba(14, 159, 120, .28);
}
.who-text { display: flex; flex-direction: column; line-height: 1.35; }
.who-text b { font-size: 15px; }
.who-text span { font-size: 11px; color: var(--muted); }

.cta {
  width: 100%; border: none; color: #fff; font-size: 14px; font-weight: 600;
  padding: 14px 18px; border-radius: 14px;
  background: linear-gradient(135deg, #14b8a6, #0b7a5c);
  box-shadow: 0 12px 26px rgba(11, 122, 92, .28);
  transition: .16s;
}
.cta:hover { transform: translateY(-1px); box-shadow: 0 16px 30px rgba(11, 122, 92, .32); }
.cta:disabled { opacity: .5; cursor: not-allowed; box-shadow: none; transform: none; }

.note { margin: 12px 0 0; font-size: 11px; color: var(--muted); line-height: 1.7; }

.points { list-style: none; margin: 16px 0 0; padding: 14px 0 0; border-top: 1px dashed var(--line); }
.points li { display: flex; gap: 8px; font-size: 11px; color: var(--ink-2); margin: 7px 0; }
.points li span { color: var(--brand); font-weight: 700; }

/* ---------- 最近 ---------- */
.recent { margin-top: 26px; }
.recent-head { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 10px; }
.recent-head b { font-size: 13px; }
.link { border: none; background: none; color: var(--brand); font-size: 12px; padding: 0; }
.recent-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; }
.rcard {
  display: flex; flex-direction: column; gap: 8px; text-align: left;
  padding: 14px; border-radius: 16px;
  background: var(--card); border: 1px solid var(--line);
  transition: .16s;
}
.rcard:hover { border-color: #b9dfd2; box-shadow: var(--shadow); transform: translateY(-1px); }
.r-top { display: flex; align-items: center; justify-content: space-between; }
.r-score { font-size: 16px; font-weight: 700; }
.r-score i { font-size: 10px; font-weight: 400; color: var(--muted); margin-left: 1px; }
.r-score.good { color: var(--ok); }
.r-score.mid { color: var(--warn); }
.r-score.low { color: var(--bad); }
.r-score.none { color: #c3d1cb; }
.r-last { font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.r-meta { font-size: 10px; color: var(--muted); }

@media (max-width: 900px) {
  .layout { grid-template-columns: 1fr; }
  .start { position: static; }
  .recent-grid { grid-template-columns: 1fr; }
}
</style>