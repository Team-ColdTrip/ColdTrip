package com.ssafy.coldtrip.external.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.ssafy.coldtrip.external.port.ExternalRequestScope;
import com.ssafy.coldtrip.external.port.ExternalRequestScope.Provider;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ExternalCallGuardTest {

    private ExternalCallGuard guard(long budgetMs, long callMs, long cacheMs) {
        return new ExternalCallGuard(Duration.ofMillis(budgetMs),
                Duration.ofMillis(callMs), Duration.ofMillis(cacheMs));
    }

    @Test
    void totalBudgetBoundsAllProvidersAndBeforeAfterEvenWhenInterruptIsIgnored() {
        ExternalCallGuard guard = guard(300, 5000, 100);
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch exited = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        try {
            assertTimeoutPreemptively(Duration.ofSeconds(2), () -> ExternalRequestScope.call(() -> {
                for (int pass = 0; pass < 2; pass++) {
                    for (Provider provider : new Provider[] {
                            Provider.WEATHER, Provider.EXCHANGE, Provider.ROUTE, Provider.ROUTE}) {
                        assertThat(guard.execute(provider, () -> null, () -> {
                            calls.incrementAndGet();
                            try {
                                awaitIgnoringInterrupt(blocked);
                            } finally {
                                exited.countDown();
                            }
                            return false;
                        }, ignored -> { }, () -> true)).isTrue();
                    }
                }
                return null;
            }));
            assertThat(calls.get()).isEqualTo(1);
        } finally {
            blocked.countDown();
            assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
                exited.await();
            });
        }
    }

    @Test
    void failureIsRememberedOnlyInCurrentRequestAndCacheStillWins() {
        ExternalCallGuard guard = guard(3000, 1500, 100);
        AtomicInteger calls = new AtomicInteger();
        ExternalRequestScope.call(() -> {
            assertThat(guard.execute(Provider.ROUTE, () -> null, () -> {
                calls.incrementAndGet();
                throw new IllegalStateException("offline");
            }, ignored -> { }, () -> -1)).isEqualTo(-1);
            assertThat(guard.execute(Provider.ROUTE, () -> null, calls::incrementAndGet,
                    ignored -> { }, () -> -1)).isEqualTo(-1);
            assertThat(guard.execute(Provider.ROUTE, () -> 42, calls::incrementAndGet,
                    ignored -> { }, () -> -1)).isEqualTo(42);
            assertThat(guard.execute(Provider.WEATHER, () -> null, () -> 10,
                    ignored -> { }, () -> -1)).isEqualTo(10);
            return null;
        });
        // 다음 요청은 30초를 기다리지 않고 바로 복구된 공급자를 호출한다.
        assertThat(guard.execute(Provider.ROUTE, () -> null, calls::incrementAndGet,
                ignored -> { }, () -> -1)).isEqualTo(2);
    }

    @Test
    void otherConcurrentRequestCanUseSameProviderAfterFailure() {
        ExternalCallGuard guard = guard(3000, 1500, 100);
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> ExternalRequestScope.call(() -> {
            guard.execute(Provider.ROUTE, () -> null, () -> {
                throw new IllegalStateException("one request failed");
            }, ignored -> { }, () -> -1);
            int other = CompletableFuture.supplyAsync(() -> guard.execute(Provider.ROUTE,
                    () -> null, () -> 15, ignored -> { }, () -> -1)).join();
            assertThat(other).isEqualTo(15);
            return null;
        }));
    }

    @Test
    void slowCacheDoesNotPreventRemoteAndIsSkippedForRestOfRequest() {
        ExternalCallGuard guard = guard(3000, 1500, 100);
        AtomicInteger cacheCalls = new AtomicInteger();
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> ExternalRequestScope.call(() -> {
            for (Provider provider : new Provider[] {Provider.ROUTE, Provider.WEATHER}) {
                assertThat(guard.execute(provider, () -> {
                    cacheCalls.incrementAndGet();
                    try {
                        Thread.sleep(5000);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                    return null;
                }, () -> 15, ignored -> {
                    throw new AssertionError("장애 중인 Redis에 저장하면 안 된다.");
                }, () -> -1)).isEqualTo(15);
            }
            return null;
        }));
        assertThat(cacheCalls.get()).isEqualTo(1);
        assertThat(guard.execute(Provider.ROUTE, () -> 20, () -> -1,
                ignored -> { }, () -> -1)).isEqualTo(20);
    }

    @Test
    void cacheWriteTimeoutPreservesFreshRemoteValue() {
        ExternalCallGuard guard = guard(3000, 1500, 100);
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            int result = guard.execute(Provider.ROUTE, () -> null, () -> 15, ignored -> {
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }, () -> -1);
            assertThat(result).isEqualTo(15);
        });
    }

    @Test
    void nestedScopeSharesStateAndExceptionAlwaysCleansItUp() {
        assertThrows(IllegalStateException.class, () -> ExternalRequestScope.call(() -> {
            ExternalRequestScope outer = ExternalRequestScope.current();
            outer.markFailed(Provider.ROUTE);
            ExternalRequestScope.call(() -> {
                assertSame(outer, ExternalRequestScope.current());
                assertThat(ExternalRequestScope.current().hasFailed(Provider.ROUTE)).isTrue();
                return null;
            });
            throw new IllegalStateException("calculation failed");
        }));
        assertThrows(IllegalStateException.class, ExternalRequestScope::current);
        ExternalRequestScope.call(() -> {
            assertThat(ExternalRequestScope.current().hasFailed(Provider.ROUTE)).isFalse();
            return null;
        });
        assertThrows(IllegalStateException.class, ExternalRequestScope::current);
    }

    @Test
    void interruptDoesNotStartMoreWorkAndPreservesInterruptFlag() {
        ExternalCallGuard guard = guard(3000, 1500, 100);
        Thread.currentThread().interrupt();
        try {
            int result = guard.execute(Provider.ROUTE, () -> {
                throw new AssertionError("새 조회를 시작하면 안 된다.");
            }, () -> {
                throw new AssertionError("새 조회를 시작하면 안 된다.");
            }, ignored -> { }, () -> -1);
            assertThat(result).isEqualTo(-1);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    private static void awaitIgnoringInterrupt(CountDownLatch latch) {
        boolean released = false;
        while (!released) {
            try {
                released = latch.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                // 중단을 무시하는 소켓을 재현하고 테스트 종료 시 latch로 해제한다.
            }
        }
    }
}
