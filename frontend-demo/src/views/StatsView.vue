<!--
  views/StatsView.vue —— 数据页

  版式：仪表盘（顶部四个大数字卡 + 下面两列图表）。
  数据全部来自 /api/sessions 的列表，在前端聚合，不需要额外接口。
-->
<template>
  <div class="stats">
    <div class="head">
      <h2>学习数据</h2>
      <p class="sub">统计口径：当前用户名下的全部会话（用户名可在设置里改）</p>
    </div>

    <!-- 四个大数字 -->
    <div class="cards">
      <div class="card">
        <span class="label">会话数</span>
        <b class="num">{{ total.sessions }}</b>
        <i>累计 {{ total.messages }} 条消息</i>
      </div>
      <div class="card">
        <span class="label">陪练轮数</span>
        <b class="num">{{ total.rounds }}</b>
        <i>每一轮都有三项评分</i>
      </div>
      <div class="card accent">
        <span class="label">平均分</span>
        <b class="num">{{ total.avg }}</b>
        <i>满分 10 分</i>
      </div>
      <div class="card">
        <span class="label">最活跃语种</span>
        <b class="num small">{{ topLang }}</b>
        <i>{{ topLangCount }} 个会话</i>
      </div>
    </div>

    <div class="cols">
      <!-- 左：各语种会话数 -->
      <section class="box">
        <h3>各语种练习分布</h3>
        <div v-if="byLang.length" class="lang-bars">
          <div v-for="l in byLang" :key="l.code" class="lang-row">
            <span class="lang-name">{{ l.name }}</span>
            <div class="track">
              <div class="fill" :style="{ width: l.pct + '%' }"></div>
            </div>
            <span class="lang-val">{{ l.count }}</span>
          </div>
        </div>
        <p v-else class="empty">还没有数据，先去练一轮。</p>
      </section>

      <!-- 右：每个会话的平均分 -->
      <section class="box">
        <h3>各会话平均分</h3>
        <div v-if="list.length" class="sess-bars">
          <div v-for="s in list.slice(0, 12)" :key="s.id" class="sess-col" :title="`#${s.id} ${s.langName} ${s.avgScore} 分`">
            <div class="sess-fill" :style="{ height: Math.max(4, s.avgScore * 10) + '%' }"></div>
            <span>#{{ s.id }}</span>
          </div>
        </div>
        <p v-else class="empty">还没有数据。</p>
        <p class="hint">柱子高度 = 该会话平均分（0~10）。点记录页可以看具体每一轮。</p>
      </section>
    </div>

    <!-- 底部：最需要练的说法 -->
    <section class="box tips">
      <h3>怎么把分数练上去</h3>
      <ul>
        <li><b>语法</b>：一句只放一个主谓结构，长句拆开说。</li>
        <li><b>流利度</b>：先求说完再求说对，卡住就用 "well / anyway" 过渡。</li>
        <li><b>词汇</b>：每轮故意用一个新词，比背单词表有用。</li>
        <li><b>复盘</b>：去记录页点「看字幕」，把教练改过的句子抄下来，下次照着说。</li>
      </ul>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import { store } from '../store'

const list = ref([])

const total = computed(() => {
  const sessions = list.value.length
  const messages = list.value.reduce((a, s) => a + s.messageCount, 0)
  const rounds = list.value.reduce((a, s) => a + s.rounds, 0)
  const scored = list.value.filter(s => s.avgScore > 0)
  const avg = scored.length ? Math.round(scored.reduce((a, s) => a + s.avgScore, 0) / scored.length * 10) / 10 : 0
  return { sessions, messages, rounds, avg }
})

/** 按语种聚合，再算百分比宽度给条形图 */
const byLang = computed(() => {
  const map = new Map()
  for (const s of list.value) {
    const cur = map.get(s.lang) || { code: s.lang, name: s.langName, count: 0 }
    cur.count++
    map.set(s.lang, cur)
  }
  const arr = [...map.values()].sort((a, b) => b.count - a.count)
  const max = Math.max(1, ...arr.map(a => a.count))
  return arr.map(a => ({ ...a, pct: Math.round(a.count / max * 100) }))
})

const topLang = computed(() => byLang.value[0]?.name || '—')
const topLangCount = computed(() => byLang.value[0]?.count || 0)

onMounted(async () => {
  try {
    list.value = await api.listSessions(store.userName)
  } catch {
    list.value = []
  }
})
</script>

<style scoped>
.stats { max-width: 980px; margin: 0 auto; }
.head h2 { font-size: 20px; margin: 0 0 4px; }
.sub { font-size: 12px; color: var(--muted); margin: 0 0 16px; }

.cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.card {
  background: #fff; border: 1px solid var(--line); border-radius: 16px;
  padding: 16px; display: flex; flex-direction: column; gap: 4px;
}
.card.accent { background: linear-gradient(135deg, #0e9f78, #0b7a5c); border: none; color: #fff; }
.card.accent .label, .card.accent i { color: rgba(255, 255, 255, .8); }
.label { font-size: 11px; color: var(--muted); }
.num { font-size: 30px; line-height: 1.1; font-variant-numeric: tabular-nums; }
.num.small { font-size: 20px; }
.card i { font-size: 11px; color: var(--muted); font-style: normal; }

.cols { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-top: 12px; }
.box { background: #fff; border: 1px solid var(--line); border-radius: 16px; padding: 16px; }
.box h3 { font-size: 13px; margin: 0 0 12px; }

.lang-bars { display: flex; flex-direction: column; gap: 9px; }
.lang-row { display: grid; grid-template-columns: 64px 1fr 28px; align-items: center; gap: 8px; font-size: 12px; }
.lang-name { color: #41564f; }
.track { height: 8px; background: #eef5f2; border-radius: 999px; overflow: hidden; }
.fill { height: 100%; background: linear-gradient(90deg, #5eead4, #0e9f78); border-radius: 999px; }
.lang-val { text-align: right; color: var(--muted); font-variant-numeric: tabular-nums; }

.sess-bars { display: flex; align-items: flex-end; gap: 5px; height: 130px; }
.sess-col { flex: 1; display: flex; flex-direction: column; justify-content: flex-end; align-items: center; gap: 4px; height: 100%; }
.sess-fill { width: 100%; background: linear-gradient(180deg, #7fe3c8, #0e9f78); border-radius: 4px 4px 2px 2px; }
.sess-col span { font-size: 9px; color: #8aa29a; }

.hint { font-size: 11px; color: var(--muted); margin: 10px 0 0; }
.empty { font-size: 12px; color: var(--muted); }

.tips { margin-top: 12px; }
.tips ul { margin: 0; padding-left: 18px; font-size: 12px; color: #41564f; line-height: 2; }

@media (max-width: 860px) { .cards { grid-template-columns: repeat(2, 1fr); } .cols { grid-template-columns: 1fr; } }
</style>
