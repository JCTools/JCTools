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
package org.jctools.queues;

import org.jctools.queues.atomic.MpmcUnboundedXaddAtomicArrayQueue;
import org.jctools.queues.atomic.MpscUnboundedXaddAtomicArrayQueue;
import org.jctools.queues.atomic.unpadded.MpmcUnboundedXaddAtomicUnpaddedArrayQueue;
import org.jctools.queues.atomic.unpadded.MpscUnboundedXaddAtomicUnpaddedArrayQueue;
import org.jctools.queues.unpadded.MpmcUnboundedXaddUnpaddedArrayQueue;
import org.jctools.queues.unpadded.MpscUnboundedXaddUnpaddedArrayQueue;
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

public class MpUnboundedXaddLazyPoolTest
{
    private static final int[] POOL_SIZES = {0, 1, 2, 4, 16};

    @Test
    public void constructorDoesNotPreAllocatePooledChunksMpsc()
    {
        for (int maxPooledChunks : POOL_SIZES)
        {
            assertLazyConstruction(new MpscUnboundedXaddArrayQueue<>(8, maxPooledChunks), maxPooledChunks);
        }
    }

    @Test
    public void constructorDoesNotPreAllocatePooledChunksMpmc()
    {
        for (int maxPooledChunks : POOL_SIZES)
        {
            assertLazyConstruction(new MpmcUnboundedXaddArrayQueue<>(8, maxPooledChunks), maxPooledChunks);
        }
    }

    @Test
    public void lazyAllocationAndReuseUpToMaxPooledChunksMpsc()
    {
        for (int maxPooledChunks : new int[] {1, 2, 4, 16})
        {
            assertLazyAllocationAndReuse(new MpscUnboundedXaddArrayQueue<>(4, maxPooledChunks), maxPooledChunks);
        }
    }

    @Test
    public void lazyAllocationAndReuseUpToMaxPooledChunksMpmc()
    {
        for (int maxPooledChunks : new int[] {1, 2, 4, 16})
        {
            assertLazyAllocationAndReuse(new MpmcUnboundedXaddArrayQueue<>(4, maxPooledChunks), maxPooledChunks);
        }
    }

    @Test
    public void lateBurstGrowsPoolAfterSteadyStateReuseMpsc()
    {
        assertLateBurstGrowsPool(new MpscUnboundedXaddArrayQueue<>(4, 4));
    }

    @Test
    public void lateBurstGrowsPoolAfterSteadyStateReuseMpmc()
    {
        assertLateBurstGrowsPool(new MpmcUnboundedXaddArrayQueue<>(4, 4));
    }

    @Test
    public void excessChunksBeyondMaxPooledAreUnpooledAndDoNotOverflowPoolMpsc()
    {
        for (int maxPooledChunks : POOL_SIZES)
        {
            assertExcessChunksUnpooled(new MpscUnboundedXaddArrayQueue<>(4, maxPooledChunks), maxPooledChunks);
        }
    }

    @Test
    public void excessChunksBeyondMaxPooledAreUnpooledAndDoNotOverflowPoolMpmc()
    {
        for (int maxPooledChunks : POOL_SIZES)
        {
            assertExcessChunksUnpooled(new MpmcUnboundedXaddArrayQueue<>(4, maxPooledChunks), maxPooledChunks);
        }
    }

    @Test
    public void allCoreVariantsWorkAcrossPoolSizes() throws Exception
    {
        for (int maxPooledChunks : POOL_SIZES)
        {
            // Single-threaded burst + drain + reuse across all core variants
            assertFifoBurstAndReuse(new MpscUnboundedXaddArrayQueue<>(4, maxPooledChunks), 4, maxPooledChunks);
            assertFifoBurstAndReuse(new MpmcUnboundedXaddArrayQueue<>(4, maxPooledChunks), 4, maxPooledChunks);
            assertFifoBurstAndReuse(new MpscUnboundedXaddAtomicArrayQueue<>(4, maxPooledChunks), 4, maxPooledChunks);
            assertFifoBurstAndReuse(new MpmcUnboundedXaddAtomicArrayQueue<>(4, maxPooledChunks), 4, maxPooledChunks);
            assertFifoBurstAndReuse(new MpscUnboundedXaddUnpaddedArrayQueue<>(4, maxPooledChunks), 4, maxPooledChunks);
            assertFifoBurstAndReuse(new MpmcUnboundedXaddUnpaddedArrayQueue<>(4, maxPooledChunks), 4, maxPooledChunks);
            assertFifoBurstAndReuse(
                new MpscUnboundedXaddAtomicUnpaddedArrayQueue<>(4, maxPooledChunks),
                4,
                maxPooledChunks);
            assertFifoBurstAndReuse(
                new MpmcUnboundedXaddAtomicUnpaddedArrayQueue<>(4, maxPooledChunks),
                4,
                maxPooledChunks);

            // Concurrent multi-producer (+ multi-consumer for MPMC) stress
            assertConcurrentStress(new MpscUnboundedXaddArrayQueue<>(4, maxPooledChunks), 3, 1, 2000);
            assertConcurrentStress(new MpmcUnboundedXaddArrayQueue<>(4, maxPooledChunks), 3, 2, 2000);
            assertConcurrentStress(new MpscUnboundedXaddAtomicArrayQueue<>(4, maxPooledChunks), 3, 1, 2000);
            assertConcurrentStress(new MpmcUnboundedXaddAtomicArrayQueue<>(4, maxPooledChunks), 3, 2, 2000);
            assertConcurrentStress(new MpscUnboundedXaddUnpaddedArrayQueue<>(4, maxPooledChunks), 3, 1, 2000);
            assertConcurrentStress(new MpmcUnboundedXaddUnpaddedArrayQueue<>(4, maxPooledChunks), 3, 2, 2000);
            assertConcurrentStress(new MpscUnboundedXaddAtomicUnpaddedArrayQueue<>(4, maxPooledChunks), 3, 1, 2000);
            assertConcurrentStress(new MpmcUnboundedXaddAtomicUnpaddedArrayQueue<>(4, maxPooledChunks), 3, 2, 2000);
        }
    }

