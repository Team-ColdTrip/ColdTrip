package com.ssafy.coldtrip.external.adapter;

import com.ssafy.coldtrip.external.port.ExternalRequestScope;
import com.ssafy.coldtrip.external.port.ExternalRequestScope.Provider;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 외부 I/O의 누적 대기를 제한한다. 공급자 실패 기록은 현재 요청에서만 유지한다. */
final class ExternalCallGuard {

    private static final Logger log = LoggerFactory.getLogger(ExternalCallGuard.class);
    // 중단을 무시하는 소켓이 있어도 작업 스레드와 대기열이 무한히 늘어나지 않는다.
    private static final ExecutorService WORKERS = new ThreadPoolExecutor(
            0, 16, 30, TimeUnit.SECONDS, new SynchronousQueue<>(), runnable -> {
                Thread thread = new Thread(runnable, "external-data-query");
                thread.setDaemon(true);
                return thread;
            });

    private final Duration requestBudget;
    private final Duration callTimeout;
    private final Duration cacheTimeout;

    ExternalCallGuard(Duration requestBudget, Duration callTimeout, Duration cacheTimeout) {
        if (requestBudget.isZero() || requestBudget.isNegative()
                || callTimeout.isZero() || callTimeout.isNegative()
                || cacheTimeout.isZero() || cacheTimeout.isNegative()) {
            throw new IllegalArgumentException("외부 조회 시간 제한은 양수여야 합니다.");
        }
        this.requestBudget = requestBudget;
        this.callTimeout = callTimeout;
        this.cacheTimeout = cacheTimeout;
    }

    <T> T execute(Provider provider, Supplier<T> cacheReader, Supplier<T> remoteFetcher,
                  Consumer<T> cacheWriter, Supplier<T> fallback) {
        // HTTP 밖에서 한 번만 조회하는 경우에도 독립된 예산을 적용한다.
        return ExternalRequestScope.call(() -> fetch(provider, cacheReader, remoteFetcher, cacheWriter, fallback));
    }

    private <T> T fetch(Provider provider, Supplier<T> cacheReader, Supplier<T> remoteFetcher,
                        Consumer<T> cacheWriter, Supplier<T> fallback) {
        ExternalRequestScope scope = ExternalRequestScope.current();
        // 공급자가 실패했어도 유효한 다른 경로의 캐시는 사용할 수 있다.
        T cached = accessCache(scope, cacheReader);
        if (cached != null) {
            return cached;
        }
        if (scope.hasFailed(provider) || remaining(scope) == 0 || Thread.currentThread().isInterrupted()) {
            return fallback.get();
        }
        T fresh;
        try {
            fresh = await(remoteFetcher, Math.min(remaining(scope), callTimeout.toNanos()));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            scope.markFailed(provider);
            return fallback.get();
        } catch (ExecutionException | TimeoutException | RuntimeException ex) {
            scope.markFailed(provider);
            log.warn("현재 요청에서 외부 공급자 조회를 중단하고 대체값을 사용합니다. provider={}, reason={}",
                    provider, ex.getClass().getSimpleName());
            return fallback.get();
        }
        // 저장 실패나 지연 때문에 이미 받은 정상 데이터를 버리지 않는다.
        accessCache(scope, () -> {
            cacheWriter.accept(fresh);
            return null;
        });
        return fresh;
    }

    private <T> T accessCache(ExternalRequestScope scope, Supplier<T> operation) {
        if (scope.isCacheUnavailable() || remaining(scope) == 0 || Thread.currentThread().isInterrupted()) {
            return null;
        }
        try {
            return await(operation, Math.min(remaining(scope), cacheTimeout.toNanos()));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            scope.markCacheUnavailable();
        } catch (ExecutionException | TimeoutException | RuntimeException ex) {
            scope.markCacheUnavailable();
            log.warn("현재 요청에서 Redis 접근을 건너뜁니다. reason={}", ex.getClass().getSimpleName());
        }
        return null;
    }

    private long remaining(ExternalRequestScope scope) {
        return scope.remainingNanos(requestBudget);
    }

    private <T> T await(Supplier<T> operation, long timeoutNanos)
            throws InterruptedException, ExecutionException, TimeoutException {
        if (timeoutNanos <= 0) {
            throw new TimeoutException("외부 조회 시간 예산을 소진했습니다.");
        }
        long startedAt = System.nanoTime();
        Future<T> task = WORKERS.submit(operation::get);
        try {
            long remaining = timeoutNanos - (System.nanoTime() - startedAt);
            return task.get(Math.max(0, remaining), TimeUnit.NANOSECONDS);
        } finally {
            if (!task.isDone()) {
                task.cancel(true);
            }
        }
    }
}
