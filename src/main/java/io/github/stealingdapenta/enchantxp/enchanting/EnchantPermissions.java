package io.github.stealingdapenta.enchantxp.enchanting;

import io.github.stealingdapenta.enchantxp.configuration.values.ConfigValues;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;

/**
 * Optional target-level access, separate from the menu's enchantxp.use admission check. When enabled, a purchase of Sharpness IV checks enchantxp.enchant.sharpness.4 only; levels I-III are not prerequisites. Display names never change these stable
 * nodes.
 *
 * The registry links enchantxp.enchant.* to enchantment parents such as enchantxp.enchant.sharpness.*, then links those parents to their effective levels. Exact leaves default to OP and parents default to FALSE. All decisions use
 * Player.hasPermission on the exact leaf: Bukkit or the installed permissions plugin resolves inheritance, attachments and negatives. There is no manual wildcard or OP bypass.
 */
public final class EnchantPermissions {

    private static final String ROOT = "enchantxp.enchant.";
    private static final Map<String, String> SLUGS = Enchantments.permissionSlugs();

    private final boolean enabled;

    private EnchantPermissions(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Reads the optional enabled flag without registering nodes or querying players.
     *
     * @throws IllegalArgumentException for unknown permission keys or a nonboolean enabled flag
     */
    public static EnchantPermissions read(ConfigurationSection config) {
        ConfigValues.keys(ConfigValues.section(config, "permissions"), "enabled");
        return new EnchantPermissions(ConfigValues.bool(config, ConfigValues.defaults(), "permissions.enabled"));
    }

    /** Returns a policy that skips exact level checks, not table admission or item legality. */
    public static EnchantPermissions disabled() {
        return new EnchantPermissions(false);
    }

    /**
     * Disabling level permissions skips only this check, not item, price or menu access rules.
     */
    public boolean allows(Player player, Enchantment enchantment, int level) {
        if (!enabled) {
            return true;
        }
        String permission = leaf(enchantment, level);
        return permission != null && player.hasPermission(permission);
    }

    static String leaf(Enchantment enchantment, int level) {
        String slug = SLUGS.get(Enchantments.configName(enchantment));
        return slug == null ? null : ROOT + slug + "." + level;
    }

    /**
     * Owns dynamically registered nodes until shutdown. Valid cap raises add children and recalculate existing subscribers; lowering caps or turning checks off retains the graph, while purchase policy still filters offers. Candidate validation
     * rejects foreign nodes. Failed publication restores child maps and removes newly added owned instances.
     */
    public static final class Registry {

        private final PluginManager manager;
        private final Map<String, Permission> owned = new LinkedHashMap<>();

        /** Binds an initially empty registry to the server manager; construction registers nothing. */
        public Registry(PluginManager manager) {
            this.manager = manager;
        }

        /**
         * Publishes missing owned nodes and grows parent links through effective caps, on the server thread.
         * Disabled settings are a no-op; failed publication rolls back only this attempt's owned changes.
         *
         * @throws IllegalArgumentException if a foreign permission occupies this namespace
         */
        public void prepare(EnchantPermissions settings, EnchantPolicy policy) {
            if (!settings.enabled) {
                return;
            }
            validate(settings);
            Map<String, Map<String, Boolean>> desired = desiredPermissions(policy);
            validate(settings);
            validateDesiredNames(desired.keySet());
            publishPermissions(desired);
        }

        private Map<String, Map<String, Boolean>> desiredPermissions(EnchantPolicy policy) {
            Map<String, Map<String, Boolean>> desired = new LinkedHashMap<>();
            Map<String, Boolean> root = new LinkedHashMap<>();
            desired.put(ROOT + "*", root);
            for (Map.Entry<String, String> entry : SLUGS.entrySet()) {
                Enchantment enchantment = Enchantments.byName(entry.getKey());
                String parent = ROOT + entry.getValue() + ".*";
                root.put(parent, true);
                Map<String, Boolean> children = new LinkedHashMap<>();
                desired.put(parent, children);
                if (enchantment != null) {
                    int maximum = policy.registryMaximum(enchantment);
                    for (int level = enchantment.getStartLevel(); level <= maximum; level++) {
                        String leaf = leaf(enchantment, level);
                        children.put(leaf, true);
                        desired.put(leaf, Collections.emptyMap());
                    }
                }
            }
            return desired;
        }

        private void validateDesiredNames(Set<String> names) {
            for (String name : names) {
                Permission current = manager.getPermission(name);
                if (current != null && owned.get(name) != current) {
                    throw new IllegalArgumentException("permissions.enabled conflicts with foreign permission " + name);
                }
            }
        }

        private void publishPermissions(Map<String, Map<String, Boolean>> desired) {
            Map<Permission, Map<String, Boolean>> previous = new HashMap<>();
            List<Permission> added = new ArrayList<>();
            try {
                for (Map.Entry<String, Map<String, Boolean>> entry : desired.entrySet()) {
                    Permission permission = registerOwned(entry.getKey(), added);
                    growChildren(permission, entry.getValue(), previous);
                }
            } catch (RuntimeException failure) {
                rollback(previous, added);
                throw failure;
            }
        }

        private Permission registerOwned(String name, List<Permission> added) {
            Permission permission = owned.get(name);
            if (permission == null) {
                permission = new Permission(name, name.endsWith(".*") ? PermissionDefault.FALSE : PermissionDefault.OP);
                // Track before add: a manager may publish the permission and then throw.
                added.add(permission);
                manager.addPermission(permission);
                owned.put(name, permission);
            }
            return permission;
        }

        private void growChildren(Permission permission, Map<String, Boolean> children, Map<Permission, Map<String, Boolean>> previous) {
            if (!permission.getChildren()
                           .entrySet()
                           .containsAll(children.entrySet())) {
                previous.put(permission, new LinkedHashMap<>(permission.getChildren()));
                permission.getChildren()
                          .putAll(children);
                permission.recalculatePermissibles();
            }
        }

        private void rollback(Map<Permission, Map<String, Boolean>> previous, List<Permission> added) {
            for (Map.Entry<Permission, Map<String, Boolean>> entry : previous.entrySet()) {
                entry.getKey()
                     .getChildren()
                     .clear();
                entry.getKey()
                     .getChildren()
                     .putAll(entry.getValue());
            }
            remove(added);
            for (Permission permission : previous.keySet()) {
                permission.recalculatePermissibles();
            }
        }

        /**
         * Removes owned registrations and legacy defaults without deleting foreign replacements.
         */
        public void shutdown() {
            remove(new ArrayList<>(owned.values()));
        }

        /**
         * Checks namespace ownership without mutation; disabled settings skip the check.
         *
         * @throws IllegalArgumentException if any registered node is foreign, replaced or removed
         */
        public void validate(EnchantPermissions settings) {
            if (!settings.enabled) {
                return;
            }
            for (Permission permission : manager.getPermissions()) {
                if (permission.getName()
                              .startsWith(ROOT) && owned.get(permission.getName()) != permission) {
                    throw new IllegalArgumentException("permissions.enabled conflicts with foreign permission " + permission.getName());
                }
            }
            for (Permission permission : owned.values()) {
                if (manager.getPermission(permission.getName()) != permission) {
                    throw new IllegalArgumentException("Owned permission was replaced or removed: " + permission.getName());
                }
            }
        }

        private void remove(List<Permission> permissions) {
            Set<Permissible> subscribers = new HashSet<>();
            for (Permission permission : permissions) {
                subscribers.addAll(permission.getPermissibles());
                subscribers.addAll(manager.getDefaultPermSubscriptions(true));
                subscribers.addAll(manager.getDefaultPermSubscriptions(false));
                if (manager.getPermission(permission.getName()) == null && (manager.getDefaultPermissions(true)
                                                                                   .contains(permission) || manager.getDefaultPermissions(false)
                                                                                                                   .contains(permission))) {
                    // Reattach only our own orphan long enough for the legacy API to clear its defaults.
                    manager.addPermission(permission);
                }
                if (manager.getPermission(permission.getName()) != permission) {
                    if (manager.getPermission(permission.getName()) != null) {
                        // A replacement may leave this owned instance in legacy default sets.
                        permission.getChildren()
                                  .clear();
                        permission.setDefault(PermissionDefault.FALSE);
                    }
                    owned.remove(permission.getName(), permission);
                    continue;
                }
                permission.getChildren()
                          .clear();
                // Legacy removePermission only removes the map entry. Clear default sets while registered.
                permission.setDefault(PermissionDefault.FALSE);
                manager.removePermission(permission);
                owned.remove(permission.getName(), permission);
            }
            for (Permissible subscriber : subscribers) {
                subscriber.recalculatePermissions();
            }
        }
    }
}
