package org.jctools.maps;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Verifies {@link NonBlockingHashMap} resize copy invariants when a stalled {@code copy_slot}
 * call is overtaken by subsequent deletions, updates, and table resizes (issue #438).
 */
public class NonBlockingHashMapCopySlotResurrectionTest
{
    private static int spreadHash(int h)
    {
        h ^= (h >>> 20) ^ (h >>> 12);
        h ^= (h >>> 7) ^ (h >>> 4);
        h += h << 7;
        return h;
    }

    private static int findRawHashForSlot0()
    {
        for (int h = 1; h < 10_000; h++)
        {
            int full = spreadHash(h);
            if (full != 0 && (full & 7) == 0)
            {
                return h;
            }
        }
        throw new AssertionError("No non-zero spread hash mapping to slot 0 found");
    }

    private static List<Integer> findNonSlot0Fillers(int count)
    {
        List<Integer> keys = new ArrayList<>(count);
        for (int candidate = 1; keys.size() < count; candidate++)
        {
            int full = spreadHash(Integer.valueOf(candidate).hashCode());
            if ((full & 7) != 0)
            {
                keys.add(candidate);
            }
        }
        return keys;
    }

    private static Object[] forceNextResize(
        NonBlockingHashMap<Object, String> map,
        Object[] currentTable,
        List<Integer> fillers,
        int startIdx,
        int[] nextIdxOut
    )
    {
        int idx = startIdx;
        while (map.raw_array() == currentTable && idx < fillers.size())
        {
            map.put(fillers.get(idx++), "filler2");
        }
        nextIdxOut[0] = idx;
        final Object[] next = map.raw_array();
        assertTrue("Expected table resize to promote", next != currentTable);
        return next;
    }

    private void runStalledCopyScenario(
        String initialValue,
        int totalResizesAfterT1,
        ScenarioMutation afterT1Promoted,
        ScenarioAssertion assertion
    ) throws Exception
    {
        final int targetRawHash = findRawHashForSlot0();
        final List<Integer> fillers = findNonSlot0Fillers(256);

        final AtomicBoolean armStall = new AtomicBoolean(false);
        final CountDownLatch stalled = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);

        final Object targetKey = new Object()
        {
            @Override
            public int hashCode()
            {
                if (armStall.get() && Thread.currentThread().getName().equals("stalled-copier"))
                {
                    stalled.countDown();
                    try
                    {
                        assertTrue("Timed out waiting for release", release.await(5, TimeUnit.SECONDS));
                    }
                    catch (InterruptedException e)
                    {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                }
                return targetRawHash;
            }
        };

        final NonBlockingHashMap<Object, String> map = new NonBlockingHashMap<>(2);
        map.put(targetKey, initialValue);
        for (int i = 0; i < 7; i++)
        {
            map.put(fillers.get(i), "filler");
        }
        final Object[] t0 = map.raw_array();
        assertEquals("Expected initial 8-slot table T0", 18, t0.length);

        armStall.set(true);
        final AtomicReference<Throwable> workerError = new AtomicReference<>();
        final Thread worker = new Thread(() -> {
            try
            {
                map.put(fillers.get(7), "trigger-resize");
            }
            catch (Throwable t)
            {
                workerError.compareAndSet(null, t);
            }
        }, "stalled-copier");
        worker.start();

        assertTrue("Worker should stall inside copy_slot's putIfMatch0 call",
            stalled.await(5, TimeUnit.SECONDS));

        assertEquals(initialValue, map.get(targetKey));
        final Object[] t1 = map.raw_array();
        assertTrue("Expected T1 to be promoted after T0 -> T1 copy", t1 != t0);

        afterT1Promoted.apply(map, targetKey);

        Object[] table = t1;
        final int[] fillerCursor = new int[] {8};
        for (int r = 0; r < totalResizesAfterT1; r++)
        {
            table = forceNextResize(map, table, fillers, fillerCursor[0], fillerCursor);
        }

        armStall.set(false);
        release.countDown();
        worker.join(5000);
        assertNull(workerError.get());

        assertion.verify(map, targetKey);
    }

    @FunctionalInterface
    private interface ScenarioMutation
    {
        void apply(NonBlockingHashMap<Object, String> map, Object targetKey);
    }

    @FunctionalInterface
    private interface ScenarioAssertion
    {
        void verify(NonBlockingHashMap<Object, String> map, Object targetKey);
    }

    @Test(timeout = 10_000L)
    public void removedKeyIsNotResurrectedWhenCopySlotStallsAcrossTwoResizes() throws Exception
    {
        runStalledCopyScenario(
            "stale",
            1,
            (map, key) -> {
                assertEquals("stale", map.remove(key));
                assertNull(map.get(key));
                assertFalse(map.containsKey(key));
            },
            (map, key) -> {
                assertNull("Removed key must not be resurrected by stalled copy_slot", map.get(key));
                assertFalse("Removed key must remain absent from containsKey", map.containsKey(key));
            }
        );
    }

    @Test(timeout = 10_000L)
    public void removedKeyIsNotResurrectedAcrossThreeResizes() throws Exception
    {
        runStalledCopyScenario(
            "stale",
            2,
            (map, key) -> assertEquals("stale", map.remove(key)),
            (map, key) -> {
                assertNull("Removed key must not be resurrected after T1 -> T2 -> T3", map.get(key));
                assertFalse(map.containsKey(key));
            }
        );
    }

    @Test(timeout = 10_000L)
    public void overwrittenKeyDuringStalledCopyIsNotRevertedAcrossResizes() throws Exception
    {
        runStalledCopyScenario(
            "v1",
            1,
            (map, key) -> assertEquals("v1", map.put(key, "v2")),
            (map, key) -> {
                assertEquals("Updated value must survive stalled copy_slot", "v2", map.get(key));
                assertEquals("v2", map.remove(key));
                assertNull(map.get(key));
            }
        );
    }

    @Test(timeout = 10_000L)
    public void removedAndReInsertedKeyIsNotRevertedByStalledCopy() throws Exception
    {
        runStalledCopyScenario(
            "v1",
            1,
            (map, key) -> {
                assertEquals("v1", map.remove(key));
                assertNull(map.put(key, "v2"));
            },
            (map, key) -> assertEquals("v2", map.get(key))
        );
    }

    @Test(timeout = 10_000L)
    public void liveKeySurvivesStalledCopyAcrossResizesWhenUnchanged() throws Exception
    {
        runStalledCopyScenario(
            "live",
            1,
            (map, key) -> {
            },
            (map, key) -> {
                assertEquals("Live value must remain present", "live", map.get(key));
                assertTrue(map.containsKey(key));
            }
        );
    }

    private static final class SameHashKey
    {
        private final int id;
        private final int fixedHash;

        SameHashKey(int id, int fixedHash)
        {
            this.id = id;
            this.fixedHash = fixedHash;
        }

        @Override
        public int hashCode()
        {
            return fixedHash;
        }

        @Override
        public boolean equals(Object obj)
        {
            return this == obj || (obj instanceof SameHashKey && ((SameHashKey) obj).id == this.id);
        }
    }

    @Test(timeout = 20_000L)
    public void concurrentChurnWithCollidingHashesNeverResurrectsRemovedKeys() throws Exception
    {
        final int threads = 4;
        final int keysPerThread = 40;
        final int collidingHash = findRawHashForSlot0();

        for (int round = 0; round < 20; round++)
        {
            final NonBlockingHashMap<SameHashKey, String> map = new NonBlockingHashMap<>(8);
            final SameHashKey[][] owned = new SameHashKey[threads][keysPerThread];
            for (int t = 0; t < threads; t++)
            {
                for (int k = 0; k < keysPerThread; k++)
                {
                    owned[t][k] = new SameHashKey(t * keysPerThread + k, collidingHash);
                }
            }

            final CountDownLatch start = new CountDownLatch(1);
            final AtomicReference<Throwable> error = new AtomicReference<>();
            final List<Thread> workers = new ArrayList<>(threads);
            for (int t = 0; t < threads; t++)
            {
                final int tid = t;
                Thread th = new Thread(() -> {
                    try
                    {
                        start.await();
                        for (int k = 0; k < keysPerThread; k++)
                        {
                            final SameHashKey key = owned[tid][k];
                            map.put(key, "v-" + tid + "-" + k);
                            if ((k & 1) == 0)
                            {
                                assertEquals("v-" + tid + "-" + k, map.remove(key));
                            }
                        }
                    }
                    catch (Throwable ex)
                    {
                        error.compareAndSet(null, ex);
                    }
                }, "churn-worker-" + t);
                workers.add(th);
                th.start();
            }

            start.countDown();
            for (Thread th : workers)
            {
                th.join(5000);
            }
            assertNull(error.get());

            for (int t = 0; t < threads; t++)
            {
                for (int k = 0; k < keysPerThread; k++)
                {
                    final SameHashKey key = owned[t][k];
                    if ((k & 1) == 0)
                    {
                        assertNull("Removed colliding key resurrected in round " + round, map.get(key));
                    }
                    else
                    {
                        assertEquals("v-" + t + "-" + k, map.get(key));
                    }
                }
            }
        }
    }
}
