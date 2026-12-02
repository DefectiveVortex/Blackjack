package com.vortex.blackjack.economy;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The item bets are paid with when config.yml says currency: item.
 *
 * Matching is strict on purpose. Won items are built from the configuration, so anything carrying
 * data the configuration doesn't describe (enchantments, a name, shulker contents, damage) would
 * come back as something else. Such items are simply not money.
 */
public final class CurrencyItem {
    private final Material material;
    private final String name;
    private final List<String> lore;
    private final int customModelData;
    private final String singular;
    private final String plural;

    private CurrencyItem(Material material, String name, List<String> lore, int customModelData,
                         String singular, String plural) {
        this.material = material;
        this.name = name;
        this.lore = lore;
        this.customModelData = customModelData;
        this.singular = singular;
        this.plural = plural;
    }

    /**
     * Read the item-currency section.
     *
     * @throws IllegalArgumentException when the material isn't an item
     */
    public static CurrencyItem fromConfig(ConfigurationSection section) {
        String materialName = section == null ? "DIAMOND" : section.getString("material", "DIAMOND");
        Material material = Material.matchMaterial(materialName == null ? "" : materialName);
        if (material == null || material.isAir() || !material.isItem()) {
            throw new IllegalArgumentException("item-currency.material '" + materialName + "' is not an item");
        }
        String name = color(section == null ? "" : section.getString("name", ""));
        List<String> lore = new ArrayList<>();
        if (section != null) {
            section.getStringList("lore").forEach(line -> lore.add(color(line)));
        }
        int customModelData = section == null ? 0 : section.getInt("custom-model-data", 0);

        String plain = ChatColor.stripColor(name).trim();
        String singular = section == null ? "" : section.getString("singular", "").trim();
        String plural = section == null ? "" : section.getString("plural", "").trim();
        if (singular.isEmpty()) {
            singular = plain.isEmpty() ? material.getKey().getKey().replace('_', ' ').toLowerCase(Locale.ROOT) : plain;
            if (plural.isEmpty()) {
                plural = singular.endsWith("s") ? singular : singular + "s";
            }
        }
        if (plural.isEmpty()) {
            plural = singular;
        }
        return new CurrencyItem(material, name, lore, customModelData, singular, plural);
    }

    private static String color(String text) {
        return text == null ? "" : ChatColor.translateAlternateColorCodes('&', text);
    }

    /** An anvil can't produce colour codes, so only a coloured name (or lore, or model) can't be faked. */
    public boolean canBeMadeInAnvil() {
        return !name.isEmpty() && name.indexOf(ChatColor.COLOR_CHAR) < 0 && lore.isEmpty() && customModelData == 0;
    }

    public ItemStack create(int amount) {
        ItemStack stack = new ItemStack(material, amount);
        ItemMeta meta = isPlain() ? null : stack.getItemMeta();
        if (meta != null) {
            if (!name.isEmpty()) {
                meta.setDisplayName(name);
            }
            if (!lore.isEmpty()) {
                meta.setLore(lore);
            }
            if (customModelData != 0) {
                meta.setCustomModelData(customModelData);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /**
     * Compared field by field rather than with isSimilar: the same visible name is stored differently
     * depending on whether a command, a datapack or a plugin made the item.
     */
    public boolean matches(ItemStack stack) {
        if (stack == null || stack.getType() != material) {
            return false;
        }
        if (!stack.hasItemMeta()) {
            return isPlain();
        }
        if (isPlain()) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null
                || !name.equals(meta.hasDisplayName() ? meta.getDisplayName() : "")
                || !lore.equals(meta.hasLore() ? meta.getLore() : List.of())
                || customModelData != (meta.hasCustomModelData() ? meta.getCustomModelData() : 0)) {
            return false;
        }
        meta.setDisplayName(null);
        meta.setLore(null);
        meta.setCustomModelData(null);
        return Bukkit.getItemFactory().equals(meta, null); // nothing else on it
    }

    private boolean isPlain() {
        return name.isEmpty() && lore.isEmpty() && customModelData == 0;
    }

    /** "1 diamond", "5 diamonds", "1.5K diamonds". */
    public String format(Object amount) {
        String text = String.valueOf(amount);
        if (text.endsWith(".00")) { // the statistics line prints two decimals
            text = text.substring(0, text.length() - 3);
        }
        return text + " " + (text.equals("1") || text.equals("-1") ? singular : plural);
    }

    public String getPluralName() {
        return plural;
    }
}
