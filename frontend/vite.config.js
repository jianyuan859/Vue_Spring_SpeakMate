// vite.config.js —— Vite 构建配置
// defineConfig 只是给编辑器类型提示用的包装函数
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],          // 让 Vite 认识 .vue 单文件组件
  server: {
    port: 5173,
    // 代理：前端请求 /api 时转发到后端 8080
    // 好处是开发期不用处理跨域，请求路径也能与生产保持一致
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  },
  build: {
    outDir: 'dist',
    // 打包产物直接丢进后端静态目录，就能用一个端口访问整站
    emptyOutDir: true
  }
})
