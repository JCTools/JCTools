package org.jctools.queues;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Queue;
import java.util.function.IntFunction;

import org.jctools.queues.atomic.MpscAtomicArrayQueue;
import org.jctools.queues.atomic.MpscBlockingConsumerAtomicArrayQueue;
import org.jctools.queues.atomic.unpadded.MpscAtomicUnpaddedArrayQueue;
import org.jctools.queues.atomic.unpadded.MpscBlockingConsumerAtomicUnpaddedArrayQueue;
import org.jctools.queues.unpadded.MpscBlockingConsumerUnpaddedArrayQueue;
import org.jctools.queues.unpadded.MpscUnpaddedArrayQueue;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

@RunWith(Parameterized.class)
public class OfferIfBelowThresholdTest
{
    private final IntFunction<Queue<Integer>> factory;

    public OfferIfBelowThresholdTest(IntFunction<Queue<Integer>> factory)
    {
        this.factory = factory;
    }

    @Parameterized.Parameters
    public static Collection<IntFunction<Queue<Integer>>> parameters()
    {
        ArrayList<IntFunction<Queue<Integer>>> list = new ArrayList<>();
        list.add(MpscArrayQueue::new);
        list.add(MpscUnpaddedArrayQueue::new);
        list.add(MpscAtomicArrayQueue::new);
        list.add(MpscAtomicUnpaddedArrayQueue::new);
        list.add(MpscBlockingConsumerArrayQueue::new);
        list.add(MpscBlockingConsumerUnpaddedArrayQueue::new);
        list.add(MpscBlockingConsumerAtomicArrayQueue::new);
        list.add(MpscBlockingConsumerAtomicUnpaddedArrayQueue::new);
        return list;
    }

    private static boolean offerIfBelowThreshold(Queue<Integer> queue, int e, int threshold)
    {
        return ((OfferIfBelowThreshold<Integer>) queue).offerIfBelowThreshold(e, threshold);
    }

    @Test
    public void testOfferWithThreshold()
    {
        Queue<Integer> queue = factory.apply(16);
        int i;
        for (i = 0; i < 8; ++i)
        {
            //Offers succeed because current size is below the HWM.
            Assert.assertTrue(offerIfBelowThreshold(queue, i, 8));
        }
        //Not anymore, our offer got rejected.
        Assert.assertFalse(offerIfBelowThreshold(queue, i, 8));
        Assert.assertFalse(offerIfBelowThreshold(queue, i, 7));
        Assert.assertFalse(offerIfBelowThreshold(queue, i, 1));
        Assert.assertFalse(offerIfBelowThreshold(queue, i, 0));

        //Also, the threshold is dynamic and different levels can be set for
        //different task priorities.
        Assert.assertTrue(offerIfBelowThreshold(queue, i, 9));
        Assert.assertTrue(offerIfBelowThreshold(queue, i, 16));
    }
}
