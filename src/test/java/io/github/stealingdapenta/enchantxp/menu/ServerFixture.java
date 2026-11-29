package io.github.stealingdapenta.enchantxp.menu;

import io.github.stealingdapenta.enchantxp.configuration.Settings;
import io.github.stealingdapenta.enchantxp.enchanting.Enchantments;
import io.github.stealingdapenta.enchantxp.enchanting.Experience;
import io.github.stealingdapenta.enchantxp.enchanting.Prices;
import io.github.stealingdapenta.enchantxp.presentation.MenuStage;
import io.github.stealingdapenta.enchantxp.testsupport.MemoryBookMeta;
import io.github.stealingdapenta.enchantxp.testsupport.MemoryItemMeta;
import static io.github.stealingdapenta.enchantxp.testsupport.YamlDocuments.yaml;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentTarget;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.EventException;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.SimplePluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public final class ServerFixture {
    public static final String LEGACY_PRICING = "config-version: 1\nbookshelf-pricing:\n  enabled: false\n";
    private static final Map<Class<?>, Registry<?>> REGISTRIES = new HashMap<>();
    private static final Server SERVER = mock(Server.class, call -> {
        if (call.getMethod().getName().equals("getRegistry")) {
            Class<?> type = call.getArgument(0);
            Registry<?> registry = REGISTRIES.get(type);
            if (registry == null) {
                registry = registry(type);
                REGISTRIES.put(type, registry);
            }
            return registry;
        }
        return RETURNS_DEFAULTS.answer(call);
    });
    public static final Enchantment SHARPNESS;
    public static final Enchantment SMITE;
    public static final Enchantment UNBREAKING;
    public static final Enchantment CUSTOM;
    static {
        when(SERVER.getLogger()).thenReturn(Logger.getLogger("EnchantXP-test"));
        Bukkit.setServer(SERVER);
        SHARPNESS = Enchantments.byName("DAMAGE_ALL");
        SMITE = Enchantments.byName("DAMAGE_UNDEAD");
        UNBREAKING = Enchantments.byName("DURABILITY");
        CUSTOM = SERVER.getRegistry(Enchantment.class).get(NamespacedKey.fromString("test:sharpness"));
    }
    public final Plugin plugin = mock(Plugin.class);
    public final Player player = mock(Player.class);
    public final PlayerInventory inventory = mock(PlayerInventory.class);
    public final World world = mock(World.class);
    public final Block block = mock(Block.class);
    public final BukkitScheduler scheduler = mock(BukkitScheduler.class);
    public final SimplePluginManager manager;
    public final Map<Integer, ItemStack> items = new HashMap<Integer, ItemStack>();
    public final Queue<Runnable> tasks = new ArrayDeque<Runnable>();
    public final Queue<Runnable> asyncTasks = new ArrayDeque<Runnable>();
    public final Prices prices;
    public final TableMenus menus;
    public InventoryView view;
    public int level;
    public float progress;
    public int totalScore;
    public int writes;

    public ServerFixture() throws Exception {
        this(LEGACY_PRICING + "base-xp: 25\nmax-cost: 1000000\n");
    }

    public ServerFixture(String config) throws Exception {
        reset(SERVER);
        when(SERVER.getLogger()).thenReturn(Logger.getLogger("EnchantXP-test"));
        when(SERVER.isPrimaryThread()).thenReturn(true);
        when(SERVER.getScheduler()).thenReturn(scheduler);
        when(plugin.getServer()).thenReturn(SERVER);
        manager = new SimplePluginManager(SERVER, null);
        when(SERVER.getPluginManager()).thenReturn(manager);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("EnchantXP-test"));
        when(SERVER.createInventory(any(InventoryHolder.class), anyInt(), anyString())).thenAnswer(call ->
                inventory(call.getArgument(0), call.getArgument(1)));
        ItemFactory factory = mock(ItemFactory.class);
        when(SERVER.getItemFactory()).thenReturn(factory);
        when(factory.getItemMeta(any(Material.class))).thenAnswer(call ->
                (call.getArgument(0) == Material.ENCHANTED_BOOK ? new MemoryBookMeta() : new MemoryItemMeta()).meta());
        when(factory.isApplicable(any(ItemMeta.class), any(Material.class))).thenReturn(true);
        when(factory.asMetaFor(any(ItemMeta.class), any(Material.class))).thenAnswer(call -> {
            ItemMeta meta = call.getArgument(0);
            if (call.getArgument(1) == Material.ENCHANTED_BOOK && !(meta instanceof EnchantmentStorageMeta)) {
                MemoryBookMeta book = new MemoryBookMeta();
                if (meta != null) {
                    book.setDisplayName(meta.getDisplayName());
                    book.setItemName(meta.getItemName());
                    book.setLore(meta.getLore());
                    book.setUnbreakable(meta.isUnbreakable());
                    book.addItemFlags(meta.getItemFlags().toArray(new org.bukkit.inventory.ItemFlag[0]));
                }
                return book.meta();
            }
            return meta.clone();
        });
        when(factory.equals(any(), any())).thenAnswer(call -> metaEquals(call.getArgument(0), call.getArgument(1)));
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(SERVER.getPlayer(player.getUniqueId())).thenReturn(player);
        when(player.isOnline()).thenReturn(true);
        when(SERVER.getOnlinePlayers()).thenAnswer(call ->
                player.isOnline() ? Collections.singletonList(player) : Collections.emptyList());
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.hasPermission(EnchantAccess.USE_PERMISSION)).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getSize()).thenReturn(41);
        when(inventory.getItem(anyInt())).thenAnswer(call -> items.get(call.getArgument(0)));
        doAnswer(call -> { items.put(call.getArgument(0), call.getArgument(1)); writes++; return null; }).when(inventory).setItem(anyInt(), nullable(ItemStack.class));
        when(player.getLocation()).thenAnswer(call -> new Location(world, 0.5, 64, 1.5));
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.getMinHeight()).thenReturn(-64);
        when(world.getMaxHeight()).thenReturn(320);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(block);
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        when(block.getType()).thenReturn(Material.ENCHANTING_TABLE);
        when(block.getLocation()).thenAnswer(call -> new Location(world, 0, 64, 0));
        when(player.getLevel()).thenAnswer(call -> level);
        when(player.getExp()).thenAnswer(call -> progress);
        when(player.getTotalExperience()).thenAnswer(call -> totalScore);
        doAnswer(call -> { level = call.getArgument(0); return null; }).when(player).setLevel(anyInt());
        doAnswer(call -> { progress = call.getArgument(0); return null; }).when(player).setExp(anyFloat());
        doAnswer(call -> { totalScore = call.getArgument(0); return null; }).when(player).setTotalExperience(anyInt());
        when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenAnswer(call -> { tasks.add(call.getArgument(1)); return mock(BukkitTask.class); });
        when(scheduler.runTaskAsynchronously(eq(plugin), any(Runnable.class))).thenAnswer(call -> {
            asyncTasks.add(call.getArgument(1)); return mock(BukkitTask.class);
        });
        doAnswer(call -> { tasks.clear(); return null; }).when(scheduler).cancelTasks(plugin);
        Settings settings = Settings.read(yaml(config));
        prices = settings.prices();
        menus = new TableMenus(plugin, settings);
        view = new View(inventory(null, 9));
        when(player.getOpenInventory()).thenAnswer(call -> view);
        when(player.openInventory(any(Inventory.class))).thenAnswer(call -> {
            InventoryView old = view;
            menus.close(new InventoryCloseEvent(old));
            view = new View(wrapper(call.getArgument(0)));
            return view;
        });
        doAnswer(call -> {
            menus.close(new InventoryCloseEvent(view));
            view = new View(inventory(null, 9));
            return null;
        }).when(player).closeInventory();
        items.put(0, new ItemStack(Material.DIAMOND_SWORD));
        balance(1000);
    }

    public void balance(int value) {
        Experience.Balance balance = Experience.balance(value);
        level = balance.level();
        progress = balance.progress();
        totalScore = 987654321;
    }

    void fillStorage() {
        for (int slot = 0; slot < EnchantSession.STORAGE_SIZE; slot++) {
            items.putIfAbsent(slot, new ItemStack(Material.DIRT, 64));
        }
    }

    EnchantSession session() {
        return new EnchantSession(player.getUniqueId(), 0, items.get(0), block.getLocation());
    }

    public void open() {
        openTable();
        if (menu() != null && menu().page == MenuStage.ITEM) {
            select(0, ClickType.LEFT);
            tick();
        }
    }

    public void openTable() {
        dispatchInteraction(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, items.get(0), block, BlockFace.UP, EquipmentSlot.HAND));
        tick();
    }

    public void dispatchInteraction(PlayerInteractEvent event) {
        try {
            EventHandler handler = TableMenus.class.getMethod("interact", PlayerInteractEvent.class)
                    .getAnnotation(EventHandler.class);
            RegisteredListener registration = new RegisteredListener(menus,
                    (listener, dispatched) -> ((TableMenus) listener).interact((PlayerInteractEvent) dispatched),
                    handler.priority(), plugin, handler.ignoreCancelled());
            registration.callEvent(event);
        } catch (ReflectiveOperationException | EventException failure) {
            throw new AssertionError("Cannot dispatch table interaction", failure);
        }
    }

    public InventoryClickEvent select(int slot, ClickType click) {
        int rawSlot = view.getTopInventory().getSize() + (slot < 9 ? 27 + slot : slot - 9);
        return click(rawSlot, click);
    }

    public void tick() {
        int count = tasks.size();
        for (int i = 0; i < count; i++) { tasks.remove().run(); }
    }

    MenuHolder menu() { return (MenuHolder) view.getTopInventory().getHolder(); }

    public InventoryHolder menuIdentity() { return view.getTopInventory().getHolder(); }

    public int confirmSlot() { return menu().layout.confirm; }

    public InventoryView orphanView(Player owner) {
        MenuLayout layout = new MenuLayout(6);
        MenuHolder holder = new MenuHolder(menus, layout,
                new EnchantSession(owner.getUniqueId(), 0, block.getLocation()),
                new MenuHolder.Route(MenuStage.ITEM, null, 0, 0), new MenuHolder.Pagination(0, 0, layout.capacity()), null);
        InventoryView result = mock(InventoryView.class);
        Inventory top = inventory(holder, 54);
        when(result.getTopInventory()).thenReturn(top);
        when(result.getPlayer()).thenReturn(owner);
        return result;
    }

    public InventoryClickEvent click(int slot, ClickType click) {
        InventoryClickEvent event = new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, slot, click, InventoryAction.PICKUP_ALL);
        menus.click(event);
        return event;
    }

    public void confirmPage() {
        open();
        int enchantSlot = menu().choices.entrySet().stream().filter(entry -> entry.getValue().equals(SHARPNESS)).findFirst().get().getKey();
        click(enchantSlot, ClickType.LEFT);
        tick();
        click(11, ClickType.LEFT);
        tick();
    }

    private static boolean metaEquals(ItemMeta first, ItemMeta second) {
        MemoryItemMeta empty = new MemoryItemMeta();
        return (first == null ? empty.serialize() : first.serialize()).equals(second == null ? empty.serialize() : second.serialize());
    }

    private static Inventory inventory(InventoryHolder holder, int size) {
        Inventory result = mock(Inventory.class);
        Map<Integer, ItemStack> contents = new HashMap<Integer, ItemStack>();
        when(result.getHolder()).thenReturn(holder);
        when(result.getSize()).thenReturn(size);
        when(result.getItem(anyInt())).thenAnswer(call -> contents.get(call.getArgument(0)));
        doAnswer(call -> { contents.put(call.getArgument(0), call.getArgument(1)); return null; }).when(result).setItem(anyInt(), nullable(ItemStack.class));
        return result;
    }

    private static Inventory wrapper(Inventory backing) {
        Inventory result = mock(Inventory.class);
        when(result.getHolder()).thenAnswer(call -> backing.getHolder());
        when(result.getSize()).thenAnswer(call -> backing.getSize());
        when(result.getItem(anyInt())).thenAnswer(call -> backing.getItem(call.getArgument(0)));
        doAnswer(call -> {
            backing.setItem(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(result).setItem(anyInt(), any(ItemStack.class));
        return result;
    }

    public final class View implements InventoryView {
        private final Inventory top;
        private final Player owner;
        private final Inventory bottom;
        private String title = "";
        public View(Inventory top) { this(top, inventory, player); }
        public View(Inventory top, Inventory bottom, Player owner) { this.top = top; this.bottom = bottom; this.owner = owner; }
        @Override public Inventory getTopInventory() { return top; }
        @Override public Inventory getBottomInventory() { return bottom; }
        @Override public HumanEntity getPlayer() { return owner; }
        @Override public InventoryType getType() { return InventoryType.CHEST; }
        @Override public void setItem(int slot, ItemStack item) { getInventory(slot).setItem(convertSlot(slot), item); }
        @Override public ItemStack getItem(int slot) { return getInventory(slot).getItem(convertSlot(slot)); }
        @Override public void setCursor(ItemStack item) { owner.setItemOnCursor(item); }
        @Override public ItemStack getCursor() { return owner.getItemOnCursor(); }
        @Override public Inventory getInventory(int slot) { return slot < 0 ? null : slot < top.getSize() ? top : bottom; }
        @Override public int convertSlot(int slot) {
            int offset = slot - top.getSize();
            return offset < 0 ? slot : offset < 27 ? offset + 9 : offset - 27;
        }
        @Override public InventoryType.SlotType getSlotType(int slot) { return InventoryType.SlotType.CONTAINER; }
        @Override public void close() { owner.closeInventory(); }
        @Override public int countSlots() { return top.getSize() + bottom.getSize(); }
        @Override public boolean setProperty(Property property, int value) { return false; }
        @Override public String getTitle() { return title; }
        @Override public String getOriginalTitle() { return ""; }
        @Override public void setTitle(String value) { title = value; }
    }

    private static Registry<?> registry(Class<?> type) {
        if (type == Enchantment.class) {
            return new TestRegistry<>(key -> new TestEnchantment(key));
        }
        if (type == Sound.class) {
            return new TestRegistry<>(key -> switch (key.toString()) {
                case "minecraft:ui.button.click", "minecraft:block.enchantment_table.use",
                     "minecraft:entity.villager.no", "minecraft:block.note_block.harp",
                     "minecraft:item.lead.untied", "minecraft:item.lead.tied" -> new TestSound(key);
                default -> null;
            });
        }
        if (type == ItemType.class) {
            return new TestRegistry<>(key -> {
                Material material = Material.getMaterial(key.getKey().toUpperCase(Locale.ROOT));
                if (material == null || material == Material.WATER) {
                    return null;
                }
                return mock(ItemType.class, call -> switch (call.getMethod().getName()) {
                    case "getMaxStackSize" -> 64;
                    case "getMaxDurability" -> switch (material) {
                        case DIAMOND_SWORD -> (short) 1561;
                        case WOODEN_SWORD -> (short) 59;
                        case BOW -> (short) 384;
                        default -> (short) 0;
                    };
                    default -> RETURNS_DEFAULTS.answer(call);
                });
            });
        }
        if (type == BlockType.class) {
            return new TestRegistry<>(key -> mock(BlockType.class, call -> switch (call.getMethod().getName()) {
                case "isAir" -> key.getKey().equals("air") || key.getKey().equals("cave_air") || key.getKey().equals("void_air");
                default -> RETURNS_DEFAULTS.answer(call);
            }));
        }
        return new TestRegistry<Keyed>(key -> null);
    }

    private static final class TestRegistry<T extends Keyed> implements Registry<T> {
        private final Map<NamespacedKey, T> values = new HashMap<>();
        private final Function<NamespacedKey, T> factory;
        TestRegistry(Function<NamespacedKey, T> factory) { this.factory = factory; }
        @Override public T get(NamespacedKey key) {
            T value = values.get(key);
            if (value == null) {
                value = factory.apply(key);
                if (value != null) {
                    values.put(key, value);
                }
            }
            return value;
        }
        @Override public T getOrThrow(NamespacedKey key) {
            // Unused static API constants need not be present in this fixture.
            return key.getKey().contains(".") ? get(key) : values.get(key);
        }
        @Override public Stream<T> stream() { return values.values().stream(); }
        @Override public Iterator<T> iterator() { return stream().iterator(); }
    }

    private record TestSound(NamespacedKey key) implements Sound {
        @Override public NamespacedKey getKey() { return key; }
        @Override public NamespacedKey getKeyOrNull() { return key; }
        @Override public NamespacedKey getKeyOrThrow() { return key; }
        @Override public boolean isRegistered() { return true; }
        @Override public String name() { return key.getKey(); }
        @Override public int ordinal() { return 0; }
        @Override public int compareTo(Sound other) { return name().compareTo(other.name()); }
    }

    private static final class TestEnchantment extends Enchantment {
        private final NamespacedKey key;
        TestEnchantment(NamespacedKey key) { this.key = key; }
        @Override public NamespacedKey getKey() { return key; }
        @Override public NamespacedKey getKeyOrNull() { return key; }
        @Override public NamespacedKey getKeyOrThrow() { return key; }
        @Override public boolean isRegistered() { return true; }
        @Override public String getTranslationKey() { return "enchantment." + key.getNamespace() + "." + key.getKey(); }
        @Override public String getName() { return key.getKey(); }
        @Override public int getMaxLevel() { return this == ServerFixture.SHARPNESS || this == ServerFixture.SMITE || this == CUSTOM ? 5 : 3; }
        @Override public int getStartLevel() { return 1; }
        @Override public EnchantmentTarget getItemTarget() { return EnchantmentTarget.WEAPON; }
        @Override public boolean isTreasure() { return false; }
        @Override public boolean isCursed() { return false; }
        @Override public boolean conflictsWith(Enchantment other) { return this == ServerFixture.SMITE && other.equals(ServerFixture.SHARPNESS); }
        @Override public boolean canEnchantItem(ItemStack item) {
            return ((this == ServerFixture.SHARPNESS || this == ServerFixture.SMITE || this == ServerFixture.UNBREAKING || this == CUSTOM) && item.getType() == Material.DIAMOND_SWORD) ||
                    (key.getKey().equals("riptide") && item.getType() == Material.TRIDENT);
        }
    }
}