    private static <R extends MpUnboundedXaddChunk<R, Integer>> void assertLazyConstruction(
        MpUnboundedXaddArrayQueue<R, Integer> queue,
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

    private static <R extends MpUnboundedXaddChunk<R, Integer>> void assertLazyAllocationAndReuse(
        MpUnboundedXaddArrayQueue<R, Integer> queue,
        int maxPooledChunks
    )
    {
        final int chunkSize = queue.chunkSize();
        final Set<R> pooledIdentities = Collections.newSetFromMap(new IdentityHashMap<R, Boolean>());
        pooledIdentities.add(queue.lvProducerChunk());

        // Offer enough items to allocate chunks 0 .. maxPooledChunks - 1 concurrently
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
            assertTrue("Expected pooled chunk at index " + chunk.lvIndex(), chunk.isPooled());
            pooledIdentities.add(chunk);
            liveChunks++;
            chunk = chunk.lvPrev();
        }
        assertEquals(maxPooledChunks, liveChunks);
        assertEquals(maxPooledChunks, pooledIdentities.size());

        // Drain all items: chunks 0 .. maxPooledChunks - 2 are returned to freeChunksPool
        for (int i = 0; i < burstItems; i++)
        {
            assertEquals(Integer.valueOf(i), queue.poll());
        }
        assertNull(queue.poll());
        assertEquals(maxPooledChunks - 1, queue.freeChunksPool.size());

        // Second burst of maxPooledChunks chunks must reuse the exact same chunk instances
        if (maxPooledChunks > 1)
        {
            // Active chunk has (chunkSize - 1) remaining slots; adding (maxPooledChunks - 1) * chunkSize
            // fills the active chunk and appends exactly (maxPooledChunks - 1) chunks from freeChunksPool.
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
                assertTrue("Expected reused pooled chunk", pooledIdentities.contains(reused));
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

    private static <R extends MpUnboundedXaddChunk<R, Integer>> void assertLateBurstGrowsPool(
        MpUnboundedXaddArrayQueue<R, Integer> queue
    )
    {
        final int chunkSize = queue.chunkSize();
        assertEquals(3, queue.remainingPooledChunks);

        // Ping-pong across 2 chunks for 10 rounds so chunkIndex >> maxPooledChunks (4)
        for (int round = 0; round < 10; round++)
        {
            for (int i = 0; i < chunkSize; i++)
            {
                assertTrue(queue.offer(round * chunkSize + i));
            }
            for (int i = 0; i < chunkSize; i++)
            {
                assertEquals(Integer.valueOf(round * chunkSize + i), queue.poll());
            }
        }
        // Only 2 chunks were ever needed concurrently (chunk 0 + 1 more), so 2 pooled slots remain!
        assertEquals(2, queue.remainingPooledChunks);

        // consumerChunk is still on the previous (fully drained) chunk 9 until the first element of chunk 10
        // is polled; offering 3 * chunkSize items appends chunks 10, 11, 12 for 4 concurrent live chunks total.
        final int burstItems = 3 * chunkSize;
        for (int i = 0; i < burstItems; i++)
        {
            assertTrue(queue.offer(i));
        }
        assertEquals(0, queue.remainingPooledChunks);
        assertTrue(queue.freeChunksPool.isEmpty());

        R chunk = queue.lvProducerChunk();
        int pooledCount = 0;
        while (chunk != null)
        {
            assertTrue("Expected lazily allocated pooled chunk at index " + chunk.lvIndex(), chunk.isPooled());
            pooledCount++;
            chunk = chunk.lvPrev();
        }
        assertEquals(4, pooledCount);

        for (int i = 0; i < burstItems; i++)
        {
            assertEquals(Integer.valueOf(i), queue.poll());
        }
        assertNull(queue.poll());
        assertEquals(3, queue.freeChunksPool.size());
    }

    private static <R extends MpUnboundedXaddChunk<R, Integer>> void assertExcessChunksUnpooled(
        MpUnboundedXaddArrayQueue<R, Integer> queue,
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

        // Drain all items: active tail chunk is unpooled, so ALL maxPooledChunks pooled chunks
        // must have been returned to freeChunksPool without overflowing it.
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

        // Subsequent offer/poll burst continues cleanly using pooled chunks
        final int followupItems = (maxPooledChunks + 2) * chunkSize;
        for (int i = 0; i < followupItems; i++)
        {
            assertTrue(queue.offer(i));
        }
        for (int i = 0; i < followupItems; i++)
        {
            assertEquals(Integer.valueOf(i), queue.poll());
        }
        assertNull(queue.poll());
    }

    private static void assertFifoBurstAndReuse(Queue<Integer> queue, int chunkSize, int maxPooledChunks)
    {
        final int items = (maxPooledChunks + 6) * chunkSize + 3;
        for (int round = 0; round < 3; round++)
        {
            for (int i = 0; i < items; i++)
            {
                assertTrue(queue.offer(round * items + i));
            }
            for (int i = 0; i < items; i++)
            {
                assertEquals(Integer.valueOf(round * items + i), queue.poll());
            }
            assertNull(queue.poll());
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
