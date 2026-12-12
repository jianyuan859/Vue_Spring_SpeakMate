<!--
  components/LogoMark.vue —— 品牌图形（不再用"紫色方块 + 语字"）

  一个 SVG 画出来的小图标：青绿渐变的圆角方块，里面是对话气泡 + 三条声波。
  好处：任意尺寸都清晰、跟着主题色走、不需要额外的图片请求。

  props:
    size  像素边长，默认 40
    plain true = 只要图形，不要底色方块（叠在深色背景上时用）
-->
<template>
  <svg :width="size" :height="size" viewBox="0 0 48 48" fill="none" :class="['logo-mark', { plain }]">
    <defs>
      <linearGradient :id="gid" x1="4" y1="2" x2="44" y2="46" gradientUnits="userSpaceOnUse">
        <stop offset="0" stop-color="#22c9a6" />
        <stop offset="1" stop-color="#0b7a5c" />
      </linearGradient>
    </defs>

    <!-- 底板：圆角方块 -->
    <rect v-if="!plain" x="0" y="0" width="48" height="48" rx="14" :fill="`url(#${gid})`" />

    <!-- 对话气泡 -->
    <path
      d="M13 15.5h22a4.5 4.5 0 0 1 4.5 4.5v10a4.5 4.5 0 0 1-4.5 4.5H23.5L16 40v-5.5h-3a4.5 4.5 0 0 1-4.5-4.5V20A4.5 4.5 0 0 1 13 15.5Z"
      :fill="plain ? `url(#${gid})` : '#ffffff'"
      :fill-opacity="plain ? 1 : 0.96"
    />

    <!-- 三条声波：长度不同，暗示"在说话" -->
    <rect x="17" y="21" width="2.6" height="9" rx="1.3" :fill="plain ? '#ffffff' : `url(#${gid})`" />
    <rect x="22.7" y="18.5" width="2.6" height="14" rx="1.3" :fill="plain ? '#ffffff' : `url(#${gid})`" />
    <rect x="28.4" y="22.5" width="2.6" height="6" rx="1.3" :fill="plain ? '#ffffff' : `url(#${gid})`" />
  </svg>
</template>

<script setup>
// 同一个页面里可能渲染多个 logo，渐变 id 必须唯一，否则第二个会引用到第一个的定义
const gid = 'logo-grad-' + Math.random().toString(36).slice(2, 8)

defineProps({
  size: { type: Number, default: 40 },
  plain: { type: Boolean, default: false }
})
</script>

<style scoped>
.logo-mark { display: block; flex: none; }
</style>