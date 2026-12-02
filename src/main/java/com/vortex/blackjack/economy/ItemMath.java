package com.vortex.blackjack.economy;

/**
 * Whole-number arithmetic behind item bets, kept free of server classes so it can be unit tested.
 */
public final class ItemMath {
    private ItemMath() {
    }

    /**
     * What a natural blackjack pays back in total (stake plus 3:2). An odd bet wins half a unit
     * that can't be paid out, which is dropped unless roundUp is set.
     */
    public static int blackjackPayout(int bet, boolean roundUp) {
        long doubled = bet * 5L + (roundUp ? 1 : 0);
        return (int) Math.min(Integer.MAX_VALUE, doubled / 2);
    }

    /**
     * How many items to take from each slot to collect an amount, or null when there aren't enough.
     */
    public static int[] planTake(int[] available, int amount) {
        int[] take = new int[available.length];
        int left = amount;
        for (int i = 0; i < available.length && left > 0; i++) {
            take[i] = Math.min(available[i], left);
            left -= take[i];
        }
        return left > 0 ? null : take;
    }

    /** Split an amount into stack sizes. */
    public static int[] split(int amount, int maxStack) {
        int[] stacks = new int[(amount + maxStack - 1) / maxStack];
        for (int i = 0; i < stacks.length; i++) {
            stacks[i] = Math.min(maxStack, amount - i * maxStack);
        }
        return stacks;
    }
}
