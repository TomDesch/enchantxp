package io.github.stealingdapenta.enchantxp.configuration.values;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Strict path-aware readers; optional sections may be absent but malformed values never silently coerce.
 */
public final class ConfigValues {

    private ConfigValues() {
    }

    /**
     * Loads a fresh mutable copy of packaged defaults; callers never share YAML state.
     *
     * @throws IllegalStateException if the packaged resource is missing or unreadable
     */
    public static YamlConfiguration defaults() {
        return readDefaults(ConfigValues.class.getResourceAsStream("/config.yml"));
    }

    static YamlConfiguration readDefaults(InputStream resource) {
        if (resource == null) {
            throw new IllegalStateException("Missing packaged resource /config.yml");
        }
        YamlConfiguration defaults = new YamlConfiguration();
        try (InputStreamReader reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            defaults.load(reader);
        } catch (IOException | InvalidConfigurationException failure) {
            throw new IllegalStateException("Cannot read packaged config.yml", failure);
        }
        return defaults;
    }

    /** Returns an explicit value or its packaged fallback; may return null when neither document contains the path. */
    public static Object value(ConfigurationSection config, ConfigurationSection defaults, String path) {
        return config.contains(path, true) ? config.get(path) : defaults.get(path);
    }

    /**
     * Accepts only YAML integer/long values inside inclusive bounds, with no string or decimal coercion.
     *
     * @throws IllegalArgumentException with the supplied path for the wrong type or range
     */
    public static int integer(Object value, String path, int minimum, int maximum) {
        if (!(value instanceof Integer) && !(value instanceof Long)) {
            throw new IllegalArgumentException(path + " must be a whole integer");
        }

        long number = ((Number) value).longValue();
        if (number < minimum || number > maximum) {
            throw new IllegalArgumentException(path + " must be between " + minimum + " and " + maximum);
        }
        return (int) number;
    }

    /**
     * Reads an explicit boolean or its fallback without coercing strings.
     *
     * @throws IllegalArgumentException with the path if the resolved value is not boolean
     */
    public static boolean bool(ConfigurationSection config, ConfigurationSection defaults, String path) {
        Object value = value(config, defaults, path);
        if (!(value instanceof Boolean)) {
            throw new IllegalArgumentException(path + " must be boolean");
        }
        return (Boolean) value;
    }

    /**
     * Returns null for an absent optional section; rejects a present value of the wrong type.
     */
    public static ConfigurationSection section(ConfigurationSection config, String path) {
        if (!config.contains(path, true)) {
            return null;
        }
        ConfigurationSection section = config.getConfigurationSection(path);
        if (section == null) {
            throw new IllegalArgumentException(path + " must be a section");
        }
        return section;
    }

    /**
     * Rejects unknown immediate children; a null optional section has no keys to validate.
     *
     * @throws IllegalArgumentException naming the unknown child path
     */
    public static void keys(ConfigurationSection section, String... allowed) {
        if (section == null) {
            return;
        }
        Set<String> names = new HashSet<>(Arrays.asList(allowed));
        for (String key : section.getKeys(false)) {
            if (!names.contains(key)) {
                String path = section.getCurrentPath();
                throw new IllegalArgumentException((path == null || path.isEmpty() ? key : path + "." + key) + " is unknown");
            }
        }
    }

    /**
     * Requires a section and reports its configuration path when absent or malformed.
     */
    public static ConfigurationSection requiredSection(ConfigurationSection config, String path) {
        ConfigurationSection section = section(config, path);
        if (section == null) {
            throw new IllegalArgumentException(path + " must be a section");
        }
        return section;
    }

