package com.vortex.blackjack.economy;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The currency items the plugin holds for one player: the stake of the bet being played, and
 * whatever is owed to them but not handed over yet. Items are identified by their serialized form,
 * so a stake still comes back as the right item after the server's currency was changed.
 *
 * This is stored on the player (see {@link HeldItemsStore}), in the same file as their inventory.
 */
public final class HeldItems {
    private int stake;
    private String stakeItem = "";
    private final Map<String, Integer> owed = new LinkedHashMap<>();

    public int getStake() {
        return stake;
    }

    public Map<String, Integer> getOwed() {
        return owed;
    }

    public boolean isEmpty() {
        return stake == 0 && owed.isEmpty();
    }

    public void addStake(String item, int amount) {
        if (stake > 0 && !stakeItem.equals(item)) {
            returnStake(); // left from before the currency was changed
        }
        stakeItem = item;
        stake = Math.addExact(stake, amount);
    }

    /** Part of the stake goes back to the player. Never more than is actually held. */
    public int returnStake(int amount) {
        int returned = Math.min(amount, stake);
        stake -= returned;
        owe(stakeItem, returned);
        return returned;
    }

    /** The whole stake goes back to the player. */
    public int returnStake() {
        return returnStake(stake);
    }

    /** The bet is decided: the stake is gone and the payout (0 for a loss) is owed instead. */
    public void settle(String item, int payout) {
        stake = 0;
        owe(item, payout);
    }

    public void owe(String item, int amount) {
        if (amount > 0) {
            owed.merge(item, amount, Math::addExact);
        }
    }

    public void delivered(String item, int amount) {
        owed.computeIfPresent(item, (key, have) -> have > amount ? have - amount : null);
    }

    public String encode() {
        YamlConfiguration yaml = new YamlConfiguration();
        if (stake > 0) {
            yaml.set("stake.amount", stake);
            yaml.set("stake.item", stakeItem);
        }
        int i = 0;
        for (Map.Entry<String, Integer> entry : owed.entrySet()) {
            yaml.set("owed." + i + ".amount", entry.getValue());
            yaml.set("owed." + i + ".item", entry.getKey());
            i++;
        }
        return yaml.saveToString();
    }

    public static HeldItems decode(String data) throws InvalidConfigurationException {
        HeldItems held = new HeldItems();
        if (data == null || data.isBlank()) {
            return held;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(data);
        held.stake = Math.max(0, yaml.getInt("stake.amount"));
        held.stakeItem = yaml.getString("stake.item", "");
        ConfigurationSection section = yaml.getConfigurationSection("owed");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                held.owe(section.getString(key + ".item", ""), section.getInt(key + ".amount"));
            }
        }
        return held;
    }
}
