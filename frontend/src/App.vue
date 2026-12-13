<!--
  App.vue —— 应用外壳（品牌栏 + 导航 + 页面容器）

  不用 vue-router，靠 store.view + 动态组件切换：
    home | chat | mine | transcript | stats | settings
  transcript 从「我的」里点进去，不占导航位。

  导航做了两套：桌面在顶部（分段胶囊），手机上沉到底部（拇指够得着）。
-->
<template>
  <div class="app">
    <header class="topbar">
      <button class="brand" @click="go('home')">
        <LogoMark :size="38" />
        <span class="brand-text">
          <b>语伴AI</b>
          <i>打电话式口语陪练</i>
        </span>
      </button>

      <nav class="tabs">
        <button
          v-for="t in tabs"
          :key="t.key"
          :class="['tab', { on: isOn(t.key) }]"
          @click="go(t.key)"
        >{{ t.label }}</button>
      </nav>

      <button class="engine" :class="{ live: store.llm?.realEnabled }" @click="go('settings')">
        <span class="dot"></span>
        <span class="engine-text">{{ store.llm?.realEnabled ? '在线模型' : (healthOk ? '本地模拟' : '连接中') }}</span>
      </button>
    </header>

    <main class="stage">
      <component :is="current" :key="store.view" />
    </main>

    <footer class="foot">
      语伴AI · 通话式多语种陪练 · 字幕与评分都存在本地数据库
    </footer>

    <!-- 手机端底部导航 -->
    <nav class="tabbar">
      <button
        v-for="t in tabs"
        :key="t.key"
        :class="['tab', { on: isOn(t.key) }]"
        @click="go(t.key)"
      >
        <span class="tab-ico">{{ t.icon }}</span>
        <span>{{ t.label }}</span>
      </button>
    </nav>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import LogoMark from './components/LogoMark.vue'
import { api } from './api'
import { go, store } from './store'

import HomeView from './views/HomeView.vue'
import ChatView from './views/ChatView.vue'
import MineView from './views/MineView.vue'
import TranscriptView from './views/TranscriptView.vue'
import StatsView from './views/StatsView.vue'
import SettingsView from './views/SettingsView.vue'

const healthOk = ref(false)

const tabs = [
  { key: 'home', label: '首页', icon: '◎' },
  { key: 'chat', label: '陪练', icon: '◍' },
  { key: 'mine', label: '我的', icon: '☰' },
  { key: 'settings', label: '设置', icon: '⚙' }
]

const views = {
  home: HomeView,
  chat: ChatView,
  mine: MineView,
  records: MineView,
  transcript: TranscriptView,
  stats: StatsView,
  settings: SettingsView
}

const current = computed(() => views[store.view] || HomeView)

/** 详情页算在「我的」这一栏里，导航高亮跟着走 */
function isOn(key) {
  if (key === 'mine') return store.view === 'mine' || store.view === 'transcript' || store.view === 'stats'
  return store.view === key
}

onMounted(async () => {
  try {
    store.health = await api.health()
    healthOk.value = store.health.status === 'UP'
  } catch {
    healthOk.value = false
  }
  try {
    store.languages = await api.languages()
  } catch {
    store.languages = []
  }
  try {
    store.llm = await api.llmStatus()
  } catch {
    store.llm = null
  }
})
</script>

<style scoped>
.app { min-height: 100vh; display: flex; flex-direction: column; }

/* ---------- 顶部品牌栏 ---------- */
.topbar {
  position: sticky; top: 0; z-index: 20;
  display: flex; align-items: center; gap: 20px;
  padding: 12px 28px;
  background: rgba(255, 255, 255, .82);
  backdrop-filter: saturate(180%) blur(14px);
  border-bottom: 1px solid var(--line);
}

.brand {
  display: flex; align-items: center; gap: 10px;
  border: none; background: none; padding: 0;
}
.brand-text { display: flex; flex-direction: column; line-height: 1.25; text-align: left; }
.brand-text b { font-size: 16px; letter-spacing: -.2px; }
.brand-text i { font-size: 11px; color: var(--muted); font-style: normal; }

/* 分段胶囊：选中项是白底浮起，不是整块变色 */
.tabs {
  display: flex; gap: 2px; padding: 3px;
  background: #eef3f1; border-radius: 999px;
}
.tab {
  border: none; background: transparent; color: var(--muted);
  padding: 6px 16px; border-radius: 999px; font-size: 13px;
  transition: .16s;
}
.tab:hover { color: var(--ink); }
.tab.on { background: #fff; color: var(--brand-deep); font-weight: 600; box-shadow: 0 1px 3px rgba(12, 31, 26, .1); }

.engine {
  margin-left: auto; display: flex; align-items: center; gap: 6px;
  border: 1px solid var(--line); background: #fff;
  padding: 5px 12px; border-radius: 999px;
  font-size: 11px; color: var(--muted);
}
.engine .dot { width: 7px; height: 7px; border-radius: 50%; background: #c3d1cb; }
.engine.live { color: var(--brand-deep); border-color: #bfe6d8; background: var(--brand-soft); }
.engine.live .dot { background: var(--ok); box-shadow: 0 0 0 3px rgba(20, 160, 107, .16); }

.stage { flex: 1; padding: 26px 28px 12px; }
.foot { text-align: center; color: #9aaba5; font-size: 11px; padding: 16px 0 22px; }

/* ---------- 手机端底部导航 ---------- */
.tabbar { display: none; }

@media (max-width: 760px) {
  .topbar { padding: 10px 14px; }
  .tabs { display: none; }
  .brand-text i { display: none; }
  .engine { padding: 4px 10px; }
  .engine-text { display: none; }
  .stage { padding: 16px 14px 84px; }
  .foot { display: none; }

  .tabbar {
    display: flex; position: fixed; left: 0; right: 0; bottom: 0; z-index: 30;
    background: rgba(255, 255, 255, .94);
    backdrop-filter: saturate(180%) blur(14px);
    border-top: 1px solid var(--line);
    padding: 6px 8px calc(6px + env(safe-area-inset-bottom));
  }
  .tabbar .tab {
    flex: 1; display: flex; flex-direction: column; align-items: center; gap: 2px;
    font-size: 10px; padding: 5px 0; border-radius: 12px;
  }
  .tabbar .tab.on { background: transparent; box-shadow: none; color: var(--brand); }
  .tab-ico { font-size: 15px; line-height: 1; }
}
</style>