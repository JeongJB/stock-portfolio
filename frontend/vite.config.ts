import { defineConfig, type Plugin } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { VitePWA } from 'vite-plugin-pwa'

// 배포 단위 식별자. 번들에 __BUILD_ID__ 로 박히고 dist/version.json 에도 같은 값이 출력된다.
// 실행 중인 앱(특히 백그라운드에서 복귀한 PWA)이 version.json 과 비교해 새 배포를 감지한다.
const BUILD_ID = new Date().toISOString()

function emitVersionJson(): Plugin {
  return {
    name: 'emit-version-json',
    apply: 'build',
    generateBundle() {
      this.emitFile({
        type: 'asset',
        fileName: 'version.json',
        source: JSON.stringify({ buildId: BUILD_ID }),
      })
    },
  }
}

export default defineConfig({
  define: {
    __BUILD_ID__: JSON.stringify(BUILD_ID),
  },
  server: {
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  plugins: [
    react(),
    tailwindcss(),
    emitVersionJson(),
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['favicon.svg'],
      // 앱 셸(index.html / assets/*.js·css)은 Service Worker 로 precache 하지 않는다.
      // 1) 이 경로들은 CloudFront Basic Auth 뒤에 있어, 브라우저의 in-memory 자격증명이
      //    비워진 상태에서 새 SW 가 install 단계 precache 를 시도하면 401 → install 실패 →
      //    옛 SW 가 옛 index.html 을 계속 서빙하는 교착 상태가 됐다 (방문 기록 삭제 전까지 갱신 X).
      // 2) NavigationRoute 가 캐시된 index.html 을 돌려주면 매 실행이 옛 UI 로 시작된다.
      // 대신 네비게이션은 항상 네트워크(CloudFront no-cache)로, 해시 자산은 브라우저 HTTP
      // 캐시(immutable 1y)로 처리한다. 시세·API 가 모두 온라인 전제라 오프라인 셸의 가치도 없다.
      // precache 는 includeAssets + manifest 아이콘(모두 Basic Auth 면제 경로)만 남는다.
      workbox: {
        globPatterns: [],
        navigateFallback: null,
        cleanupOutdatedCaches: true,
      },
      manifest: {
        id: '/',
        scope: '/',
        lang: 'ko',
        name: 'Stock Portfolio',
        short_name: 'Portfolio',
        description: '개인 미국 주식 포트폴리오 관리',
        theme_color: '#0f172a',
        background_color: '#ffffff',
        display: 'standalone',
        display_override: ['standalone'],
        start_url: '/',
        categories: ['finance', 'productivity'],
        icons: [
          {
            src: 'pwa-192.png',
            sizes: '192x192',
            type: 'image/png',
            purpose: 'any',
          },
          {
            src: 'pwa-512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'any',
          },
          {
            src: 'pwa-maskable-512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'maskable',
          },
        ],
      },
    }),
  ],
})
