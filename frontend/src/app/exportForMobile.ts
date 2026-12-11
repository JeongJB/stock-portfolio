import { getPortfolio, listSnapshots, listTrades } from '../api/client'
import { formatKstDate } from './format'

// 로컬 전용 모바일 앱(stock-portfolio-mobile)으로 데이터를 옮기기 위한 1회성 내보내기.
// 모바일 앱의 백업 형식(stock-portfolio-backup v1)을 그대로 만들어, 앱의 "백업에서 복원" 으로 가져온다.
// 기존 API(GET /api/portfolio, /api/trades, /api/snapshots)만 사용 — 백엔드 변경 없음.

const TRADES_MAX = 1000 // 백엔드 GET /api/trades 의 limit 상한

export async function exportForMobileApp(): Promise<{ filename: string; trades: number; snapshots: number }> {
  const [portfolio, trades, snapshots] = await Promise.all([
    getPortfolio(false),
    listTrades(TRADES_MAX),
    listSnapshots('2000-01-01', formatKstDate()),
  ])
  if (trades.length >= TRADES_MAX) {
    // 페이지네이션이 없어 1000건 초과분을 가져올 수 없다 — 불완전한 이관을 막는다.
    throw new Error(`거래가 ${TRADES_MAX}건 이상이라 한 번에 내보낼 수 없습니다`)
  }

  const backup = {
    format: 'stock-portfolio-backup',
    version: 1,
    exportedAt: new Date().toISOString(),
    source: 'aws-migration',
    data: {
      account: {
        cashUsd: portfolio.cashUsd,
        cumulativeDeposit: portfolio.cumulativeDepositUsd,
        cumulativeWithdraw: portfolio.cumulativeWithdrawUsd,
      },
      positions: portfolio.positions.map((p) => ({
        ticker: p.ticker,
        qty: p.qty,
        avgCost: p.avgCostUsd,
        realizedPnl: p.realizedPnlUsd,
      })),
      trades: trades.map((t) => ({
        id: t.tradeId,
        type: t.type,
        executedAt: t.executedAt,
        ticker: t.ticker ?? null,
        qty: t.qty ?? null,
        price: t.price ?? null,
        fee: t.fee ?? null,
        cashAmount: t.cashAmount ?? null,
        memo: t.memo ?? null,
      })),
      snapshots: snapshots.snapshots,
      // 거래소는 모바일 앱이 첫 시세 조회 때 자동 탐색한다. 분류(sector)만 옮긴다.
      tickerMeta: portfolio.positions
        .filter((p) => p.sector)
        .map((p) => ({ ticker: p.ticker, sector: p.sector })),
    },
  }

  const filename = `portfolio-migration-${formatKstDate()}.json`
  const url = URL.createObjectURL(new Blob([JSON.stringify(backup)], { type: 'application/json' }))
  const link = document.createElement('a')
  link.download = filename
  link.href = url
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
  return { filename, trades: trades.length, snapshots: snapshots.snapshots.length }
}
