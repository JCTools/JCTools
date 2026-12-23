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

import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Queue;
import java.util.function.Supplier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Covers the linked array queue {@code isEmpty()} implementations, including the resize-in-progress state where the
 * producer index has its lowest bit set. Concrete tests supply the queue types for a given implementation variant.
 */
public abstract class AbstractLinkedArrayQueueIsEmptyTest
{
    private static final Integer ELEMENT = 1;

    private final String queueName;
    private final Supplier<Queue<Integer>> queueFactory;

    private Queue<Integer> queue;

    protected AbstractLinkedArrayQueueIsEmptyTest(String queueName, Supplier<Queue<Integer>> queueFactory)
    {
        this.queueName = queueName;
        this.queueFactory = queueFactory;
    }

    @Before
    public void setUp()
    {
        queue = queueFactory.get();
    }

    @Test
    public void emptyQueueIsEmpty()
    {
        assertTrue(queueName + " should be empty", queue.isEmpty());
    }

    @Test
    public void nonEmptyQueueIsNotEmpty()
    {
        assertTrue(queueName + " should accept an element", queue.offer(ELEMENT));
        assertFalse(queueName + " should not be empty after offer", queue.isEmpty());
        assertEquals(queueName + " should return the offered element", ELEMENT, queue.poll());
        assertTrue(queueName + " should be empty after poll", queue.isEmpty());
    }

    @Test
    public void resizeInProgressAtConsumerIndexIsEmpty()
    {
        setConsumerIndex(2);
        setProducerIndex(3);
        assertTrue(queueName + " should be empty during resize at consumer index", queue.isEmpty());
    }

    @Test
    public void resizeInProgressBehindConsumerIndexIsNotEmpty()
    {
        setConsumerIndex(2);
        setProducerIndex(5);
        assertFalse(queueName + " should not be empty during resize behind consumer index", queue.isEmpty());
    }

    @Test
    public void resizeInProgressAheadOfConsumerIndexIsNotEmpty()
    {
        setConsumerIndex(0);
        setProducerIndex(3);
        assertFalse(queueName + " should not be empty during resize ahead of consumer index", queue.isEmpty());
    }

    @Test
    public void resizeInProgressBeforeCounterWrapIsEmpty()
    {
        setConsumerIndex(Long.MAX_VALUE - 1);
        setProducerIndex(Long.MAX_VALUE);
        assertTrue(queueName + " should be empty during resize before counter wrap", queue.isEmpty());
    }

    @Test
    public void resizeInProgressAtNegativeIndexIsEmpty()
    {
        setConsumerIndex(-2);
        setProducerIndex(-1);
        assertTrue(queueName + " should be empty during resize at negative index", queue.isEmpty());
    }

    @Test
    public void resizeInProgressAfterCounterWrapIsEmpty()
    {
        setConsumerIndex(Long.MIN_VALUE);
        setProducerIndex(Long.MIN_VALUE + 1);
        assertTrue(queueName + " should be empty during resize after counter wrap", queue.isEmpty());
    }

    @Test
    public void nonEmptyAcrossCounterWrap()
    {
        setConsumerIndex(Long.MAX_VALUE - 1);
        setProducerIndex(Long.MIN_VALUE);
        assertFalse(queueName + " should not be empty across counter wrap", queue.isEmpty());
    }

    @Test
    public void resizeInProgressAcrossCounterWrapIsNotEmpty()
    {
        setConsumerIndex(Long.MAX_VALUE - 1);
        setProducerIndex(Long.MIN_VALUE + 1);
        assertFalse(queueName + " should not be empty during resize across counter wrap", queue.isEmpty());
    }

    @Test
    public void emptyWithoutResizeInProgress()
    {
        setConsumerIndex(2);
        setProducerIndex(2);
        assertTrue(queueName + " should be empty without resize in progress", queue.isEmpty());
    }

    @Test
    public void nonEmptyWithoutResizeInProgress()
    {
        setConsumerIndex(2);
        setProducerIndex(4);
        assertFalse(queueName + " should not be empty without resize in progress", queue.isEmpty());
    }

    private void setConsumerIndex(long value)
    {
        setIndex("consumerIndex", value);
    }

    private void setProducerIndex(long value)
    {
        setIndex("producerIndex", value);
    }

    private void setIndex(String fieldName, long value)
    {
        Class<?> type = queue.getClass();
        while (type != null)
        {
            try
            {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.setLong(queue, value);
                return;
            }
            catch (NoSuchFieldException e)
            {
                type = type.getSuperclass();
            }
            catch (IllegalAccessException e)
            {
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("Unable to find field " + fieldName + " on " + queue.getClass());
    }
}
