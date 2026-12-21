package com.ssafy.coldtrip.external.port;

import java.time.Duration;
import java.util.EnumSet;
import java.util.function.Supplier;

/** 한 동기 시뮬레이션의 before/after가 공유하는 시간 예산과 실패 기록이다. */
public final class ExternalRequestScope {

    public enum Provider { WEATHER, EXCHANGE, ROUTE }

    private static final ThreadLocal<ExternalRequestScope> CURRENT = new ThreadLocal<>();
    private final long startedAt = System.nanoTime();
    private final EnumSet<Provider> failed = EnumSet.noneOf(Provider.class);
    private boolean cacheUnavailable;

    private ExternalRequestScope() {
    }

    /** 중첩 계산은 기존 범위를 재사용하고, 정상 종료와 예외 모두에서 요청 상태를 제거한다. */
    public static <T> T call(Supplier<T> calculation) {
        if (CURRENT.get() != null) {
            return calculation.get();
        }
        CURRENT.set(new ExternalRequestScope());
        try {
            return calculation.get();
        } finally {
            CURRENT.remove();
        }
    }

    public static ExternalRequestScope current() {
        ExternalRequestScope scope = CURRENT.get();
        if (scope == null) {
            throw new IllegalStateException("외부 조회 요청 범위가 없습니다.");
        }
        return scope;
    }

    public long remainingNanos(Duration budget) {
        return Math.max(0, budget.toNanos() - (System.nanoTime() - startedAt));
    }

    public boolean hasFailed(Provider provider) {
        return failed.contains(provider);
    }

    public void markFailed(Provider provider) {
        failed.add(provider);
    }

    public boolean isCacheUnavailable() {
        return cacheUnavailable;
    }

    public void markCacheUnavailable() {
        cacheUnavailable = true;
    }
}
