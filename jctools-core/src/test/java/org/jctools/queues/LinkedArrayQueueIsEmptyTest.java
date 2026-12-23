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

import org.jctools.queues.atomic.MpscChunkedAtomicArrayQueue;
import org.jctools.queues.atomic.MpscGrowableAtomicArrayQueue;
import org.jctools.queues.atomic.MpscUnboundedAtomicArrayQueue;
import org.jctools.queues.atomic.unpadded.MpscChunkedAtomicUnpaddedArrayQueue;
import org.jctools.queues.atomic.unpadded.MpscGrowableAtomicUnpaddedArrayQueue;
import org.jctools.queues.atomic.unpadded.MpscUnboundedAtomicUnpaddedArrayQueue;
import org.jctools.queues.unpadded.MpscChunkedUnpaddedArrayQueue;
import org.jctools.queues.unpadded.MpscGrowableUnpaddedArrayQueue;
import org.jctools.queues.unpadded.MpscUnboundedUnpaddedArrayQueue;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Queue;
import java.util.function.Supplier;

@RunWith(Parameterized.class)
public class LinkedArrayQueueIsEmptyTest extends AbstractLinkedArrayQueueIsEmptyTest
{
    public LinkedArrayQueueIsEmptyTest(String queueName, Supplier<Queue<Integer>> queueFactory)
    {
        super(queueName, queueFactory);
    }

    @Parameterized.Parameters(name = "{0}")
    public static Collection<Object[]> parameters()
    {
        ArrayList<Object[]> list = new ArrayList<Object[]>();
        addChunkedAndGrowable(list);
        addUnbounded(list);
        return list;
    }

    private static void addChunkedAndGrowable(ArrayList<Object[]> list)
    {
        list.add(params("MpscChunkedArrayQueue", () -> new MpscChunkedArrayQueue<Integer>(4, 16)));
        list.add(params("MpscChunkedAtomicArrayQueue", () -> new MpscChunkedAtomicArrayQueue<Integer>(4, 16)));
        list.add(params("MpscChunkedUnpaddedArrayQueue", () -> new MpscChunkedUnpaddedArrayQueue<Integer>(4, 16)));
        list
            .add(params("MpscChunkedAtomicUnpaddedArrayQueue",
                () -> new MpscChunkedAtomicUnpaddedArrayQueue<Integer>(4, 16)));

        list.add(params("MpscGrowableArrayQueue", () -> new MpscGrowableArrayQueue<Integer>(4, 16)));
        list.add(params("MpscGrowableAtomicArrayQueue", () -> new MpscGrowableAtomicArrayQueue<Integer>(4, 16)));
        list.add(params("MpscGrowableUnpaddedArrayQueue", () -> new MpscGrowableUnpaddedArrayQueue<Integer>(4, 16)));
        list
            .add(params("MpscGrowableAtomicUnpaddedArrayQueue",
                () -> new MpscGrowableAtomicUnpaddedArrayQueue<Integer>(4, 16)));
    }

    private static void addUnbounded(ArrayList<Object[]> list)
    {
        list.add(params("MpscUnboundedArrayQueue", () -> new MpscUnboundedArrayQueue<Integer>(4)));
        list.add(params("MpscUnboundedAtomicArrayQueue", () -> new MpscUnboundedAtomicArrayQueue<Integer>(4)));
        list.add(params("MpscUnboundedUnpaddedArrayQueue", () -> new MpscUnboundedUnpaddedArrayQueue<Integer>(4)));
        list
            .add(params("MpscUnboundedAtomicUnpaddedArrayQueue",
                () -> new MpscUnboundedAtomicUnpaddedArrayQueue<Integer>(4)));
    }

    private static Object[] params(String name, Supplier<Queue<Integer>> factory)
    {
        return new Object[] {name, factory};
    }
}
