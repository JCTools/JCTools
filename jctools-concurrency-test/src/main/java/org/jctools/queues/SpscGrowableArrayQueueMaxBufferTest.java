package org.jctools.queues;

import java.util.Queue;

import org.jctools.queues.atomic.SpscGrowableAtomicArrayQueue;
import org.openjdk.jcstress.annotations.Actor;
import org.openjdk.jcstress.annotations.Arbiter;
import org.openjdk.jcstress.annotations.JCStressTest;
import org.openjdk.jcstress.annotations.Outcome;
import org.openjdk.jcstress.annotations.State;
import org.openjdk.jcstress.infra.results.II_Result;

import static org.openjdk.jcstress.annotations.Expect.ACCEPTABLE;
import static org.openjdk.jcstress.annotations.Expect.FORBIDDEN;

/**
 * The producer of a growable queue settles in its max size buffer while the consumer takes one element. The
 * producer writes without checking slots once settled, so a slot the consumer has not freed yet must never be
 * treated as free.
 * <p>
 * Setup: a (8, 16) queue holding 0..15, of which the consumer has taken 0..7. The consumer then takes 8 while the
 * producer offers 16..24 (24 is accepted only if the consumer has taken 8). Afterwards the queue must hold every
 * accepted element, in order.
 * <p>
 * Result: r1 is the number of elements accepted, r2 is 1 if the consumer got 8 and the queue then drained
 * 9, 10, ... in order with nothing missing, and 0 otherwise.
 */
public class SpscGrowableArrayQueueMaxBufferTest
{
    static Queue<Integer> setUp(Queue<Integer> queue)
    {
        for (int i = 0; i < 16; i++)
        {
            if (!queue.offer(i))
            {
                throw new IllegalStateException("setup offer " + i + " refused");
            }
        }
        for (int i = 0; i < 8; i++)
        {
            queue.poll();
        }
        return queue;
    }

    static int offer(Queue<Integer> queue)
    {
        int accepted = 0;
        for (int i = 16; i <= 24; i++)
        {
            if (queue.offer(i))
            {
                accepted++;
            }
        }
        return accepted;
    }

    static int check(Queue<Integer> queue, Integer polled, int accepted)
    {
        if (polled == null || polled != 8)
        {
            return 0;
        }
        int expected = 9;
        int last = 15 + accepted;
        Integer e;
        while ((e = queue.poll()) != null)
        {
            if (e != expected)
            {
                return 0;
            }
            expected++;
        }
        return expected == last + 1 && queue.isEmpty() ? 1 : 0;
    }

    @JCStressTest
    @Outcome(id = {"8, 1", "9, 1"}, expect = ACCEPTABLE, desc = "Every accepted element drained, in order.")
    @Outcome(expect = FORBIDDEN, desc = "An element was lost or reordered.")
    @State
    public static class Unsafe
    {
        private final Queue<Integer> queue = setUp(new SpscGrowableArrayQueue<Integer>(8, 16));
        private Integer polled;
        private int accepted;

        @Actor
        public void consumer()
        {
            polled = queue.poll();
        }

        @Actor
        public void producer()
        {
            accepted = offer(queue);
        }

        @Arbiter
        public void arbiter(II_Result r)
        {
            r.r1 = accepted;
            r.r2 = check(queue, polled, accepted);
        }
    }

    @JCStressTest
    @Outcome(id = {"8, 1", "9, 1"}, expect = ACCEPTABLE, desc = "Every accepted element drained, in order.")
    @Outcome(expect = FORBIDDEN, desc = "An element was lost or reordered.")
    @State
    public static class Atomic
    {
        private final Queue<Integer> queue = setUp(new SpscGrowableAtomicArrayQueue<Integer>(8, 16));
        private Integer polled;
        private int accepted;

        @Actor
        public void consumer()
        {
            polled = queue.poll();
        }

        @Actor
        public void producer()
        {
            accepted = offer(queue);
        }

        @Arbiter
        public void arbiter(II_Result r)
        {
            r.r1 = accepted;
            r.r2 = check(queue, polled, accepted);
        }
    }
}
