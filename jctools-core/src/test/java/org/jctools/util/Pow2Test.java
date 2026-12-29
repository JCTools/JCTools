package org.jctools.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class Pow2Test
{
    static final int MAX_POSITIVE_POW2 = 1 << 30;

    @Test
    public void testAlign()
    {
        assertEquals(4, Pow2.align(2, 4));
        assertEquals(4, Pow2.align(4, 4));
    }

    @Test
    public void testIsPowerOfTwo()
    {
        assertTrue(Pow2.isPowerOfTwo(1));
        assertTrue(Pow2.isPowerOfTwo(2));
        assertTrue(Pow2.isPowerOfTwo(MAX_POSITIVE_POW2));
        assertFalse(Pow2.isPowerOfTwo(0));
        assertFalse(Pow2.isPowerOfTwo(3));
        assertFalse(Pow2.isPowerOfTwo(-2));
        assertFalse(Pow2.isPowerOfTwo(Integer.MIN_VALUE));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testAlignZeroAlignmentException()
    {
        Pow2.align(5, 0);
        fail();
    }

    @Test(expected = IllegalArgumentException.class)
    public void testAlignNegativeAlignmentException()
    {
        Pow2.align(5, Integer.MIN_VALUE);
        fail();
    }

    @Test(expected = IllegalArgumentException.class)
    public void testAlignOverflowException()
    {
        Pow2.align(Long.MAX_VALUE, 8);
        fail();
    }

    @Test
    public void testRound()
    {
        assertEquals(4, Pow2.roundToPowerOfTwo(4));
        assertEquals(4, Pow2.roundToPowerOfTwo(3));
        assertEquals(1, Pow2.roundToPowerOfTwo(0));
        assertEquals(MAX_POSITIVE_POW2, Pow2.roundToPowerOfTwo(MAX_POSITIVE_POW2));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testMaxRoundException()
    {
        Pow2.roundToPowerOfTwo(MAX_POSITIVE_POW2 + 1);
        fail();
    }

    @Test(expected = IllegalArgumentException.class)
    public void testNegativeRoundException()
    {
        Pow2.roundToPowerOfTwo(-1);
        fail();
    }
}
