import { useDst } from '../app/dstContext'

export function DstToggle() {
  const { dstActive, toggle } = useDst()
  const label = dstActive ? 'DST: ON' : 'DST: OFF'
  const tooltip = dstActive
    ? '미국 서머타임 적용 중 — 주간장 KST 09:00~17:00'
    : '미국 서머타임 미적용 — 주간장 KST 10:00~18:00'
  return (
    <button
      type="button"
      onClick={toggle}
      aria-pressed={dstActive}
      aria-label="미국 서머타임 토글"
      title={tooltip}
      className={
        dstActive
          ? 'inline-flex min-h-[36px] items-center rounded-md border border-emerald-300 bg-emerald-50 px-3 py-1 text-xs font-medium text-emerald-800 hover:bg-emerald-100 dark:border-emerald-700 dark:bg-emerald-950/40 dark:text-emerald-200 dark:hover:bg-emerald-900/60'
          : 'inline-flex min-h-[36px] items-center rounded-md border border-slate-300 bg-white px-3 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800'
      }
    >
      {label}
    </button>
  )
}
