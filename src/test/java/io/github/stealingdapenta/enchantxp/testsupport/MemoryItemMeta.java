package io.github.stealingdapenta.enchantxp.testsupport;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Damageable;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

public class MemoryItemMeta {
    private ItemMeta meta;
    private String name;
    private String itemName;
    private List<String> lore;
    private boolean unbreakable;
    private Boolean glint;
    private int damage;
    private final Map<Enchantment, Integer> enchants = new HashMap<Enchantment, Integer>();
    private final Set<ItemFlag> flags = new HashSet<ItemFlag>();

    public final ItemMeta meta() {
        if (meta == null) {
            Class<? extends ItemMeta> type = metaType();
            meta = type == Damageable.class
                    ? mock(type, delegatesTo(this))
                    : mock(type, withSettings().extraInterfaces(Damageable.class).defaultAnswer(delegatesTo(this)));
        }
        return meta;
    }

    protected Class<? extends ItemMeta> metaType() { return Damageable.class; }

    public boolean hasDisplayName() { return name != null; }
    public String getDisplayName() { return name; }
    public void setDisplayName(String value) { name = value; }
    public boolean hasItemName() { return itemName != null; }
    public String getItemName() { return itemName; }
    public void setItemName(String value) { itemName = value; }
    public boolean hasLore() { return lore != null && !lore.isEmpty(); }
    public List<String> getLore() { return lore == null ? null : new ArrayList<String>(lore); }
    public void setLore(List<String> value) { lore = value == null ? null : new ArrayList<String>(value); }
    public boolean hasEnchants() { return !enchants.isEmpty(); }
    public boolean hasEnchant(Enchantment enchantment) { return enchants.containsKey(enchantment); }
    public int getEnchantLevel(Enchantment enchantment) { return enchants.getOrDefault(enchantment, 0); }
    public Map<Enchantment, Integer> getEnchants() { return Collections.unmodifiableMap(new HashMap<Enchantment, Integer>(enchants)); }
    public boolean addEnchant(Enchantment enchantment, int level, boolean ignore) {
        if (!ignore && (level < enchantment.getStartLevel() || level > enchantment.getMaxLevel())) { return false; }
        Integer previous = enchants.put(enchantment, level);
        return previous == null || previous != level;
    }
    public boolean removeEnchant(Enchantment enchantment) { return enchants.remove(enchantment) != null; }
    public boolean hasConflictingEnchant(Enchantment enchantment) {
        return enchants.keySet().stream().anyMatch(existing -> existing.conflictsWith(enchantment));
    }
    public void addItemFlags(ItemFlag... values) { flags.addAll(Arrays.asList(values)); }
    public void removeItemFlags(ItemFlag... values) { flags.removeAll(Arrays.asList(values)); }
    public Set<ItemFlag> getItemFlags() { return Collections.unmodifiableSet(flags); }
    public boolean hasItemFlag(ItemFlag flag) { return flags.contains(flag); }
    public boolean isUnbreakable() { return unbreakable; }
    public void setUnbreakable(boolean value) { unbreakable = value; }
    public boolean hasEnchantmentGlintOverride() { return glint != null; }
    public Boolean getEnchantmentGlintOverride() { return glint; }
    public void setEnchantmentGlintOverride(Boolean value) { glint = value; }
    public boolean hasDamage() { return damage > 0; }
    public int getDamage() { return damage; }
    public void setDamage(int value) { damage = value; }
    public Map<String, Object> serialize() {
        Map<String, Object> values = new HashMap<String, Object>();
        values.put("name", name);
        values.put("item-name", itemName);
        values.put("lore", lore);
        values.put("enchants", new HashMap<Enchantment, Integer>(enchants));
        values.put("flags", new HashSet<ItemFlag>(flags));
        values.put("unbreakable", unbreakable);
        values.put("glint", glint);
        values.put("damage", damage);
        return values;
    }
    @Override public final ItemMeta clone() {
        return copy().meta();
    }
    protected MemoryItemMeta copy() {
        MemoryItemMeta copy = new MemoryItemMeta();
        copyTo(copy);
        return copy;
    }
    public void copyTo(MemoryItemMeta copy) {
        copy.name = name;
        copy.itemName = itemName;
        copy.setLore(lore);
        copy.unbreakable = unbreakable;
        copy.glint = glint;
        copy.damage = damage;
        copy.enchants.putAll(enchants);
        copy.flags.addAll(flags);
    }
    @Override public boolean equals(Object other) {
        return other instanceof MemoryItemMeta && serialize().equals(((MemoryItemMeta) other).serialize());
    }
    @Override public int hashCode() { return Objects.hash(serialize()); }
}
