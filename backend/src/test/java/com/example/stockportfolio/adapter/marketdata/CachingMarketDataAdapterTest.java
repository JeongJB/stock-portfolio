package com.example.stockportfolio.adapter.marketdata;

import com.example.stockportfolio.domain.Currency;
import com.example.stockportfolio.domain.Exchange;
import com.example.stockportfolio.domain.MarketDataPort;
import com.example.stockportfolio.domain.Money;
import com.example.stockportfolio.domain.Quote;
import com.example.stockportfolio.domain.QuoteCachePort;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class CachingMarketDataAdapterTest {

    // 2026-04-28 09:00 KST = 2026-04-28 00:00:00Z 기준 시각
    private static final Instant FIXED_NOW = Instant.parse("2026-04-28T00:00:00Z");
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private FakeQuoteCache cache;
    private CountingDelegate delegate;
    private Clock clock;
    private CachingMarketDataAdapter adapter;

    @BeforeEach
    void setUp() {
        cache = new FakeQuoteCache();
        delegate = new CountingDelegate();
        clock = Clock.fixed(FIXED_NOW, ZoneId.of("UTC"));
        adapter = new CachingMarketDataAdapter(delegate, cache, clock);
    }

    @Test
    void 캐시_miss이면_위임_호출_후_캐시에_저장한다() {
        Quote q = adapter.getQuote("AAPL", Exchange.NAS, false, false);

        assertThat(q.ticker()).isEqualTo("AAPL");
        assertThat(q.price().amount()).isEqualByComparingTo("175.50");
        assertThat(delegate.callCount.get()).isEqualTo(1);
        assertThat(cache.store).hasSize(1);

        // 2026-04-28 09:00 KST 슬롯에 적재됐는지 확인 (10분 floor → 09:00)
        String slotKey = slotKey("AAPL", FIXED_NOW);
        Quote stored = cache.store.get(slotKey);
        assertThat(stored).isNotNull();
        assertThat(stored.price().amount()).isEqualByComparingTo("175.50");
    }

    @Test
    void 캐시_hit이면_위임을_호출하지_않고_저장된_값을_반환한다() {
        // 사전 적재 (FIXED_NOW 와 같은 슬롯)
        Quote pre = new Quote("AAPL", Exchange.NAS,
                new Money(new BigDecimal("123.45"), Currency.USD),
                Instant.parse("2026-04-27T20:00:00Z"));
        cache.store.put(slotKey("AAPL", FIXED_NOW), pre);

        Quote q = adapter.getQuote("AAPL", Exchange.NAS, false, false);

        assertThat(q.price().amount()).isEqualByComparingTo("123.45");
        assertThat(delegate.callCount.get()).isZero();
    }

    @Test
    void 캐시_조회_예외시_위임으로_폴스루하고_응답은_정상() {
        cache.failOnFind = true;

        Quote q = adapter.getQuote("AAPL", Exchange.NAS, false, false);

        assertThat(q.price().amount()).isEqualByComparingTo("175.50");
        assertThat(delegate.callCount.get()).isEqualTo(1);
        // 저장은 시도하지만 실패하지 않음 — 정상 putItem
        // (find만 실패하도록 설정했음)
    }

    @Test
    void 캐시_저장_예외시에도_응답은_정상() {
        cache.failOnPut = true;

        Quote q = adapter.getQuote("AAPL", Exchange.NAS, false, false);

        assertThat(q.price().amount()).isEqualByComparingTo("175.50");
        assertThat(delegate.callCount.get()).isEqualTo(1);
    }

    @Test
    void 환율은_위임에_그대로_위임한다() {
        BigDecimal r = adapter.getUsdKrwRate();
        assertThat(r).isEqualByComparingTo("1370.50");
        assertThat(delegate.fxCallCount.get()).isEqualTo(1);
    }

    /**
     * 같은 10분 슬롯 안의 두 시각은 같은 슬롯 키로 정규화되므로 두 번째 호출은 캐시 hit.
     */
    @Test
    void 같은_10분_슬롯_안의_두_시각은_캐시_hit() {
        // 09:00 KST → put
        Clock c1 = Clock.fixed(FIXED_NOW, ZoneId.of("UTC"));
        adapter = new CachingMarketDataAdapter(delegate, cache, c1);
        adapter.getQuote("AAPL", Exchange.NAS, false, false);

        // 09:09 KST → 같은 슬롯이므로 hit (위임 호출 추가 없음)
        Clock c2 = Clock.fixed(FIXED_NOW.plusSeconds(9 * 60 + 59), ZoneId.of("UTC"));
        adapter = new CachingMarketDataAdapter(delegate, cache, c2);
        adapter.getQuote("AAPL", Exchange.NAS, false, false);

        assertThat(delegate.callCount.get()).isEqualTo(1);
    }

    /**
     * dstActive 값이 달라도 같은 슬롯이면 캐시 hit — dst 는 KIS 호출 시 EXCD 선택에만 쓰이므로
     * 캐시 키에 포함되지 않는다.
     */
    @Test
    void 같은_슬롯_안에서는_dstActive_값이_달라도_캐시_hit() {
        adapter.getQuote("AAPL", Exchange.NAS, false, false);
        adapter.getQuote("AAPL", Exchange.NAS, true, false);

        assertThat(delegate.callCount.get()).isEqualTo(1);
    }

    /**
     * forceRefresh=true 면 같은 슬롯에 캐시가 있어도 delegate 를 호출하고, 새 값이 캐시에 박힌다.
     */
    @Test
    void forceRefresh_true이면_cache_hit이어도_delegate_호출_후_새_값을_캐시에_박는다() {
        // 사전 적재 (FIXED_NOW 와 같은 슬롯) — 캐시엔 옛 값 123.45
        Quote pre = new Quote("AAPL", Exchange.NAS,
                new Money(new BigDecimal("123.45"), Currency.USD),
                Instant.parse("2026-04-27T20:00:00Z"));
        cache.store.put(slotKey("AAPL", FIXED_NOW), pre);
        // delegate 는 다음 호출 시 175.50 반환 (CountingDelegate.nextPrice 기본값)

        Quote q = adapter.getQuote("AAPL", Exchange.NAS, false, true);

        // delegate 가 호출되고 새 값이 반환되며, 캐시도 새 값으로 덮어써짐
        assertThat(delegate.callCount.get()).isEqualTo(1);
        assertThat(q.price().amount()).isEqualByComparingTo("175.50");
        Quote stored = cache.store.get(slotKey("AAPL", FIXED_NOW));
        assertThat(stored).isNotNull();
        assertThat(stored.price().amount()).isEqualByComparingTo("175.50");
    }

    /**
     * forceRefresh=false 인 후속 호출은 forceRefresh 가 박제한 새 값을 hit 한다.
     */
    @Test
    void forceRefresh_후_같은_슬롯의_normal_호출은_새_값을_hit한다() {
        // 1) 사전 캐시 hit 상태 만들고, 캐시 값과 delegate 값을 다르게 설정
        Quote pre = new Quote("AAPL", Exchange.NAS,
                new Money(new BigDecimal("100.00"), Currency.USD),
                Instant.parse("2026-04-27T20:00:00Z"));
        cache.store.put(slotKey("AAPL", FIXED_NOW), pre);
        delegate.nextPrice = new BigDecimal("200.00");

        // 2) forceRefresh=true → delegate 호출 + cache 덮어쓰기 (값=200)
        adapter.getQuote("AAPL", Exchange.NAS, false, true);

        // 3) 같은 슬롯에 다시 normal 호출 → cache hit, delegate 추가 호출 없음
        Quote q = adapter.getQuote("AAPL", Exchange.NAS, false, false);
        assertThat(q.price().amount()).isEqualByComparingTo("200.00");
        assertThat(delegate.callCount.get()).isEqualTo(1);
    }

    /**
     * 슬롯 경계를 넘는 두 시각은 키가 다르므로 두 번 다 위임 호출.
     */
    @Test
    void 슬롯_경계를_넘으면_캐시_miss로_위임을_재호출() {
        // 09:00 KST → put
        Clock c1 = Clock.fixed(FIXED_NOW, ZoneId.of("UTC"));
        adapter = new CachingMarketDataAdapter(delegate, cache, c1);
        adapter.getQuote("AAPL", Exchange.NAS, false, false);

        // 09:10 KST (정확히 다음 슬롯) → miss
        Clock c2 = Clock.fixed(FIXED_NOW.plusSeconds(10 * 60), ZoneId.of("UTC"));
        adapter = new CachingMarketDataAdapter(delegate, cache, c2);
        adapter.getQuote("AAPL", Exchange.NAS, false, false);

        assertThat(delegate.callCount.get()).isEqualTo(2);
        assertThat(cache.store).hasSize(2);
    }

    /**
     * 테스트 더미용 슬롯 키. 어댑터의 슬롯 라운딩과 동일 규칙(10분 floor + KST yyyyMMddHHmm).
     */
    private static String slotKey(String ticker, Instant asOf) {
        ZonedDateTime kst = asOf.atZone(KST);
        int floored = (kst.getMinute() / 10) * 10;
        ZonedDateTime slot = kst.withMinute(floored).withSecond(0).withNano(0);
        return ticker + "|" + slot.toLocalDateTime();
    }

    /**
     * KIS 호출 위임 모킹. 같은 ticker/exchange 에 대해 호출 시마다 동일 가격을 반환.
     */
    private static final class CountingDelegate implements MarketDataPort {
        final AtomicInteger callCount = new AtomicInteger();
        final AtomicInteger fxCallCount = new AtomicInteger();

        BigDecimal nextPrice = new BigDecimal("175.50");

        @Override
        public Quote getQuote(String ticker, Exchange exchange, boolean dstActive, boolean forceRefresh) {
            callCount.incrementAndGet();
            return new Quote(ticker, exchange,
                    new Money(nextPrice, Currency.USD),
                    Instant.parse("2026-04-27T20:00:00Z"));
        }

        @Override
        public BigDecimal getUsdKrwRate() {
            fxCallCount.incrementAndGet();
            return new BigDecimal("1370.50");
        }
    }

    private static final class FakeQuoteCache implements QuoteCachePort {
        final Map<String, Quote> store = new HashMap<>();
        boolean failOnFind = false;
        boolean failOnPut = false;

        @Override
        public Optional<Quote> find(String ticker, Exchange exchange, Instant asOf) {
            if (failOnFind) {
                throw new RuntimeException("simulated find failure");
            }
            Quote q = store.get(slotKey(ticker, asOf));
            if (q == null || q.exchange() != exchange) {
                return Optional.empty();
            }
            return Optional.of(q);
        }

        @Override
        public void put(Quote quote, Instant asOf) {
            if (failOnPut) {
                throw new RuntimeException("simulated put failure");
            }
            store.put(slotKey(quote.ticker(), asOf), quote);
        }
    }
}
