<!--
  views/SettingsView.vue —— 设置页

  版式：单列表单行（左标题右控件），和记录页的表格、数据页的仪表盘都不同。
  这里改的东西大多会落到 localStorage（store.savePrefs），刷新后仍然生效。
-->
<template>
  <div class="settings">
    <h2>设置</h2>
    <p class="sub">偏好存在浏览器本地，换电脑不会同步（demo 没有账号系统）</p>

    <div class="card">
      <!-- 用户名：后端用它区分会话归属 -->
      <div class="row">
        <div class="left">
          <b>用户名</b>
          <span>会话按用户名归属，「我的」里只显示这个名字下的对话</span>
        </div>
        <div class="right">
          <input v-model.trim="userName" maxlength="32" @change="applyUser" />
        </div>
      </div>

      <!-- 默认语种 -->
      <div class="row">
        <div class="left">
          <b>默认语种</b>
          <span>首页打开时默认选中的语言</span>
        </div>
        <div class="right">
          <select v-model="lang" @change="apply">
            <option v-for="l in store.languages" :key="l.code" :value="l.code">
              {{ l.cnName }} · {{ l.nativeName }}
            </option>
          </select>
        </div>
      </div>

      <!-- 默认场景 -->
      <div class="row">
        <div class="left">
          <b>默认场景</b>
          <span>日常闲聊 / 面试练习 / 旅行场景</span>
        </div>
        <div class="right">
          <select v-model="scene" @change="apply">
            <option value="daily">日常闲聊</option>
            <option value="interview">面试练习</option>
            <option value="travel">旅行场景</option>
            <option value="food">约饭聊天</option>
          </select>
        </div>
      </div>

      <!-- 朗读语速 -->
      <div class="row">
        <div class="left">
          <b>朗读语速</b>
          <span>当前 {{ store.ttsRate.toFixed(2) }} 倍速，练听力可以调慢</span>
        </div>
        <div class="right">
          <input type="range" min="0.6" max="1.3" step="0.05" v-model.number="rate" @input="apply" />
        </div>
      </div>

      <!-- 自动朗读 -->
      <div class="row">
        <div class="left">
          <b>自动朗读回复</b>
          <span>通话时她每句都会读出来；关掉后只显示文字</span>
        </div>
        <div class="right">
          <label class="switch">
            <input type="checkbox" v-model="autoSpeak" @change="apply" />
            <span class="slider"></span>
          </label>
        </div>
      </div>

      <!-- 试听：验证语种标签是否生效 -->
      <div class="row">
        <div class="left">
          <b>试听当前语种</b>
          <span>用 {{ currentLang.ttsLang }} 读一句测试语音</span>
        </div>
        <div class="right">
          <button class="ghost" @click="test">▶ 试听</button>
        </div>
      </div>
    </div>

    <!-- 回复引擎：默认是本地模拟，想让它像真人就填 Key 切到在线模型 -->
    <div class="card">
      <div class="row">
        <div class="left">
          <b>回复引擎</b>
          <span>{{ llm.note || '正在读取…' }}</span>
        </div>
        <div class="right">
          <select v-model="mode" @change="saveLlm">
            <option value="mock">本地模拟（离线可跑）</option>
            <option value="api">在线大模型（像朋友）</option>
          </select>
        </div>
      </div>

      <div class="row">
        <div class="left">
          <b>接口地址</b>
          <span>OpenAI 兼容的 base URL，例如智谱 / DeepSeek / 硅基流动</span>
        </div>
        <div class="right">
          <input v-model.trim="baseUrl" @change="saveLlm" placeholder="https://api.deepseek.com/v1" />
        </div>
      </div>

      <div class="row">
        <div class="left">
          <b>API Key</b>
          <span>{{ llm.hasKey ? '已保存（尾号 ' + llm.keyTail + '），留空表示不修改' : '没填就一直是本地模拟' }}</span>
        </div>
        <div class="right">
          <input v-model.trim="apiKey" type="password" @change="saveLlm" placeholder="sk-..." />
        </div>
      </div>

      <div class="row">
        <div class="left">
          <b>模型名</b>
          <span>便宜好用的：glm-4-flash / deepseek-chat / Qwen2.5-7B-Instruct</span>
        </div>
        <div class="right">
          <input v-model.trim="model" @change="saveLlm" placeholder="glm-4-flash" />
        </div>
      </div>

      <div class="row">
        <div class="left">
          <b>测试连接</b>
          <span>发一句 ping 验证 Key、地址、模型名是否都能用</span>
        </div>
        <div class="right">
          <button class="ghost" @click="testLlm">测试</button>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="row">
        <div class="left">
          <b>数据管理</b>
          <span>删除当前用户名下的全部会话（消息与评分一起删，不可恢复）</span>
        </div>
        <div class="right">
          <button class="danger" @click="clearAll">清空我的会话</button>
        </div>
      </div>
    </div>

    <p v-if="tip" class="tip">{{ tip }}</p>

    <div class="about">
      <b>语伴AI</b>
      <span>Spring Boot 3 + Vue 3 + H2 · 语种由后端 Language 枚举统一下发 · 语音走浏览器原生 Web Speech API</span>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import { langByCode, savePrefs, store } from '../store'
import { speak } from '../speech'

const userName = ref(store.userName)
const lang = ref(store.lang)
const scene = ref(store.scene)
const rate = ref(store.ttsRate)
const autoSpeak = ref(store.autoSpeak)
const tip = ref('')
const llm = ref({})
const mode = ref('mock')
const baseUrl = ref('')
const apiKey = ref('')
const model = ref('')

