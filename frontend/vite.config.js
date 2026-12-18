import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// 개발 서버에서 /api, /uploads 요청은 Kotlin 서버(8080)로 넘긴다.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    host: true, // 같은 와이파이의 휴대폰에서 http://PC주소:5173 으로 열 수 있게
    proxy: {
      '/api': 'http://localhost:8080',
      '/uploads': 'http://localhost:8080',
    },
  },
})
