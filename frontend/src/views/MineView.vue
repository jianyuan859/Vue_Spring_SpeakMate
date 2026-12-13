<!--
  views/MineView.vue —— 「我的」页

  版式：一张白底资料卡（头像 + 称号 + 四个数据格）→ 语言分布 → 历史对话列表。
  历史卡片用"分数圆环"收尾，一眼看出哪段聊得好；点进去看双方字幕与评分总结。
-->
<template>
  <div class="mine">
    <!-- 资料卡 -->
    <section class="me-card">
      <div class="ava">{{ initial }}</div>
      <div class="me-info">
        <b>{{ store.userName }}</b>
        <span>{{ title }}</span>
      </div>
      <div class="me-actions">
        <button class="ghost" @click="go('stats')">数据看板</button>
        <button class="solid" @click="startNew">开始新对话</button>
      </div>
    </section>

    <!-- 四个数据格 -->
    <div class="kpis">
      <div class="kpi">
        <span class="k-label">对话</span>
        <b>{{ p.sessions || 0 }}<i>段</i></b>
      </div>
      <div class="kpi">
        <span class="k-label">发言</span>
        <b>{{ p.rounds || 0 }}<i>轮</i></b>
      </div>
      <div class="kpi">
        <span class="k-label">时长</span>
        <b>{{ p.minutes || 0 }}<i>分</i></b>
      </div>
      <div class="kpi accent">
        <span class="k-label">均分</span>
        <b>{{ p.avgScore || 0 }}<i>/10</i></b>
      </div>
    </div>

    <!-- 语言分布 -->
    <section v-if="langRows.length" class="langs panel">
      <div class="sec-head"><b>练过的语言</b><span>按对话数</span></div>
      <div class="lang-row" v-for="l in langRows" :key="l.name">
        <span class="lname">{{ l.name }}</span>
        <span class="track"><span class="fill" :style="{ width: l.pct + '%' }"></span></span>
        <span class="lnum">{{ l.count }}</span>
      </div>
    </section>

    <!-- 历史对话 -->
    <section class="history">
      <div class="sec-head">
        <b>历史对话</b>
        <div class="filters">
          <select v-model="filter">
            <option value="all">全部语言</option>
            <option v-for="l in store.languages" :key="l.code" :value="l.code">{{ l.cnName }}</option>
          </select>
          <button class="ghost sm" @click="load">刷新</button>
        </div>
      </div>

      <p v-if="tip" class="tip">{{ tip }}</p>

      <div v-if="!list.length" class="empty">
        还没有对话记录。去<a class="link" @click="startNew">打一通电话</a>，聊完这里就有字幕和评分了。
      </div>

      <button v-for="s in list" :key="s.id" class="hcard" @click="open(s.id)">
        <span class="lang-chip">{{ s.langName }}</span>

        <div class="hc-mid">
          <b class="last">{{ s.lastMessage || '（还没开始聊）' }}</b>
          <span class="meta">{{ s.coachName }} · {{ sceneLabel(s.scene) }} · {{ fmt(s.startedAt) }} · {{ s.rounds }} 轮</span>
        </div>

        <!-- 分数环：conic-gradient 画进度，中间写数字 -->
        <div
          class="ring"
          :class="scoreClass(s.avgScore)"
          :style="{ '--p': Math.min(100, (s.avgScore || 0) * 10) + '%' }"
        >
          <span>{{ s.avgScore || '—' }}</span>
        </div>
      </button>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import { go, store } from '../store'

const sessions = ref([])
const p = ref({})
const filter = ref('all')
const tip = ref('')

const initial = computed(() => (store.userName || 'U').slice(0, 1).toUpperCase())

/** 按平均分给个称号，比干巴巴的数字有反馈 */
const title = computed(() => {
  const s = p.value.avgScore || 0
  if (!p.value.rounds) return '还没开始，先打个招呼吧'
  if (s >= 8) return '口语很自然，像本地人聊天'
  if (s >= 7) return '表达顺畅，继续加长句子'
  if (s >= 6) return '能聊起来，细节再多一点'
  return '刚起步，多开口就熟了'
})

const list = computed(() =>
  filter.value === 'all' ? sessions.value : sessions.value.filter(s => s.lang === filter.value)
)

/** 语言分布：按会话数算百分比，画成横向条 */
const langRows = computed(() => {
  const map = p.value.byLang || {}
  const total = Object.values(map).reduce((a, b) => a + b, 0)
  return Object.entries(map).map(([name, count]) => ({
    name, count, pct: total ? Math.round(count / total * 100) : 0
  })).sort((a, b) => b.count - a.count)
})

function sceneLabel(s) {
  return { daily: '闲聊', interview: '面试', travel: '旅行', food: '约饭' }[s] || '闲聊'
}

