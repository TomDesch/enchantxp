package io.github.stealingdapenta.enchantxp.enchanting;

import io.github.stealingdapenta.enchantxp.configuration.values.ConfigValues;
import io.github.stealingdapenta.enchantxp.configuration.values.NumericRule;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;

/**
 * Immutable purchase limits; disabling purchases never strips existing vanilla enchants.
 */
public final class EnchantPolicy {

    public static final int MAX_LEVEL = NumericRule.LEVEL_CAP.maximumInteger();
    private static final String MAX_LEVEL_KEY = "max-level";
    private static final String ENABLED_KEY = "enabled";
    private final Map<String, Integer> limits;
    private final Map<String, Boolean> enabled;
    private final Map<Material, Map<String, Integer>> items;

    private EnchantPolicy(Map<String, Integer> limits, Map<String, Boolean> enabled, Map<Material, Map<String, Integer>> items) {
        this.limits = Collections.unmodifiableMap(new HashMap<>(limits));
        this.enabled = Collections.unmodifiableMap(new HashMap<>(enabled));
        Map<Material, Map<String, Integer>> itemCopy = new EnumMap<>(Material.class);
        itemCopy.putAll(items);
        this.items = Collections.unmodifiableMap(itemCopy);
    }

    /** Returns vanilla caps with all catalogue enchantments enabled and no item-specific overrides. */
    public static EnchantPolicy vanilla() {
        return new EnchantPolicy(Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap());
    }

    /**
     * Reads optional enchantment and item caps in `0..255`; zero disables the corresponding purchase.
     *
     * @throws IllegalArgumentException with a configuration path for unknown names, keys or invalid caps
     */
    public static EnchantPolicy read(ConfigurationSection config) {
        Map<String, Integer> limits = new HashMap<>();
        Map<String, Boolean> enabled = new HashMap<>();
        readEnchantments(config, limits, enabled);
        return new EnchantPolicy(limits, enabled, readItems(config));
    }

    private static void readEnchantments(ConfigurationSection config, Map<String, Integer> limits, Map<String, Boolean> enabled) {
        ConfigurationSection enchants = ConfigValues.section(config, "enchantments");
        if (enchants != null) {
            for (String name : enchants.getKeys(false)) {
                requireName(name, "enchantments." + name);
                ConfigurationSection enchant = ConfigValues.requiredSection(config, "enchantments." + name);
                ConfigValues.keys(enchant, "name", ENABLED_KEY, MAX_LEVEL_KEY, "base-xp", "levels");
                if (enchant.contains(ENABLED_KEY, true)) {
                    Object value = enchant.get(ENABLED_KEY);
                    if (!(value instanceof Boolean)) {
                        throw new IllegalArgumentException(enchant.getCurrentPath() + "." + ENABLED_KEY + " must be boolean");
                    }
                    enabled.put(name, (Boolean) value);
                }
                if (enchant.contains(MAX_LEVEL_KEY, true)) {
                    limits.put(name, cap(enchant.get(MAX_LEVEL_KEY), name, enchant.getCurrentPath() + "." + MAX_LEVEL_KEY));
                }
            }
        }
    }

    private static Map<Material, Map<String, Integer>> readItems(ConfigurationSection config) {
        Map<Material, Map<String, Integer>> items = new EnumMap<>(Material.class);
        ConfigurationSection configuredItems = ConfigValues.section(config, "items");
        if (configuredItems != null) {
            for (String materialName : configuredItems.getKeys(false)) {
                String path = "items." + materialName;
                Material material = ConfigValues.material(materialName, path);
                ConfigurationSection item = ConfigValues.requiredSection(config, path);
                ConfigValues.keys(item, "max-levels");
                ConfigurationSection caps = ConfigValues.section(config, path + ".max-levels");
                Map<String, Integer> values = new HashMap<>();
                if (caps != null) {
                    for (String name : caps.getKeys(false)) {
                        requireName(name, caps.getCurrentPath() + "." + name);
                        values.put(name, cap(caps.get(name), name, caps.getCurrentPath() + "." + name));
                    }
                }
                if (items.putIfAbsent(material, Collections.unmodifiableMap(values)) != null) {
                    throw new IllegalArgumentException(path + " duplicates a cap section for " + material.name());
                }
            }
        }
        return items;
    }

    /**
     * Resolves the effective purchase cap: disabled, exact item, compatibility fallback, enchantment override, then vanilla.
     * Both book types use ENCHANTED_BOOK caps first because plain-book purchases publish an enchanted book.
     *
     * @return a cap in `0..255`; zero disallows purchasing, not possession
     */
    public int maximum(Material material, Enchantment enchantment) {
        String name = Enchantments.configName(enchantment);
        if (name == null || Boolean.FALSE.equals(enabled.get(name))) {
            return 0;
        }

        material = capMaterial(material);
        Map<String, Integer> overrides = items.get(material);
        if (overrides != null && overrides.containsKey(name)) {
            return overrides.get(name);
        }
        Material fallback = fallbackCapMaterial(material);
        if (fallback != null) {
            Map<String, Integer> inherited = items.get(fallback);
            if (inherited != null && inherited.containsKey(name)) {
                return inherited.get(name);
            }
        }
        return limits.getOrDefault(name, enchantment.getMaxLevel());
    }

    /** A plain-book purchase publishes an enchanted book, so both use its exact caps first. */
    public static Material capMaterial(Material material) {
        return material == Material.BOOK ? Material.ENCHANTED_BOOK : material;
    }

    /** Returns the secondary item-cap key for a normalized material, or null if none applies. */
    public static Material fallbackCapMaterial(Material material) {
        if (material == Material.ENCHANTED_BOOK) {
            return Material.BOOK;
        }
        return material == Material.CARVED_PUMPKIN ? Material.PUMPKIN : null;
    }

    int registryMaximum(Enchantment enchantment) {
        int maximum = maximum(Material.ENCHANTED_BOOK, enchantment);
        maximum = Math.max(maximum, maximum(Material.AIR, enchantment));
        for (Material material : items.keySet()) {
            maximum = Math.max(maximum, maximum(material, enchantment));
        }
        return maximum;
    }

    static void requireName(String name, String path) {
        if (!Enchantments.names()
                         .contains(name)) {
            throw new IllegalArgumentException(path + " is not a supported vanilla enchantment identifier");
        }
    }

    private static int cap(Object value, String name, String path) {
        int cap = NumericRule.LEVEL_CAP.readInteger(value, path);
        Enchantment enchantment = Enchantments.byName(name);
        int start = enchantment == null ? 1 : enchantment.getStartLevel();
        if (cap != 0 && cap < start) {
            throw new IllegalArgumentException(path + " must be 0 or at least " + start);
        }
        return cap;
    }
}
