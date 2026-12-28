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
package org.jctools.jmh.queues;

import org.jctools.queues.MpscUnboundedArrayQueue;
import org.jctools.queues.atomic.MpscUnboundedAtomicArrayQueue;
import org.jctools.queues.atomic.unpadded.MpscUnboundedAtomicUnpaddedArrayQueue;
import org.jctools.queues.unpadded.MpscUnboundedUnpaddedArrayQueue;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.util.Queue;
import java.util.concurrent.TimeUnit;

/**
 * Measures the cost of {@code isEmpty()} on linked array queues in the empty and non-empty states.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
@State(Scope.Thread)
public class LinkedArrayQueueIsEmptyBenchmark
{
    private static final Integer ELEMENT = 1;

    @Param({"MpscUnboundedArrayQueue", "MpscUnboundedAtomicArrayQueue", "MpscUnboundedUnpaddedArrayQueue", "MpscUnboundedAtomicUnpaddedArrayQueue"
    })
    public String queueType;

    private Queue<Integer> emptyQueue;
    private Queue<Integer> nonEmptyQueue;
    private volatile long pIndex;
    private volatile long cIndex;
    private volatile long pIndex1 = 1;

    @Setup
    public void setup()
    {
        emptyQueue = newQueue();
        nonEmptyQueue = newQueue();
        if (!nonEmptyQueue.offer(ELEMENT))
        {
            throw new IllegalStateException("Failed to seed nonEmptyQueue");
        }
    }

    @Benchmark
    public boolean empty()
    {
        return emptyQueue.isEmpty();
    }

    @Benchmark
    public boolean nonEmpty()
    {
        return nonEmptyQueue.isEmpty();
    }

    @Benchmark
    public boolean baselineEmpty()
    {
        return pIndex == cIndex;
    }

    @Benchmark
    public boolean baselineNotEmpty()
    {
        return pIndex1 == cIndex;
    }

    private Queue<Integer> newQueue()
    {
        switch (queueType)
        {
            case "MpscUnboundedArrayQueue":
                return new MpscUnboundedArrayQueue<Integer>(16);
            case "MpscUnboundedAtomicArrayQueue":
                return new MpscUnboundedAtomicArrayQueue<Integer>(16);
            case "MpscUnboundedUnpaddedArrayQueue":
                return new MpscUnboundedUnpaddedArrayQueue<Integer>(16);
            case "MpscUnboundedAtomicUnpaddedArrayQueue":
                return new MpscUnboundedAtomicUnpaddedArrayQueue<Integer>(16);
            default:
                throw new IllegalArgumentException("Unknown queue type: " + queueType);
        }
    }
}
