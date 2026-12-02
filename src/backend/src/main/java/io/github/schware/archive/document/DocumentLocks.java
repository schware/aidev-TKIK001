package io.github.schware.archive.document;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

/**
 * 문서 쓰기 잠금 (STO-07, STO-08, TKIK001-D026 결론 7).
 *
 * <ul>
 *   <li>문서 잠금: 같은 UUID의 쓰기는 한 번에 하나만 한다. 다른 문서는 서로 기다리지 않는다.</li>
 *   <li>유지보수 잠금: Re-index(D9)처럼 모든 문서를 건드리는 일은 {@link #withMaintenance}로 한다. 그동안 문서 쓰기는
 *       기다리고, 문서 쓰기가 진행 중이면 유지보수가 기다린다.</li>
 * </ul>
 * JVM 안의 잠금이다. backend는 한 인스턴스만 실행한다는 전제다(ARC-07, STO-10, TKIK001-D014).
 * 쓰이지 않는 문서 잠금은 참조 수가 0이 되면 지운다.
 */
@Component
public class DocumentLocks {

    private final ReentrantReadWriteLock maintenance = new ReentrantReadWriteLock(true);
    private final ConcurrentHashMap<String, Entry> byUuid = new ConcurrentHashMap<>();

    /**
     * 문서 하나의 쓰기를 잠금 안에서 한다.
     *
     * @param uuid 문서 UUID
     * @param work 할 일
     * @param <T>  결과 타입
     * @return 할 일의 결과
     */
    public <T> T withDocument(String uuid, Supplier<T> work) {
        maintenance.readLock().lock();
        try {
            Entry entry = byUuid.compute(uuid, (k, e) -> {
                Entry x = e == null ? new Entry() : e;
                x.refs++;
                return x;
            });
            entry.lock.lock();
            try {
                return work.get();
            } finally {
                entry.lock.unlock();
                byUuid.computeIfPresent(uuid, (k, e) -> --e.refs == 0 ? null : e);
            }
        } finally {
            maintenance.readLock().unlock();
        }
    }

    /**
     * 모든 문서 쓰기를 멈추고 할 일을 한다 (Re-index 등, STO-08).
     *
     * @param work 할 일
     * @param <T>  결과 타입
     * @return 할 일의 결과
     */
    public <T> T withMaintenance(Supplier<T> work) {
        maintenance.writeLock().lock();
        try {
            return work.get();
        } finally {
            maintenance.writeLock().unlock();
        }
    }

    /**
     * @return 지금 잡혀 있거나 기다리는 문서 잠금 수 (테스트·진단용)
     */
    int activeDocumentLocks() {
        return byUuid.size();
    }

    private static final class Entry {
        final ReentrantLock lock = new ReentrantLock();
        int refs;
    }
}
