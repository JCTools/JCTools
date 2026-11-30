package org.jctools.queues.varhandle;

import org.jctools.queues.varhandle.unpadded.MpscVarHandleUnpaddedArrayQueue;
import org.junit.Assert;
import org.junit.Test;

public class MpscVarHandleArrayQueueOfferWithThresholdTest
{
    @Test
    public void testOfferWithThresholdAboveCapacity()
    {
        final MpscVarHandleArrayQueue<Integer> q = new MpscVarHandleArrayQueue<Integer>(4);
        int i;
        for (i = 0; i < 4; ++i)
        {
            Assert.assertTrue(q.offerIfBelowThreshold(i, 8));
        }
        // The queue is full: a threshold above the capacity must not overwrite elements not consumed yet.
        Assert.assertFalse(q.offerIfBelowThreshold(i, 8));
        Assert.assertFalse(q.offerIfBelowThreshold(i, Integer.MAX_VALUE));
        Assert.assertEquals(4, q.size());
        for (i = 0; i < 4; ++i)
        {
            Assert.assertEquals(Integer.valueOf(i), q.poll());
        }
        Assert.assertNull(q.poll());
    }

    @Test
    public void testOfferWithThresholdAboveCapacityUnpadded()
    {
        final MpscVarHandleUnpaddedArrayQueue<Integer> q = new MpscVarHandleUnpaddedArrayQueue<Integer>(4);
        int i;
        for (i = 0; i < 4; ++i)
        {
            Assert.assertTrue(q.offerIfBelowThreshold(i, 8));
        }
        Assert.assertFalse(q.offerIfBelowThreshold(i, 8));
        Assert.assertFalse(q.offerIfBelowThreshold(i, Integer.MAX_VALUE));
        Assert.assertEquals(4, q.size());
        for (i = 0; i < 4; ++i)
        {
            Assert.assertEquals(Integer.valueOf(i), q.poll());
        }
        Assert.assertNull(q.poll());
    }
}
