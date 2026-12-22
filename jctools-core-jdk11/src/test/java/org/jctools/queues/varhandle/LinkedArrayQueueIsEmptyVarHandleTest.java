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

import org.jctools.queues.AbstractLinkedArrayQueueIsEmptyTest;
import org.jctools.queues.varhandle.unpadded.MpscChunkedVarHandleUnpaddedArrayQueue;
import org.jctools.queues.varhandle.unpadded.MpscGrowableVarHandleUnpaddedArrayQueue;
import org.jctools.queues.varhandle.unpadded.MpscUnboundedVarHandleUnpaddedArrayQueue;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Queue;
import java.util.function.Supplier;

@RunWith(Parameterized.class)
public class LinkedArrayQueueIsEmptyVarHandleTest extends AbstractLinkedArrayQueueIsEmptyTest
{
    public LinkedArrayQueueIsEmptyVarHandleTest(String queueName, Supplier<Queue<Integer>> queueFactory)
    {
        super(queueName, queueFactory);
    }

    @Parameterized.Parameters(name = "{0}")
    public static Collection<Object[]> parameters()
    {
        ArrayList<Object[]> list = new ArrayList<Object[]>();
        list.add(params("MpscChunkedVarHandleArrayQueue", () -> new MpscChunkedVarHandleArrayQueue<Integer>(4, 16)));
        list
            .add(params("MpscGrowableVarHandleArrayQueue",
                () -> new MpscGrowableVarHandleArrayQueue<Integer>(4, 16)));
        list.add(params("MpscUnboundedVarHandleArrayQueue", () -> new MpscUnboundedVarHandleArrayQueue<Integer>(4)));
        list
            .add(params("MpscChunkedVarHandleUnpaddedArrayQueue",
                () -> new MpscChunkedVarHandleUnpaddedArrayQueue<Integer>(4, 16)));
        list
            .add(params("MpscGrowableVarHandleUnpaddedArrayQueue",
                () -> new MpscGrowableVarHandleUnpaddedArrayQueue<Integer>(4, 16)));
        list
            .add(params("MpscUnboundedVarHandleUnpaddedArrayQueue",
                () -> new MpscUnboundedVarHandleUnpaddedArrayQueue<Integer>(4)));
        return list;
    }

    private static Object[] params(String name, Supplier<Queue<Integer>> factory)
    {
        return new Object[] {name, factory};
    }
}
