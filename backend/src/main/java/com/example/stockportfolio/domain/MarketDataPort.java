package com.example.stockportfolio.domain;

import java.math.BigDecimal;

public interface MarketDataPort {

    /**
     * 미국 주식 시세 조회.
     *
     * @param dstActive    미국 DST(서머타임) 적용 여부. KIS 주간장 시간대 판정에만 사용
     *                     (DST 적용 시 KST 09:00~17:00, 미적용 시 10:00~18:00 = 주간장).
     *                     UI 토글로 사용자가 명시 — 자동 감지는 의도적으로 안 함.
     * @param forceRefresh true 면 캐시 read 를 건너뛰고 원본(KIS) 을 다시 조회한다.
     *                     {@link com.example.stockportfolio.adapter.marketdata.CachingMarketDataAdapter}
     *                     데코레이터에서만 의미가 있고, KIS 등 캐싱 안 하는 구현체는 무시한다.
     *                     write 는 변하지 않음 — 새 값은 평소대로 캐시에 박제되어 옛 슬롯을 덮어쓴다.
     */
    Quote getQuote(String ticker, Exchange exchange, boolean dstActive, boolean forceRefresh);

    BigDecimal getUsdKrwRate();
}
