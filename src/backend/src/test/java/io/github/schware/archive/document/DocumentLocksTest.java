package io.github.schware.archive.document;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** 문서별 잠금과 유지보수 잠금 (STO-07, STO-08). DB 없이 돈다. */
class DocumentLocksTest {

    final DocumentLocks locks = new DocumentLocks();

    @Test
    void sameDocumentRunsOneAtATime() throws Exception {
        AtomicInteger inside = new AtomicInteger();
        AtomicInteger maxInside = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        Future<?>[] fs = new Future<?>[8];
        for (int i = 0; i < 8; i++) {
            fs[i] = pool.submit(() -> {
                start.await();
                return locks.withDocument("same", () -> {
                    maxInside.accumulateAndGet(inside.incrementAndGet(), Math::max);
                    sleep(20);
                    inside.decrementAndGet();
                    return null;
                });
            });
        }
        start.countDown();
        for (Future<?> f : fs) {
            f.get(10, TimeUnit.SECONDS);
        }
        pool.shutdown();
        assertThat(maxInside.get()).isEqualTo(1);
        assertThat(locks.activeDocumentLocks()).isZero();
    }

    @Test
    void differentDocumentsDoNotWaitForEachOther() throws Exception {
        CountDownLatch bothInside = new CountDownLatch(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Boolean> a = pool.submit(() -> locks.withDocument("a", () -> await(bothInside)));
        Future<Boolean> b = pool.submit(() -> locks.withDocument("b", () -> await(bothInside)));
        assertThat(a.get(5, TimeUnit.SECONDS)).isTrue();
        assertThat(b.get(5, TimeUnit.SECONDS)).isTrue();
        pool.shutdown();
    }

    @Test
    void maintenanceWaitsForDocumentWritesAndBlocksNewOnes() throws Exception {
        CountDownLatch writing = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger order = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Integer> write = pool.submit(() -> locks.withDocument("doc", () -> {
            writing.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return order.incrementAndGet();
        }));
        writing.await(5, TimeUnit.SECONDS);
        Future<Integer> maintenance = pool.submit(() -> locks.withMaintenance(order::incrementAndGet));
        sleep(100);
        assertThat(maintenance.isDone()).isFalse();
        release.countDown();
        assertThat(write.get(5, TimeUnit.SECONDS)).isEqualTo(1);
        assertThat(maintenance.get(5, TimeUnit.SECONDS)).isEqualTo(2);
        pool.shutdown();
    }

    private static boolean await(CountDownLatch latch) {
        latch.countDown();
        try {
            return latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
