package com.vortex.blackjack.economy;

import com.vortex.blackjack.BlackjackPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Bets paid with an item from the player's inventory instead of a Vault balance. Only the 36 storage
 * slots count: what is inside shulker boxes, worn, in the off hand or on the cursor is left alone.
 *
 * Everything here runs on the main thread, like the commands and clicks it serves.
 */
public final class ItemEconomyProvider implements EconomyProvider {
    private final BlackjackPlugin plugin;
    private final CurrencyItem currency;
    private final HeldItemsStore store;
    private final String serialized;

    public ItemEconomyProvider(BlackjackPlugin plugin, CurrencyItem currency, HeldItemsStore store) {
        this.plugin = plugin;
        this.currency = currency;
        this.store = store;
        this.serialized = HeldItemsStore.serialize(currency.create(1));
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public boolean hasEnough(UUID playerUuid, BigDecimal amount) {
        return getBalance(playerUuid).compareTo(amount) >= 0;
    }

    @Override
    public BigDecimal getBalance(UUID playerUuid) {
        Player player = Bukkit.getPlayer(playerUuid);
        if (player == null) {
            return BigDecimal.ZERO;
        }
        long total = 0;
        for (int count : counts(player.getInventory().getStorageContents())) {
            total += count;
        }
        return BigDecimal.valueOf(total);
    }

    /** Takes a stake: the items leave the inventory and are noted as held in the same tick. */
    @Override
    public boolean subtract(UUID playerUuid, BigDecimal amount) {
        Player player = Bukkit.getPlayer(playerUuid);
        int needed = whole(amount);
        if (player == null || player.isDead() || needed <= 0) {
            return false;
        }
        ItemStack[] contents = player.getInventory().getStorageContents();
        int[] take = ItemMath.planTake(counts(contents), needed);
        HeldItems held = store.read(player);
        if (take == null || held == null) {
            return false;
        }
        held.addStake(serialized, needed);
        store.write(player, held);
        for (int slot = 0; slot < take.length; slot++) {
            if (take[slot] == 0) {
                continue;
            }
            if (take[slot] >= contents[slot].getAmount()) {
                player.getInventory().setItem(slot, null);
            } else {
                ItemStack rest = contents[slot].clone();
                rest.setAmount(rest.getAmount() - take[slot]);
                player.getInventory().setItem(slot, rest);
            }
        }
        return true;
    }

    @Override
    public boolean add(UUID playerUuid, BigDecimal amount) {
        return hand(playerUuid, amount, (held, count) -> held.owe(serialized, count));
    }

    @Override
    public boolean refund(UUID playerUuid, BigDecimal amount) {
        return hand(playerUuid, amount, (held, count) -> {
            int missing = count - held.returnStake(count);
            if (missing > 0) {
                plugin.getLogger().severe("A refund of " + count + " was " + missing + " more than the stake held");
            }
        });
    }

    @Override
    public boolean settle(UUID playerUuid, BigDecimal payout) {
        return hand(playerUuid, payout, (held, count) -> held.settle(serialized, count));
    }

    private interface Change {
        void apply(HeldItems held, int count);
    }

    private boolean hand(UUID playerUuid, BigDecimal amount, Change change) {
        Player player = Bukkit.getPlayer(playerUuid);
        int count = whole(amount);
        HeldItems held = player == null || count < 0 ? null : store.read(player);
        if (held == null) {
            return false; // an absent player's stake is in their data and goes back when they join
        }
        change.apply(held, count);
        store.write(player, held);
        store.deliver(player, held);
        if (!held.getOwed().isEmpty() && count > 0) {
            player.sendMessage(plugin.getConfigManager().getMessage(
                player.isDead() ? "items-kept-dead" : "items-kept-full"));
        }
        return true;
    }

    private int[] counts(ItemStack[] contents) {
        int[] counts = new int[contents.length];
        for (int slot = 0; slot < contents.length; slot++) {
            counts[slot] = currency.matches(contents[slot]) ? contents[slot].getAmount() : 0;
        }
        return counts;
    }

    private static int whole(BigDecimal amount) {
        try {
            return amount.intValueExact();
        } catch (ArithmeticException e) {
            return -1;
        }
    }

    @Override
    public String getProviderName() {
        return "items (" + currency.getPluralName() + ")";
    }
}
