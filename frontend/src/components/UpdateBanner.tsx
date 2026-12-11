import { useVersionCheck } from '../app/useVersionCheck'

export function UpdateBanner() {
  const { updateAvailable, reload } = useVersionCheck()
  if (!updateAvailable) return null

  return (
    <div className="flex items-center justify-between gap-3 rounded-md border border-sky-300 bg-sky-50 px-3 py-2 text-sm text-sky-900 dark:border-sky-700 dark:bg-sky-950 dark:text-sky-100">
      <span>새 버전이 배포되었습니다.</span>
      <button
        type="button"
        onClick={reload}
        className="min-h-[36px] rounded-md bg-sky-600 px-3 py-1 text-xs font-medium text-white hover:bg-sky-700"
      >
        새로고침
      </button>
    </div>
  )
}
