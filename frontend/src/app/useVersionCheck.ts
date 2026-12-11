import { useCallback, useEffect, useState } from 'react'

// 백그라운드에서 복귀한 PWA 는 네비게이션이 일어나지 않아 옛 번들을 계속 실행한다.
// 복귀(visibilitychange → visible) 시 /version.json 을 확인해 새 배포가 있으면 새로고침한다.
// 거래 입력 화면은 입력 중일 수 있어 자동 새로고침 대신 배너로 안내한다.

const CHECK_THROTTLE_MS = 60_000
const RELOADED_FOR_KEY = 'version-check:reloaded-for'

async function fetchDeployedBuildId(): Promise<string | null> {
  try {
    const res = await fetch(`/version.json?t=${Date.now()}`, { cache: 'no-store' })
    if (!res.ok) return null
    const body = (await res.json()) as { buildId?: unknown }
    return typeof body.buildId === 'string' ? body.buildId : null
  } catch {
    return null
  }
}

function isEditingRoute(): boolean {
  return window.location.pathname.startsWith('/trades')
}

export function useVersionCheck() {
  const [updateAvailable, setUpdateAvailable] = useState(false)

  const reload = useCallback(() => {
    window.location.reload()
  }, [])

  useEffect(() => {
    if (import.meta.env.DEV) return

    let lastCheckedAt = 0
    let checking = false

    const check = async () => {
      const now = Date.now()
      if (checking || now - lastCheckedAt < CHECK_THROTTLE_MS) return
      checking = true
      lastCheckedAt = now
      try {
        const deployed = await fetchDeployedBuildId()
        if (!deployed || deployed === __BUILD_ID__) return
        // 같은 빌드로 이미 한 번 새로고침했는데도 불일치면(엣지 캐시 지연 등) 루프 방지 — 배너만.
        const alreadyReloaded = sessionStorage.getItem(RELOADED_FOR_KEY) === deployed
        if (isEditingRoute() || alreadyReloaded) {
          setUpdateAvailable(true)
          return
        }
        sessionStorage.setItem(RELOADED_FOR_KEY, deployed)
        window.location.reload()
      } finally {
        checking = false
      }
    }

    const onVisibility = () => {
      if (document.visibilityState === 'visible') void check()
    }
    document.addEventListener('visibilitychange', onVisibility)
    return () => document.removeEventListener('visibilitychange', onVisibility)
  }, [])

  return { updateAvailable, reload }
}
