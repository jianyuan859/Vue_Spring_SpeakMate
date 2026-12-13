// main.js —— Vue 应用入口
// createApp 创建应用实例，mount 挂到 index.html 里的 #app 节点上
import { createApp } from 'vue'
import App from './App.vue'
import './style.css'

createApp(App).mount('#app')
