package com.vortex.blackjack.economy;

import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HeldItemsTest {
    private static final String DIAMOND = "item:\n  ==: org.bukkit.inventory.ItemStack\n  type: DIAMOND\n";
    private static final String EMERALD = "emerald";

    @Test
    void aWinReplacesTheStakeWithThePayout() {
        HeldItems held = new HeldItems();
        held.addStake(DIAMOND, 10);
        held.settle(DIAMOND, 20);
        assertEquals(0, held.getStake());
        assertEquals(Map.of(DIAMOND, 20), held.getOwed());
    }

    @Test
    void aLossLeavesNothing() {
        HeldItems held = new HeldItems();
        held.addStake(DIAMOND, 10);
        held.addStake(DIAMOND, 10); // double down
        held.settle(DIAMOND, 0);
        assertTrue(held.isEmpty());
    }

    @Test
    void aRefundNeverReturnsMoreThanIsHeld() {
        HeldItems held = new HeldItems();
        held.addStake(DIAMOND, 10);
        assertEquals(4, held.returnStake(4));
        assertEquals(6, held.returnStake(10));
        assertEquals(0, held.returnStake(10));
        assertEquals(Map.of(DIAMOND, 10), held.getOwed());
    }

    @Test
    void aStakeFromAnotherCurrencyGoesBackAsThatItem() {
        HeldItems held = new HeldItems();
        held.addStake(EMERALD, 5);
        held.addStake(DIAMOND, 3);
        assertEquals(3, held.getStake());
        assertEquals(Map.of(EMERALD, 5), held.getOwed());
    }

    @Test
    void partialDeliveryKeepsTheRest() {
        HeldItems held = new HeldItems();
        held.owe(DIAMOND, 100);
        held.delivered(DIAMOND, 64);
        assertEquals(Map.of(DIAMOND, 36), held.getOwed());
        held.delivered(DIAMOND, 36);
        assertTrue(held.isEmpty());
    }

    @Test
    void survivesSavingAndLoading() throws InvalidConfigurationException {
        HeldItems held = new HeldItems();
        held.addStake(DIAMOND, 7);
        held.owe(DIAMOND, 70);
        held.owe(EMERALD, 2);
        HeldItems loaded = HeldItems.decode(held.encode());
        assertEquals(7, loaded.getStake());
        assertEquals(Map.of(DIAMOND, 70, EMERALD, 2), loaded.getOwed());
        loaded.returnStake();
        assertEquals(Map.of(DIAMOND, 77, EMERALD, 2), loaded.getOwed());
    }

    @Test
    void nothingStoredIsEmptyAndDamagedDataIsRefused() throws InvalidConfigurationException {
        assertTrue(HeldItems.decode(null).isEmpty());
        assertTrue(HeldItems.decode("").isEmpty());
        assertThrows(InvalidConfigurationException.class, () -> HeldItems.decode("stake: [1"));
    }
}
