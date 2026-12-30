package org.jctools.queues;

import org.jctools.queues.atomic.SpscGrowableAtomicArrayQueue;
import org.jctools.queues.atomic.unpadded.SpscGrowableAtomicUnpaddedArrayQueue;
import org.jctools.queues.unpadded.SpscGrowableUnpaddedArrayQueue;
import org.junit.Assert;
import org.junit.Test;

import java.util.Queue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.hamcrest.Matchers.is;

public class QueueSanityTestSpscGrowableExtended
{
    @Test
    public void testSizeNeverExceedCapacity()
    {
        final SpscGrowableArrayQueue<Integer> q = new SpscGrowableArrayQueue<>(8, 16);
        final Integer v = 0;
        final int capacity = q.capacity();
        for (int i = 0; i < capacity; i++)
        {
            Assert.assertTrue(q.offer(v));
        }
        Assert.assertFalse(q.offer(v));
        Assert.assertThat(q.size(), is(capacity));
        for (int i = 0; i < 6; i++)
        {
            Assert.assertEquals(v, q.poll());
        }
        //the consumer is left in the chunk previous the last and biggest one
        Assert.assertThat(q.size(), is(capacity - 6));
        for (int i = 0; i < 6; i++)
        {
            q.offer(v);
        }
        Assert.assertThat(q.size(), is(capacity));
        Assert.assertFalse(q.offer(v));
    }

    @Test(timeout = 60000)
    public void testNoElementLostWhenConsumerEntersMaxBuffer() throws Exception
    {
        testNoElementLostWhenConsumerEntersMaxBuffer(() -> new SpscGrowableArrayQueue<>(8, 16));
        testNoElementLostWhenConsumerEntersMaxBuffer(() -> new SpscGrowableUnpaddedArrayQueue<>(8, 16));
        testNoElementLostWhenConsumerEntersMaxBuffer(() -> new SpscGrowableAtomicArrayQueue<>(8, 16));
        testNoElementLostWhenConsumerEntersMaxBuffer(() -> new SpscGrowableAtomicUnpaddedArrayQueue<>(8, 16));
    }

    /**
     * Each new queue grows to its max size buffer once, with the consumer running close behind the producer. The
     * window in which an element can be lost (the consumer between its index and slot stores, the producer settling
     * in the max size buffer) is hit at most once per queue, so we run many short-lived queues.
     */
    private static void testNoElementLostWhenConsumerEntersMaxBuffer(Supplier<Queue<Integer>> factory)
        throws Exception
    {
        final int elements = 100;
        final AtomicReference<Queue<Integer>> next = new AtomicReference<>();
        final AtomicBoolean stop = new AtomicBoolean();
        final Thread producer = new Thread(() -> {
            while (!stop.get())
            {
                final Queue<Integer> q = next.getAndSet(null);
                if (q == null)
                {
                    Thread.yield();
                    continue;
                }
                for (int i = 0; i < elements && !stop.get();)
                {
                    if (q.offer(i))
                    {
                        i++;
                    }
                }
            }
        });
        producer.start();
        try
        {
            final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            for (int round = 0; round < 100_000 && System.nanoTime() < deadline; round++)
            {
                final Queue<Integer> q = factory.get();
                next.set(q);
                long idleSince = 0;
                for (int expected = 0; expected < elements;)
                {
                    final Integer e = q.poll();
                    if (e == null)
                    {
                        if (idleSince == 0)
                        {
                            idleSince = System.nanoTime();
                        }
                        else if (System.nanoTime() - idleSince > TimeUnit.SECONDS.toNanos(5))
                        {
                            String name = q.getClass().getSimpleName();
                            Assert.fail(name + " round " + round + ": element " + expected + " never arrived");
                        }
                        continue;
                    }
                    idleSince = 0;
                    Assert.assertEquals(q.getClass().getSimpleName() + " round " + round, expected, e.intValue());
                    expected++;
                }
            }
        }
        finally
        {
            stop.set(true);
            producer.join();
        }
    }
}