function fmt(iso) {
  if (!iso) return ''
  const d = new Date(iso)
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function scoreClass(v) {
  if (!v) return 'none'
  return v >= 8 ? 'good' : v >= 6 ? 'mid' : 'low'
}

async function load() {
  tip.value = ''
  try {
    sessions.value = await api.listSessions(store.userName)
    p.value = await api.profile(store.userName)
  } catch (e) {
    tip.value = e.message
  }
}

function open(id) {
  store.viewingSessionId = id
  go('transcript')
}

function startNew() {
  store.currentSessionId = null
  go('chat')
}

onMounted(load)
</script>

<style scoped>
.mine { max-width: 900px; margin: 0 auto; }

/* ---------- 资料卡 ---------- */
.me-card {
  display: flex; align-items: center; gap: 16px; flex-wrap: wrap;
  background: var(--card); border: 1px solid var(--line);
  border-radius: 20px; padding: 20px 22px;
  box-shadow: var(--shadow);
  position: relative; overflow: hidden;
}
/* 右上角一块很淡的青绿光斑，避免纯白太空 */
.me-card::after {
  content: ''; position: absolute; right: -60px; top: -80px;
  width: 220px; height: 220px; border-radius: 50%;
  background: radial-gradient(circle, rgba(20, 184, 166, .14), transparent 70%);
}
.ava {
  width: 58px; height: 58px; border-radius: 18px;
  display: grid; place-items: center;
  font-size: 22px; font-weight: 700; color: #fff;
  background: linear-gradient(140deg, #22c9a6, #0b7a5c);
  box-shadow: 0 10px 22px rgba(14, 159, 120, .26);
  z-index: 1;
}
.me-info { display: flex; flex-direction: column; gap: 4px; z-index: 1; }
.me-info b { font-size: 17px; }
.me-info span { font-size: 12px; color: var(--muted); }

.me-actions { margin-left: auto; display: flex; gap: 8px; z-index: 1; }
.ghost {
  border: 1px solid var(--line); background: #fff; color: var(--ink-2);
  border-radius: 11px; padding: 8px 14px; font-size: 12px;
}
.ghost.sm { padding: 6px 12px; font-size: 11px; }
.solid {
  border: none; color: #fff; border-radius: 11px; padding: 8px 16px; font-size: 12px;
  background: linear-gradient(135deg, #14b8a6, #0b7a5c);
  box-shadow: 0 8px 18px rgba(11, 122, 92, .24);
}

/* ---------- 数据格 ---------- */
.kpis { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-top: 12px; }
.kpi {
  background: var(--card); border: 1px solid var(--line); border-radius: 16px;
  padding: 14px 16px; display: flex; flex-direction: column; gap: 2px;
}
.k-label { font-size: 11px; color: var(--muted); }
.kpi b { font-size: 24px; line-height: 1.2; letter-spacing: -.5px; }
.kpi b i { font-size: 11px; font-weight: 400; color: var(--muted); font-style: normal; margin-left: 3px; }
.kpi.accent { background: linear-gradient(180deg, #f2fbf7, #fff); border-color: #cdebdf; }
.kpi.accent b { color: var(--brand-deep); }

/* ---------- 区块通用 ---------- */
.sec-head { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 10px; }
.sec-head b { font-size: 13px; }
.sec-head span { font-size: 11px; color: var(--muted); }

.langs { padding: 16px 18px; margin-top: 16px; }
.lang-row { display: flex; align-items: center; gap: 10px; margin: 8px 0; font-size: 12px; }
.lname { width: 62px; color: var(--ink-2); }
.track { flex: 1; height: 7px; background: #eef3f1; border-radius: 6px; overflow: hidden; }
.fill { display: block; height: 100%; border-radius: 6px; background: linear-gradient(90deg, #4dd4b0, #0e9f78); }
.lnum { width: 24px; text-align: right; color: var(--muted); }

/* ---------- 历史 ---------- */
.history { margin-top: 20px; }
.filters { display: flex; gap: 8px; }
select {
  border: 1px solid var(--line); background: #fff; border-radius: 10px;
  padding: 6px 12px; font-size: 11px; color: var(--ink-2);
}
.tip { color: var(--warn); font-size: 12px; }
.empty {
  background: var(--card); border: 1px dashed #d6e4de; border-radius: 16px;
  padding: 28px; text-align: center; color: var(--muted); font-size: 13px;
}
.link { color: var(--brand); }

.hcard {
  width: 100%; display: flex; align-items: center; gap: 14px; text-align: left;
  background: var(--card); border: 1px solid var(--line); border-radius: 16px;
  padding: 14px 16px; margin-bottom: 9px; transition: .16s;
}
.hcard:hover { border-color: #b9dfd2; box-shadow: var(--shadow-lift); transform: translateY(-1px); }

/* 语言小标签：竖排色块，比纯文字更好认 */
.lang-chip {
  flex: none; width: 54px; text-align: center;
  font-size: 11px; color: var(--brand-deep);
  background: var(--brand-soft); border-radius: 10px; padding: 8px 0;
}

.hc-mid { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 3px; }
.last { font-size: 14px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.meta { font-size: 11px; color: var(--muted); }

/* 分数环 */
.ring {
  flex: none; width: 46px; height: 46px; border-radius: 50%;
  display: grid; place-items: center;
  background: conic-gradient(var(--ring-color) var(--p), #eef3f1 0);
  position: relative;
}
.ring::before {
  content: ''; position: absolute; inset: 4px; border-radius: 50%; background: #fff;
}
.ring span { position: relative; font-size: 13px; font-weight: 700; color: var(--ring-color); }
.ring.good { --ring-color: #14a06b; }
.ring.mid { --ring-color: #e08c1a; }
.ring.low { --ring-color: #dc4c4c; }
.ring.none { --ring-color: #c3d1cb; --p: 0%; }

@media (max-width: 760px) {
  .me-actions { margin-left: 0; width: 100%; }
  .me-actions button { flex: 1; }
  .kpis { grid-template-columns: repeat(2, 1fr); }
}
</style>