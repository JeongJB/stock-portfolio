package com.example.stockportfolio.domain;

import java.math.BigDecimal;

public interface MarketDataPort {

    /**
     * 미국 주식 시세 조회.
     *
     * @param dstActive 미국 DST(서머타임) 적용 여부. KIS 주간장 시간대 판정에만 사용
     *                  (DST 적용 시 KST 09:00~17:00, 미적용 시 10:00~18:00 = 주간장).
     *                  UI 토글로 사용자가 명시 — 자동 감지는 의도적으로 안 함.
     */
    Quote getQuote(String ticker, Exchange exchange, boolean dstActive);

    BigDecimal getUsdKrwRate();
}
