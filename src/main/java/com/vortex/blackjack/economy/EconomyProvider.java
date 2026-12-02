package com.vortex.blackjack.economy;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Interface for economy operations to allow different economy plugin support
 */
public interface EconomyProvider {
    /**
     * Whether the provider is ready to service economy requests.
     */
    boolean isAvailable();
    
    /**
     * Check if a player has enough money
     */
    boolean hasEnough(UUID playerUuid, BigDecimal amount);
    
    /**
     * Add money to a player's account
     */
    boolean add(UUID playerUuid, BigDecimal amount);
    
    /**
     * Subtract money from a player's account
     */
    boolean subtract(UUID playerUuid, BigDecimal amount);
    
    /**
     * Give back a stake (or part of one) taken with subtract, because the bet was lowered or voided
     */
    default boolean refund(UUID playerUuid, BigDecimal amount) {
        return add(playerUuid, amount);
    }
    
    /**
     * End a decided bet whose stake was taken with subtract, paying out the total (0 for a loss)
     */
    default boolean settle(UUID playerUuid, BigDecimal payout) {
        return payout.signum() == 0 || add(playerUuid, payout);
    }
    
    /**
     * Get a player's balance
     */
    BigDecimal getBalance(UUID playerUuid);
    
    /**
     * Get the name of the economy provider
     */
    String getProviderName();
}
