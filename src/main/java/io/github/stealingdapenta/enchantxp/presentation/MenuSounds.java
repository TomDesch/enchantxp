package io.github.stealingdapenta.enchantxp.presentation;

import io.github.stealingdapenta.enchantxp.configuration.values.ConfigValues;
import io.github.stealingdapenta.enchantxp.configuration.values.NumericRule;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

/**
 * Immutable feedback effects sent privately to the player using the menu.
 */
public final class MenuSounds {

    private static final String SOUND_ERROR = " must name a registered sound or be empty";
    private static final int MAX_SOUND_NAME_PARTS = 8;
    private static final int MAX_BUKKIT_NAME_LENGTH = 128;
    private static final Pattern BUKKIT_NAME = Pattern.compile("[A-Z0-9]+(?:_[A-Z0-9]+)*");
    private static final Map<String, String> LEGACY_NAMES = Map.ofEntries(
            Map.entry("ENTITY_VILLAGER_TRADING", "ENTITY_VILLAGER_TRADE"),
            Map.entry("ENTITY_LIGHTNING_IMPACT", "ENTITY_LIGHTNING_BOLT_IMPACT"),
            Map.entry("ENTITY_LIGHTNING_THUNDER", "ENTITY_LIGHTNING_BOLT_THUNDER"),
            Map.entry("ENTITY_LEASHKNOT_BREAK", "ITEM_LEAD_UNTIED"),
            Map.entry("ENTITY_LEASHKNOT_PLACE", "ITEM_LEAD_TIED"),
            Map.entry("BLOCK_WATERLILY_PLACE", "BLOCK_LILY_PAD_PLACE"),
            Map.entry("ENTITY_POLAR_BEAR_BABY_AMBIENT", "ENTITY_POLAR_BEAR_AMBIENT_BABY"),
            Map.entry("ENTITY_ENDERDRAGON_FIREBALL_EXPLODE", "ENTITY_DRAGON_FIREBALL_EXPLODE"),
            Map.entry("ENTITY_SMALL_MAGMACUBE_DEATH", "ENTITY_MAGMA_CUBE_DEATH_SMALL"),
            Map.entry("ENTITY_SMALL_MAGMACUBE_HURT", "ENTITY_MAGMA_CUBE_HURT_SMALL"),
            Map.entry("ENTITY_SMALL_MAGMACUBE_SQUISH", "ENTITY_MAGMA_CUBE_SQUISH_SMALL"),
            Map.entry("ENTITY_SMALL_SLIME_DEATH", "ENTITY_SLIME_DEATH_SMALL"),
            Map.entry("ENTITY_SMALL_SLIME_HURT", "ENTITY_SLIME_HURT_SMALL"),
            Map.entry("ENTITY_SMALL_SLIME_JUMP", "ENTITY_SLIME_JUMP_SMALL"),
            Map.entry("ENTITY_SMALL_SLIME_SQUISH", "ENTITY_SLIME_SQUISH_SMALL"),
            Map.entry("ENTITY_PARROT_IMITATE_ENDERDRAGON", "ENTITY_PARROT_IMITATE_ENDER_DRAGON"),
            Map.entry("ENTITY_PARROT_IMITATE_EVOCATION_ILLAGER", "ENTITY_PARROT_IMITATE_EVOKER"),
            Map.entry("ENTITY_PARROT_IMITATE_ILLUSION_ILLAGER", "ENTITY_PARROT_IMITATE_ILLUSIONER"),
            Map.entry("ENTITY_PARROT_IMITATE_MAGMACUBE", "ENTITY_PARROT_IMITATE_MAGMA_CUBE"),
            Map.entry("ENTITY_PARROT_IMITATE_VINDICATION_ILLAGER", "ENTITY_PARROT_IMITATE_VINDICATOR"),
            Map.entry("ENTITY_ZOMBIE_ATTACK_DOOR_WOOD", "ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR"),
            Map.entry("ENTITY_ZOMBIE_BREAK_DOOR_WOOD", "ENTITY_ZOMBIE_BREAK_WOODEN_DOOR"));
    private static final Map<String, String> LEGACY_PREFIXES = Map.ofEntries(
            Map.entry("BLOCK_CLOTH_", "BLOCK_WOOL_"), Map.entry("BLOCK_ENDERCHEST_", "BLOCK_ENDER_CHEST_"),
            Map.entry("BLOCK_METAL_PRESSUREPLATE_", "BLOCK_METAL_PRESSURE_PLATE_"),
            Map.entry("BLOCK_NOTE_", "BLOCK_NOTE_BLOCK_"), Map.entry("BLOCK_SLIME_", "BLOCK_SLIME_BLOCK_"),
            Map.entry("BLOCK_STONE_PRESSUREPLATE_", "BLOCK_STONE_PRESSURE_PLATE_"),
            Map.entry("BLOCK_WOOD_BUTTON_", "BLOCK_WOODEN_BUTTON_"),
            Map.entry("BLOCK_WOOD_PRESSUREPLATE_", "BLOCK_WOODEN_PRESSURE_PLATE_"),
            Map.entry("ENTITY_ARMORSTAND_", "ENTITY_ARMOR_STAND_"), Map.entry("ENTITY_BOBBER_", "ENTITY_FISHING_BOBBER_"),
            Map.entry("ENTITY_ENDERDRAGON_", "ENTITY_ENDER_DRAGON_"), Map.entry("ENTITY_ENDEREYE_", "ENTITY_ENDER_EYE_"),
            Map.entry("ENTITY_ENDERMEN_", "ENTITY_ENDERMAN_"), Map.entry("ENTITY_ENDERPEARL_", "ENTITY_ENDER_PEARL_"),
            Map.entry("ENTITY_EVOCATION_FANGS_", "ENTITY_EVOKER_FANGS_"), Map.entry("ENTITY_EVOCATION_ILLAGER_", "ENTITY_EVOKER_"),
            Map.entry("ENTITY_FIREWORK_", "ENTITY_FIREWORK_ROCKET_"), Map.entry("ENTITY_ILLUSION_ILLAGER_", "ENTITY_ILLUSIONER_"),
            Map.entry("ENTITY_IRONGOLEM_", "ENTITY_IRON_GOLEM_"), Map.entry("ENTITY_ITEMFRAME_", "ENTITY_ITEM_FRAME_"),
            Map.entry("ENTITY_LINGERINGPOTION_", "ENTITY_LINGERING_POTION_"),
            Map.entry("ENTITY_MAGMACUBE_", "ENTITY_MAGMA_CUBE_"),
            Map.entry("ENTITY_SNOWMAN_", "ENTITY_SNOW_GOLEM_"), Map.entry("ENTITY_VINDICATION_ILLAGER_", "ENTITY_VINDICATOR_"),
            Map.entry("ENTITY_ZOMBIE_PIG_", "ENTITY_ZOMBIFIED_PIGLIN_"), Map.entry("RECORD_", "MUSIC_DISC_"));
    private final Map<String, Effect> effects;
    private final boolean enabled;

