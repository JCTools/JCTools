/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jctools.queues.varhandle;

import org.jctools.queues.varhandle.unpadded.MpmcUnboundedXaddVarHandleUnpaddedArrayQueue;
import org.jctools.queues.varhandle.unpadded.MpscUnboundedXaddVarHandleUnpaddedArrayQueue;
import org.junit.Test;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MpUnboundedXaddVarHandleLazyPoolTest
{
    private static final int[] POOL_SIZES = {0, 1, 2, 4, 16};

    @Test
    public void constructorDoesNotPreAllocatePooledChunksVarHandle()
    {
        for (int maxPooledChunks : POOL_SIZES)
        {
            assertLazyConstruction(new MpscUnboundedXaddVarHandleArrayQueue<>(8, maxPooledChunks), maxPooledChunks);
            assertLazyConstruction(new MpmcUnboundedXaddVarHandleArrayQueue<>(8, maxPooledChunks), maxPooledChunks);
        }
    }

    @Test
    public void lazyAllocationAndReuseUpToMaxPooledChunksVarHandle()
    {
        for (int maxPooledChunks : new int[] {1, 2, 4, 16})
        {
            assertLazyAllocationAndReuse(
                new MpscUnboundedXaddVarHandleArrayQueue<>(4, maxPooledChunks),
                maxPooledChunks);
            assertLazyAllocationAndReuse(
                new MpmcUnboundedXaddVarHandleArrayQueue<>(4, maxPooledChunks),
                maxPooledChunks);
        }
    }

    @Test
    public void excessChunksBeyondMaxPooledAreUnpooledVarHandle()
    {
        for (int maxPooledChunks : POOL_SIZES)
        {
            assertExcessChunksUnpooled(
                new MpscUnboundedXaddVarHandleArrayQueue<>(4, maxPooledChunks),
                maxPooledChunks);
            assertExcessChunksUnpooled(
                new MpmcUnboundedXaddVarHandleArrayQueue<>(4, maxPooledChunks),
                maxPooledChunks);
        }
    }

    @Test
    public void allVarHandleVariantsWorkAcrossPoolSizes() throws Exception
    {
        for (int maxPooledChunks : POOL_SIZES)
        {
            assertConcurrentStress(new MpscUnboundedXaddVarHandleArrayQueue<>(4, maxPooledChunks), 3, 1, 2000);
            assertConcurrentStress(new MpmcUnboundedXaddVarHandleArrayQueue<>(4, maxPooledChunks), 3, 2, 2000);
            assertConcurrentStress(new MpscUnboundedXaddVarHandleUnpaddedArrayQueue<>(4, maxPooledChunks), 3, 1, 2000);
            assertConcurrentStress(new MpmcUnboundedXaddVarHandleUnpaddedArrayQueue<>(4, maxPooledChunks), 3, 2, 2000);
        }
    }

    private static <R extends MpUnboundedXaddVarHandleChunk<R, Integer>> void assertLazyConstruction(
        MpUnboundedXaddVarHandleArrayQueue<R, Integer> queue,
        int maxPooledChunks
    )
    {
        assertEquals(maxPooledChunks, queue.maxPooledChunks());
        if (maxPooledChunks == 0)
        {
            assertNull(queue.freeChunksPool);
            assertEquals(0, queue.remainingPooledChunks);
            assertFalse(queue.lvProducerChunk().isPooled());
        }
        else
        {
            assertNotNull(queue.freeChunksPool);
            assertTrue(queue.freeChunksPool.isEmpty());
            assertEquals(maxPooledChunks - 1, queue.remainingPooledChunks);
            assertTrue(queue.lvProducerChunk().isPooled());
        }
    }

    private static <R extends MpUnboundedXaddVarHandleChunk<R, Integer>> void assertLazyAllocationAndReuse(
        MpUnboundedXaddVarHandleArrayQueue<R, Integer> queue,
        int maxPooledChunks
    )
    {
        final int chunkSize = queue.chunkSize();
        final Set<R> pooledIdentities = Collections.newSetFromMap(new IdentityHashMap<R, Boolean>());
        pooledIdentities.add(queue.lvProducerChunk());

        final int burstItems = (maxPooledChunks - 1) * chunkSize + 1;
        for (int i = 0; i < burstItems; i++)
        {
            assertTrue(queue.offer(i));
        }

        assertEquals(0, queue.remainingPooledChunks);
        assertTrue(queue.freeChunksPool.isEmpty());

        R chunk = queue.lvProducerChunk();
        int liveChunks = 0;
        while (chunk != null)
        {
            assertTrue(chunk.isPooled());
            pooledIdentities.add(chunk);
            liveChunks++;
            chunk = chunk.lvPrev();
        }
        assertEquals(maxPooledChunks, liveChunks);
        assertEquals(maxPooledChunks, pooledIdentities.size());

        for (int i = 0; i < burstItems; i++)
        {
            assertEquals(Integer.valueOf(i), queue.poll());
        }
        assertNull(queue.poll());
        assertEquals(maxPooledChunks - 1, queue.freeChunksPool.size());

        if (maxPooledChunks > 1)
        {
            final int reuseItems = maxPooledChunks * chunkSize - 1;
            for (int i = 0; i < reuseItems; i++)
            {
                assertTrue(queue.offer(i));
            }
            assertEquals(0, queue.remainingPooledChunks);
            assertTrue(queue.freeChunksPool.isEmpty());

            R reused = queue.lvProducerChunk();
            while (reused != null)
            {
                assertTrue(pooledIdentities.contains(reused));
                assertTrue(reused.isPooled());
                reused = reused.lvPrev();
            }

            for (int i = 0; i < reuseItems; i++)
            {
                assertEquals(Integer.valueOf(i), queue.poll());
            }
            assertNull(queue.poll());
        }
    }

    private static <R extends MpUnboundedXaddVarHandleChunk<R, Integer>> void assertExcessChunksUnpooled(
        MpUnboundedXaddVarHandleArrayQueue<R, Integer> queue,
        int maxPooledChunks
    )
    {
        final int chunkSize = queue.chunkSize();
        final int excessChunks = 5;
        final int totalChunks = maxPooledChunks + excessChunks;
        final int totalItems = (totalChunks - 1) * chunkSize + 1;

        for (int i = 0; i < totalItems; i++)
        {
            assertTrue(queue.offer(i));
        }
        assertEquals(0, queue.remainingPooledChunks);

        int pooledCount = 0;
        int unpooledCount = 0;
        R chunk = queue.lvProducerChunk();
        while (chunk != null)
        {
            if (chunk.isPooled())
            {
                pooledCount++;
            }
            else
            {
                unpooledCount++;
            }
            chunk = chunk.lvPrev();
        }
        assertEquals(maxPooledChunks, pooledCount);
        assertEquals(excessChunks, unpooledCount);

        for (int i = 0; i < totalItems; i++)
        {
            assertEquals(Integer.valueOf(i), queue.poll());
        }
        assertNull(queue.poll());

        if (maxPooledChunks == 0)
        {
            assertNull(queue.freeChunksPool);
        }
        else
        {
            assertEquals(maxPooledChunks, queue.freeChunksPool.size());
        }
    }

    private static void assertConcurrentStress(
        final Queue<Integer> queue,
        final int producers,
        final int consumers,
        final int itemsPerProducer
    )
        throws Exception
    {
        final int totalItems = producers * itemsPerProducer;
        final CountDownLatch start = new CountDownLatch(1);
        final AtomicInteger consumed = new AtomicInteger(0);
        final AtomicLong producedSum = new AtomicLong(0);
        final AtomicLong consumedSum = new AtomicLong(0);
        final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();

        Thread[] threads = new Thread[producers + consumers];
        for (int p = 0; p < producers; p++)
        {
            final int producerId = p;
            threads[p] = new Thread(() -> {
                try
                {
                    start.await();
                    long localSum = 0;
                    int base = producerId * itemsPerProducer + 1;
                    for (int i = 0; i < itemsPerProducer; i++)
                    {
                        int v = base + i;
                        queue.offer(v);
                        localSum += v;
                    }
                    producedSum.addAndGet(localSum);
                }
                catch (Throwable t)
                {
                    failure.compareAndSet(null, t);
                }
            });
        }
        for (int c = 0; c < consumers; c++)
        {
            threads[producers + c] = new Thread(() -> {
                try
                {
                    start.await();
                    long localSum = 0;
                    while (consumed.get() < totalItems && failure.get() == null)
                    {
                        Integer v = queue.poll();
                        if (v != null)
                        {
                            localSum += v;
                            consumed.incrementAndGet();
                        }
                        else
                        {
                            Thread.yield();
                        }
                    }
                    consumedSum.addAndGet(localSum);
                }
                catch (Throwable t)
                {
                    failure.compareAndSet(null, t);
                }
            });
        }

        for (Thread t : threads)
        {
            t.start();
        }
        start.countDown();
        for (Thread t : threads)
        {
            t.join(10_000);
            assertFalse("Thread did not finish in time: " + t.getName(), t.isAlive());
        }

        if (failure.get() != null)
        {
            throw new AssertionError("Concurrent stress failed", failure.get());
        }
        assertEquals(totalItems, consumed.get());
        assertEquals(producedSum.get(), consumedSum.get());
        assertTrue(queue.isEmpty());
    }
}
