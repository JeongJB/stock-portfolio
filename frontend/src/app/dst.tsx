import { useCallback, useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { DstContext } from './dstContext'

const STORAGE_KEY = 'dst-active'
const DEFAULT_DST = false

function readInitial(): boolean {
  if (typeof window === 'undefined') return DEFAULT_DST
  const stored = window.localStorage.getItem(STORAGE_KEY)
  if (stored === 'true') return true
  if (stored === 'false') return false
  return DEFAULT_DST
}

export function DstProvider({ children }: { children: ReactNode }) {
  const [dstActive, setDstState] = useState<boolean>(readInitial)

  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEY, dstActive ? 'true' : 'false')
  }, [dstActive])

  const setDstActive = useCallback((v: boolean) => setDstState(v), [])
  const toggle = useCallback(() => setDstState((prev) => !prev), [])

  return (
    <DstContext.Provider value={{ dstActive, setDstActive, toggle }}>
      {children}
    </DstContext.Provider>
  )
}
