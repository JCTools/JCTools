package org.jctools.queues.varhandle;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Queue;
import java.util.function.IntFunction;

import org.jctools.queues.OfferIfBelowThresholdTest;
import org.jctools.queues.varhandle.unpadded.MpscBlockingConsumerVarHandleUnpaddedArrayQueue;
import org.jctools.queues.varhandle.unpadded.MpscVarHandleUnpaddedArrayQueue;
import org.junit.runners.Parameterized;

public class OfferIfBelowThresholdVarHandleTest extends OfferIfBelowThresholdTest
{
    public OfferIfBelowThresholdVarHandleTest(IntFunction<Queue<Integer>> factory)
    {
        super(factory);
    }

    @Parameterized.Parameters
    public static Collection<IntFunction<Queue<Integer>>> parameters()
    {
        ArrayList<IntFunction<Queue<Integer>>> list = new ArrayList<>();
        list.add(MpscVarHandleArrayQueue::new);
        list.add(MpscVarHandleUnpaddedArrayQueue::new);
        list.add(MpscBlockingConsumerVarHandleArrayQueue::new);
        list.add(MpscBlockingConsumerVarHandleUnpaddedArrayQueue::new);
        return list;
    }
}