async function loadLlm() {
  try {
    llm.value = await api.llmStatus()
    store.llm = llm.value
    mode.value = llm.value.mode || 'mock'
    baseUrl.value = llm.value.baseUrl || ''
    model.value = llm.value.model || ''
    apiKey.value = ''
  } catch { }
}

async function saveLlm() {
  try {
    const body = { mode: mode.value, baseUrl: baseUrl.value, model: model.value }
    if (apiKey.value) body.apiKey = apiKey.value
    llm.value = await api.llmSave(body)
    store.llm = llm.value
    apiKey.value = ''
    tip.value = '回复引擎设置已保存'
    setTimeout(() => { if (tip.value === '回复引擎设置已保存') tip.value = '' }, 1500)
  } catch (e) {
    tip.value = e.message
  }
}

async function testLlm() {
  try {
    const r = await api.llmTest()
    tip.value = r.message
  } catch (e) {
    tip.value = e.message
  }
}

onMounted(loadLlm)

const currentLang = computed(() => langByCode(lang.value))

/** 把界面上的值写回全局 store 并落本地 */
function apply() {
  store.lang = lang.value
  store.scene = scene.value
  store.ttsRate = rate.value
  store.autoSpeak = autoSpeak.value
  savePrefs()
  tip.value = '已保存'
  setTimeout(() => { if (tip.value === '已保存') tip.value = '' }, 1200)
}

function applyUser() {
  if (!userName.value) return
  store.userName = userName.value
  savePrefs()
  tip.value = '用户名已更新，记录页会按新用户名筛选'
}

function test() {
  try {
    speak({
      en: 'Hello, this is your language partner.',
      ja: 'こんにちは、これが今の語種の声です。',
      ko: '안녕하세요, 지금 언어의 목소리입니다.',
      fr: 'Bonjour, ceci est la voix de la langue choisie.',
      de: 'Hallo, das ist die Stimme der gewählten Sprache.',
      es: 'Hola, esta es la voz del idioma elegido.',
      zh: '你好，这是当前语种的朗读声音。'
    }[lang.value] || 'Hello!', currentLang.value.ttsLang, rate.value)
  } catch (e) {
    tip.value = e.message
  }
}

async function clearAll() {
  if (!confirm('确定清空当前用户名下的全部会话？消息与评分会一起删除。')) return
  try {
    const list = await api.listSessions(store.userName)
    for (const s of list) await api.deleteSession(s.id)
    tip.value = `已删除 ${list.length} 个会话`
  } catch (e) {
    tip.value = e.message
  }
}
</script>

<style scoped>
.settings { max-width: 760px; margin: 0 auto; }
h2 { font-size: 20px; margin: 0 0 4px; }
.sub { font-size: 12px; color: var(--muted); margin: 0 0 16px; }

.card { background: #fff; border: 1px solid var(--line); border-radius: 16px; padding: 4px 18px; margin-bottom: 12px; }
.row {
  display: flex; align-items: center; justify-content: space-between; gap: 18px;
  padding: 14px 0; border-bottom: 1px solid #f1f5f9;
}
.row:last-child { border-bottom: none; }
.left { display: flex; flex-direction: column; gap: 3px; }
.left b { font-size: 13px; }
.left span { font-size: 11px; color: var(--muted); line-height: 1.5; }
.right { flex-shrink: 0; }

input[type="text"], input:not([type]), select {
  border: 1px solid var(--line); border-radius: 10px; padding: 7px 10px;
  font-size: 12px; color: #334155; background: #fff; outline: none; min-width: 180px;
}
input:focus, select:focus { border-color: var(--brand); }
input[type="range"] { width: 180px; accent-color: var(--brand); }

/* 窄屏：说明文字和控件上下排，避免文字被右侧控件挤成两行 */
@media (max-width: 680px) {
  .row { flex-direction: column; align-items: stretch; gap: 10px; }
  .right { width: 100%; }
  .right input, .right select { width: 100%; min-width: 0; }
  input[type="range"] { width: 100%; }
}

.ghost {
  border: 1px solid var(--line); background: #fff; color: #334155;
  border-radius: 10px; padding: 7px 14px; font-size: 12px; cursor: pointer;
}
.danger {
  border: 1px solid #fecaca; background: #fef2f2; color: #dc2626;
  border-radius: 10px; padding: 7px 14px; font-size: 12px; cursor: pointer;
}

/* 开关：一个 checkbox + 两个伪元素滑块 */
.switch { position: relative; display: inline-block; width: 42px; height: 24px; }
.switch input { opacity: 0; width: 0; height: 0; }
.slider {
  position: absolute; inset: 0; background: #cbd5e1; border-radius: 999px;
  transition: .2s; cursor: pointer;
}
.slider::before {
  content: ''; position: absolute; width: 18px; height: 18px; left: 3px; top: 3px;
  background: #fff; border-radius: 50%; transition: .2s;
}
.switch input:checked + .slider { background: var(--brand); }
.switch input:checked + .slider::before { transform: translateX(18px); }

.tip { font-size: 12px; color: var(--brand); margin: 4px 0 0; }
.about {
  margin-top: 18px; padding: 14px 16px; border-radius: 14px;
  background: var(--brand-soft); display: flex; flex-direction: column; gap: 4px;
}
.about b { font-size: 13px; color: var(--brand); }
.about span { font-size: 11px; color: #475569; line-height: 1.6; }
</style>
