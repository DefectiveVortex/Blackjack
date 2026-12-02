package com.vortex.blackjack.economy;

import com.vortex.blackjack.BlackjackPlugin;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Keeps a player's {@link HeldItems} in their own persistent data and hands over what is owed.
 *
 * Persistent data is saved in the player file together with the inventory. Taking items and noting
 * the stake therefore reach the disk together or not at all, so a crash can neither lose a stake nor
 * give it back on top of items the rollback already restored.
 *
 * Runs whatever the currency is: a server switched back to Vault still has to return old stakes.
 */
public final class HeldItemsStore implements Listener {
    /** Plugins that load inventories from a database replace them shortly after joining. */
    private static final long JOIN_DELAY_MS = 3000;
    private static final long DELIVERY_PERIOD_TICKS = 40L;

    private final BlackjackPlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, Long> waiting = new HashMap<>(); // player -> deliver no earlier than

    public HeldItemsStore(BlackjackPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "held_items");
    }

    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::deliverWaiting, DELIVERY_PERIOD_TICKS, DELIVERY_PERIOD_TICKS);
        for (Player player : Bukkit.getOnlinePlayers()) {
            recover(player);
        }
    }

    /** null when the stored data can't be read; nothing may be taken or overwritten then. */
    HeldItems read(Player player) {
        String data = player.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        try {
            return HeldItems.decode(data);
        } catch (InvalidConfigurationException | ArithmeticException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not read the items held for " + player.getName(), e);
            return null;
        }
    }

    void write(Player player, HeldItems held) {
        if (held.isEmpty()) {
            player.getPersistentDataContainer().remove(key);
        } else {
            player.getPersistentDataContainer().set(key, PersistentDataType.STRING, held.encode());
        }
    }

    /** Hand over what fits; the rest stays held until there is room. */
    void deliver(Player player, HeldItems held) {
        boolean leftover = false;
        if (player.isDead()) {
            leftover = !held.getOwed().isEmpty(); // respawning clears the inventory
        } else {
            for (Map.Entry<String, Integer> entry : new HashMap<>(held.getOwed()).entrySet()) {
                leftover |= !deliver(player, held, entry.getKey(), entry.getValue());
            }
        }
        if (leftover) {
            waiting.putIfAbsent(player.getUniqueId(), 0L);
        } else {
            waiting.remove(player.getUniqueId());
        }
    }

    private boolean deliver(Player player, HeldItems held, String serialized, int amount) {
        ItemStack item = deserialize(serialized);
        if (item == null) {
            plugin.getLogger().severe("Could not rebuild an item held for " + player.getName() + "; keeping it: " + serialized);
            return false;
        }
        for (int size : ItemMath.split(amount, Math.max(1, item.getMaxStackSize()))) {
            ItemStack stack = item.clone();
            stack.setAmount(size);
            int rejected = 0;
            for (ItemStack rest : player.getInventory().addItem(stack).values()) {
                rejected += rest.getAmount();
            }
            held.delivered(serialized, size - rejected);
            write(player, held);
            if (rejected > 0) {
                return false;
            }
        }
        return true;
    }

    /** A stake found while its owner isn't in a round is from a round the server didn't finish. */
    private void recover(Player player) {
        HeldItems held = read(player);
        if (held == null || held.isEmpty()) {
            return;
        }
        int returned = held.returnStake();
        write(player, held);
        waiting.put(player.getUniqueId(), System.currentTimeMillis() + JOIN_DELAY_MS);
        if (returned > 0) {
            plugin.getLogger().info("Returning an unfinished bet of " + returned + " to " + player.getName());
        }
    }

    private void deliverWaiting() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> entry : new HashMap<>(waiting).entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                waiting.remove(entry.getKey());
            } else if (now >= entry.getValue() && !player.isDead()) {
                HeldItems held = read(player);
                if (held == null) {
                    waiting.remove(entry.getKey());
                    continue;
                }
                boolean owedBefore = !held.getOwed().isEmpty();
                deliver(player, held);
                if (owedBefore && held.getOwed().isEmpty()) {
                    player.sendMessage(plugin.getConfigManager().getMessage("items-delivered"));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        recover(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        waiting.remove(event.getPlayer().getUniqueId());
    }

    static String serialize(ItemStack item) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("item", item);
        return yaml.saveToString();
    }

    private static ItemStack deserialize(String data) {
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(data);
            return yaml.getItemStack("item");
        } catch (InvalidConfigurationException e) {
            return null;
        }
    }
}