    private static final Map<String, String> LEGACY_ITEMS = Map.ofEntries(
            Map.entry("BOOK_AND_QUILL", "WRITABLE_BOOK"), Map.entry("EXP_BOTTLE", "EXPERIENCE_BOTTLE"),
            Map.entry("ENCHANTMENT_TABLE", "ENCHANTING_TABLE"), Map.entry("SIGN", "OAK_SIGN"),
            Map.entry("CARROT_STICK", "CARROT_ON_A_STICK"),
            Map.entry("WOOD_SWORD", "WOODEN_SWORD"), Map.entry("WOOD_AXE", "WOODEN_AXE"),
            Map.entry("WOOD_PICKAXE", "WOODEN_PICKAXE"), Map.entry("WOOD_SPADE", "WOODEN_SHOVEL"),
            Map.entry("WOOD_HOE", "WOODEN_HOE"), Map.entry("STONE_SPADE", "STONE_SHOVEL"),
            Map.entry("IRON_SPADE", "IRON_SHOVEL"), Map.entry("DIAMOND_SPADE", "DIAMOND_SHOVEL"),
            Map.entry("GOLD_SPADE", "GOLDEN_SHOVEL"), Map.entry("GOLD_AXE", "GOLDEN_AXE"),
            Map.entry("GOLD_PICKAXE", "GOLDEN_PICKAXE"), Map.entry("GOLD_SWORD", "GOLDEN_SWORD"),
            Map.entry("GOLD_HOE", "GOLDEN_HOE"), Map.entry("GOLD_HELMET", "GOLDEN_HELMET"),
            Map.entry("GOLD_CHESTPLATE", "GOLDEN_CHESTPLATE"), Map.entry("GOLD_LEGGINGS", "GOLDEN_LEGGINGS"),
            Map.entry("GOLD_BOOTS", "GOLDEN_BOOTS"));
    private static final Map<String, String> LEGACY_COLORS = Map.of(
            "STAINED_GLASS_PANE", "STAINED_GLASS_PANE", "STAINED_GLASS", "STAINED_GLASS",
            "WOOL", "WOOL", "CARPET", "CARPET", "STAINED_CLAY", "TERRACOTTA",
            "CONCRETE", "CONCRETE", "CONCRETE_POWDER", "CONCRETE_POWDER");
    private static final List<String> COLOR_DATA = List.of(
            "WHITE", "ORANGE", "MAGENTA", "LIGHT_BLUE", "YELLOW", "LIME", "PINK", "GRAY",
            "LIGHT_GRAY", "CYAN", "PURPLE", "BLUE", "BROWN", "GREEN", "RED", "BLACK");
    private static final List<Material> STONE_DATA = List.of(
            Material.STONE, Material.GRANITE, Material.POLISHED_GRANITE, Material.DIORITE,
            Material.POLISHED_DIORITE, Material.ANDESITE, Material.POLISHED_ANDESITE);

    /**
     * Requires an exact modern item name or a supported legacy alias. AIR and block-only materials are rejected.
     *
     * @throws IllegalArgumentException with the path for an unknown or unusable material
     */
    public static Material material(Object value, String path) {
        return iconMaterial(value, path, 0, path);
    }

    /** Reports whether a legacy alias interprets item data as a color or damage. */
    public static boolean usesLegacyIconData(Object value) {
        if (!(value instanceof String name)) {
            return false;
        }
        String renamed = LEGACY_ITEMS.get(name);
        return LEGACY_COLORS.containsKey(name) || (renamed != null && Material.valueOf(renamed).getMaxDurability() > 0);
    }

    /** Resolves a legacy data variant to a modern type; ordinary durable items retain their explicit damage. */
    public static Material iconMaterial(Object value, String path, int data, String dataPath) {
        if (value instanceof String name) {
            String variant = LEGACY_COLORS.get(name);
            if (variant != null) {
                if (data < 0 || data >= COLOR_DATA.size()) {
                    throw new IllegalArgumentException(dataPath + " must be 0..15 for " + name);
                }
                return Material.valueOf(COLOR_DATA.get(data) + "_" + variant);
            }
            if (name.equals("ANVIL") && data >= 1 && data <= 2) {
                return data == 1 ? Material.CHIPPED_ANVIL : Material.DAMAGED_ANVIL;
            }
            if (name.equals("STONE") && data >= 0 && data < STONE_DATA.size()) {
                return STONE_DATA.get(data);
            }
            String modern = LEGACY_ITEMS.getOrDefault(name, name);
            Material material = Material.getMaterial(modern);
            if (material != null && !modern.startsWith("LEGACY_") && !material.isAir() && material.isItem()) {
                if (data != 0 && (data < 0 || data > material.getMaxDurability())) {
                    throw new IllegalArgumentException(dataPath + " is not supported for " + name);
                }
                return material;
            }
        }
        throw new IllegalArgumentException(path + " must name a modern item material or supported legacy alias");
    }
}
