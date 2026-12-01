package com.vortex.blackjack.economy;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class ItemMathTest {
    @Test
    void blackjackPaysThreeToTwoInWholeItems() {
        assertEquals(25, ItemMath.blackjackPayout(10, false));
        assertEquals(25, ItemMath.blackjackPayout(10, true));
        assertEquals(2, ItemMath.blackjackPayout(1, false));
        assertEquals(3, ItemMath.blackjackPayout(1, true));
        assertEquals(12, ItemMath.blackjackPayout(5, false));
        assertEquals(13, ItemMath.blackjackPayout(5, true));
    }

    @Test
    void roundingDownIsWhatVaultPaidSoFar() {
        for (int bet = 0; bet <= 10000; bet++) {
            assertEquals((int) (bet * 2.5), ItemMath.blackjackPayout(bet, false));
        }
        assertEquals((int) (Integer.MAX_VALUE * 2.5), ItemMath.blackjackPayout(Integer.MAX_VALUE, false));
    }

    @Test
    void takesExactlyTheAmountOrNothing() {
        assertArrayEquals(new int[]{3, 0, 7, 0}, ItemMath.planTake(new int[]{3, 0, 64, 5}, 10));
        assertArrayEquals(new int[]{3, 0, 64, 5}, ItemMath.planTake(new int[]{3, 0, 64, 5}, 72));
        assertNull(ItemMath.planTake(new int[]{3, 0, 64, 5}, 73));
        assertNull(ItemMath.planTake(new int[0], 1));
    }

    @Test
    void splitsIntoStacks() {
        assertArrayEquals(new int[]{64, 64, 22}, ItemMath.split(150, 64));
        assertArrayEquals(new int[]{64}, ItemMath.split(64, 64));
        assertArrayEquals(new int[]{1, 1, 1}, ItemMath.split(3, 1));
        assertEquals(0, ItemMath.split(0, 64).length);
        assertEquals(1000, Arrays.stream(ItemMath.split(1000, 16)).sum());
    }
}
