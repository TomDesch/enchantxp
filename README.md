# EnchantXP

An XP-only enchanting menu for Spigot and Paper. No lapis, economy plugin or client mod required.

## Compatibility and downloads

| Track  | Minecraft on Spigot and Paper | Java runtime             | Download                                                     |
|--------|-------------------------------|--------------------------|--------------------------------------------------------------|
| Modern | Exactly 26.3                  | Java 25 baseline         | Initial port: `2.0.0-rc.1`; see [release history][releases]. |
| Legacy | Exactly 1.12.2                | Server-compatible Java 8 | [1.0.0 JAR][legacy-jar]                                      |

[releases]: https://github.com/TomDesch/enchantxp/releases
[legacy-jar]: https://github.com/TomDesch/enchantxp/releases/download/v1.0.0/enchantxp-1.0.0.jar

The modern release candidate targets both platforms with the same JAR. Stable `2.0.0` is pending verification and owner approval. For legacy-specific instructions, see the [v1.0.0 documentation](https://github.com/TomDesch/enchantxp/tree/v1.0.0).

## Features

- Pick an inventory item, enchantment and level, then confirm the raw XP price.
- Upgrade equipment and stored book enchantments; compatible names, lore and other item metadata are preserved.
- The modern catalog includes all 43 vanilla enchantments in Minecraft 26.3. Item compatibility and configured limits still apply.
- Configure prices, above-vanilla levels up to 255, item limits, bookshelf pricing and optional level permissions.
- Customize menus, messages and private sounds. Sort enchantments and levels across pages.
- Edit settings in-game with typed chat prompts, draft validation and recoverable file backups.
- Creative purchases are free, but still obey item, price-validity, level and permission rules.

## Install and use

Stop the server, choose the JAR for your exact Minecraft version, put it in `plugins`, and start with a compatible Java runtime. Install only one EnchantXP JAR: both tracks use the same plugin name. Restart the server to change JARs; do not use server `/reload`.

Before upgrading across Minecraft versions, stop the server and back up your world directories, existing EnchantXP JAR and `plugins\EnchantXP\config.yml`. Compare your configuration with the new defaults and check the release notes before starting the upgraded server. If the upgrade has opened or converted your world, roll back by restoring the pre-upgrade world backup along with the matching server version, Java runtime, plugin JAR and configuration.

Right-click an enchanting table, then select a compatible item from your inventory. Choose an enchantment and level, and left-click Confirm. Back, Cancel and Escape never purchase. Keep your cursor empty and stay near the table.

A plain book stack converts one book per purchase and needs a separate empty storage slot. Equipped armor, offhand items, written books and stacked enchanted books are not supported.

## Commands and permissions

- `/enchantxp help`: lists the commands you can use; no administrative permission needed.
- `/enchantxp config`: in-game settings editor; requires `enchantxp.config` (default op).
- `/enchantxp reload`: validates the file and applies it without restarting; requires `enchantxp.reload` (default op), console supported.
- `enchantxp.use`: table access, enabled for everyone by default. Survival and creative only.

Optional level permissions check the exact target, for example `enchantxp.enchant.fortune.70`. Existing enchantment permission slugs are unchanged in the modern port. Lower levels are not prerequisites. Parents `enchantxp.enchant.fortune.*` and `enchantxp.enchant.*` grant registered children. Exact nodes default to op; inherited permissions and explicit denials are resolved by Bukkit or your permissions plugin, with no OP bypass.

## Settings

Use `/enchantxp config` or edit `plugins\EnchantXP\config.yml` and run `/enchantxp reload`. The editor explains each setting. Left-click edits or toggles; right-click resets an override. Only Apply and save writes the draft.

- Prices use `base-xp * level * level`, with optional per-enchantment bases and cumulative level overrides. Upgrades charge the difference between current and target totals, then apply bookshelf pricing.
- `max-cost` hides options whose purchase charge exceeds the limit. Set it to `-1` to disable that configured ceiling; safe raw-XP integer bounds still apply. Level 70 is valid, and 255 is the hard level bound.
- `max-level: 0` disables that purchase option. Item-type caps override enchantment caps; an explicit ENCHANTED_BOOK cap takes priority over BOOK. CARVED_PUMPKIN inherits any PUMPKIN caps for which it has no exact override. Above-vanilla levels do not guarantee support in vanilla or third-party mechanics.
- Bookshelf pricing keeps the legacy two-block-radius air-gap geometry at table height and one block above, capped at 15 ordinary bookshelves. Modern air variants count as air within the world's height bounds. The balance bottle shows the effective count or reports that pricing is disabled.
- Green toggles are enabled; red toggles are disabled. Named editor lists can be sorted alphabetically.
- Item limits change maximum enchantment levels, not XP prices: Diamond Sword -> Sharpness -> 10. A cap of 0 disables that option; resetting removes the item override and inherits any applicable item fallback, then the enchantment or vanilla cap.
- Text supports `&` colors and formatting, such as `&5`, `&6`, `&l`, `&o` and `&r`. Prompts say when `<blank>` is allowed; type `cancel` to return.

Menu appearance -> Lore formatting controls `lore-style.action-prefix` (default `\u00bb `, displayed as a right-pointing double angle) and the action, label, number and text colors. The prefix allows at most 16 visible characters; valid legacy color codes do not count. An empty prefix hides just the symbol. Empty role colors reset to white; formatting-only roles start from white. Table lore uses explicit `{action}`, `{label}`, `{number}` and `{text}` roles; unmarked custom prose is left alone. Formatting-only edits do not create `ui` overrides or clear inherited lore.

Right-clicking an individual UI lore field restores an explicit copy of its shipped lines; Clear all lines intentionally keeps it empty. Use default appearance resets both menu overrides and shared lore formatting. Use default icon resets only that icon.

Existing explicit table lore overrides the packaged defaults. To adopt the shipped presentation, compare with packaged `config.yml` and replace only matching old shipped lines with their role-marked equivalents, including `ui.icons.instructions.lore`. Keep customized wording. Command help sends its heading and each permitted command separately; `{commands}` is permission-filtered.

The unavailable-upgrade message covers permission and price filtering.

### Using a legacy configuration

The modern port still requires integer `config-version: 1`. It reads specific legacy aliases in memory and does not rewrite the file on load or reload. Compare custom values with the modern defaults. Unknown keys, materials, sounds and unsupported item data are rejected with the relevant configuration path.

- Item names use exact modern names or supported aliases, such as `EXP_BOTTLE` for `EXPERIENCE_BOTTLE` and `WOOD_SPADE` for `WOODEN_SHOVEL`. Use an actual item name, not a numeric item ID or a `LEGACY_` name.
- Legacy `items.PUMPKIN.max-levels` caps also apply to carved pumpkins. To change one cap only for carved pumpkins, set `items.CARVED_PUMPKIN.max-levels.<enchantment>`; an explicit `0` also takes priority. The `PUMPKIN` section still controls ordinary pumpkins.
- Sound values can use a registered key, an unambiguous Bukkit-style name or a supported alias, such as `BLOCK_NOTE_HARP` for `minecraft:block.note_block.harp`. An empty sound value means silence.
- For menu icons, legacy color data `0` through `15` is supported for `STAINED_GLASS`, `STAINED_GLASS_PANE`, `WOOL`, `CARPET`, `STAINED_CLAY` (now colored terracotta), `CONCRETE` and `CONCRETE_POWDER`. For example, `ui.icons.fill` with `material: STAINED_GLASS_PANE` and `data: 14` is equivalent to `material: RED_STAINED_GLASS_PANE` and `data: 0`.
- Legacy `ANVIL` data `0`, `1` and `2` means anvil, chipped anvil and damaged anvil. `STONE` data `0` through `6` means stone, granite, polished granite, diorite, polished diorite, andesite and polished andesite, in that order.
- Where a name exists in both versions, `BRICK` now means the individual brick item and `MAP` now means the empty map. Use `BRICKS` for the legacy `BRICK` block, and `FILLED_MAP` for the legacy `MAP` item, both with `data: 0`.
- A `BOW` icon with omitted data now has zero damage. To preserve the old fill icon's inherited damage, set `ui.icons.fill.data: 15` explicitly alongside `material: BOW`.
- For other icons, use `data: 0` unless you want actual item damage on a damageable item. Damage must be a YAML integer up to that item's maximum durability. Other legacy numeric variants are unsupported; use the corresponding modern item name with `data: 0`.

Invalid startup configuration disables the plugin; a bad reload retains healthy live settings and leaves your file untouched. Saves reject detected external edits and retain at most two owned exact-byte `config.yml.backup-*` generations. Explicit saving can normalize YAML and remove comments. If feedback says "Saved, but not applied", check the log and reload. Keep your own backups for long-term recovery.

## Support

[Report an issue](https://github.com/TomDesch/enchantxp/issues) with your EnchantXP version and track, exact Minecraft version, server platform and build, Java version, and steps to reproduce.

[Support and links](http://www.stealingdapenta.be/)

Licensed under the [MIT License](LICENSE).

Build and source guidance: [CONTRIBUTING.md](CONTRIBUTING.md).