    private MenuSounds(boolean enabled, Map<String, Effect> effects) {
        this.enabled = enabled;
        this.effects = Collections.unmodifiableMap(new HashMap<>(effects));
    }

    /**
     * Reads optional effects; an empty sound name means silence, volume is `0..4`, pitch is `0..2`.
     *
     * @throws IllegalArgumentException with the path for unknown keys, names or invalid numeric settings
     */
    public static MenuSounds read(ConfigurationSection config) {
        ConfigurationSection defaults = ConfigValues.defaults();
        ConfigValues.keys(ConfigValues.section(config, "sounds"), "enabled", "click", "success", "insufficient");
        Map<String, Effect> effects = new HashMap<>();
        for (String key : new String[]{"click", "success", "insufficient"}) {
            effects.put(key, readEffect(config, defaults, "sounds." + key));
        }
        return new MenuSounds(ConfigValues.bool(config, defaults, "sounds.enabled"), effects);
    }

    private static Effect readEffect(ConfigurationSection config, ConfigurationSection defaults, String path) {
        ConfigValues.keys(ConfigValues.section(config, path), "sound", "volume", "pitch");
        Sound sound = resolveSound(ConfigValues.value(config, defaults, path + ".sound"), path + ".sound");
        return new Effect(sound, number(config, defaults, path + ".volume", NumericRule.VOLUME), number(config, defaults, path + ".pitch", NumericRule.PITCH));
    }

    /** Resolves a registered resource key, Bukkit-style name or known legacy alias; empty means silence. */
    public static Sound resolveSound(Object value, String path) {
        if (!(value instanceof String name)) {
            throw new IllegalArgumentException(path + SOUND_ERROR);
        }
        if (name.isEmpty()) {
            return null;
        }
        Registry<Sound> registry = Bukkit.getRegistry(Sound.class);
        Sound sound;
        if (name.indexOf(':') >= 0 || name.indexOf('.') >= 0) {
            NamespacedKey key = NamespacedKey.fromString(name);
            sound = key == null ? null : registry.get(key);
        } else {
            sound = resolveBukkitName(registry, soundAlias(name));
        }
        if (sound == null) {
            throw new IllegalArgumentException(path + SOUND_ERROR);
        }
        return sound;
    }

    private static String soundAlias(String name) {
        String alias = LEGACY_NAMES.get(name);
        if (alias != null) {
            return alias;
        }
        for (Map.Entry<String, String> entry : LEGACY_PREFIXES.entrySet()) {
            if (name.startsWith(entry.getKey()) && !name.startsWith(entry.getValue())) {
                return entry.getValue() + name.substring(entry.getKey().length());
            }
        }
        return name;
    }

    private static Sound resolveBukkitName(Registry<Sound> registry, String name) {
        if (name.length() > MAX_BUKKIT_NAME_LENGTH || !BUKKIT_NAME.matcher(name).matches()) {
            return null;
        }
        String[] parts = name.toLowerCase(Locale.ROOT).split("_");
        if (parts.length > MAX_SOUND_NAME_PARTS) {
            return null;
        }
        // Bukkit names flatten both dots and underscores. Resolve only an unambiguous registered key.
        Sound match = null;
        for (int mask = 0; mask < (1 << (parts.length - 1)); mask++) {
            StringBuilder key = new StringBuilder(parts[0]);
            for (int i = 1; i < parts.length; i++) {
                key.append((mask & (1 << (i - 1))) == 0 ? '_' : '.').append(parts[i]);
            }
            Sound candidate = registry.get(NamespacedKey.minecraft(key.toString()));
            if (candidate != null) {
                if (match != null) {
                    return null;
                }
                match = candidate;
            }
        }
        return match;
    }

    private static float number(ConfigurationSection config, ConfigurationSection defaults, String path, NumericRule rule) {
        return (float) rule.readDecimal(ConfigValues.value(config, defaults, path), path);
    }

    /** Plays a known effect key (`click`, `success`, `insufficient`) privately on the server thread, unless silent or disabled. */
    public void play(Player player, String key) {
        Effect effect = effects.get(key);
        if (enabled && effect.sound != null) {
            player.playSound(player.getLocation(), effect.sound, effect.volume, effect.pitch);
        }
    }

    private static final class Effect {

        private final Sound sound;
        private final float volume;
        private final float pitch;

        private Effect(Sound sound, float volume, float pitch) {
            this.sound = sound;
            this.volume = volume;
            this.pitch = pitch;
        }
    }
}
