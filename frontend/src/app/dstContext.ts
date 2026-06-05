import { createContext, useContext } from 'react'

export interface DstContextValue {
  dstActive: boolean
  setDstActive: (v: boolean) => void
  toggle: () => void
}

export const DstContext = createContext<DstContextValue | null>(null)

export function useDst(): DstContextValue {
  const ctx = useContext(DstContext)
  if (!ctx) throw new Error('useDst must be used within DstProvider')
  return ctx
}
