/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.Material
 *  org.bukkit.configuration.ConfigurationSection
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.InventoryHolder
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.ItemMeta
 *  org.bukkit.plugin.java.JavaPlugin
 */
package capy.cduels.data;

import capy.cduels.data.DuelKit;
import capy.cduels.data.MenuService;
import capy.cduels.gui.KitEditorHolder;
import capy.cduels.gui.KitEditorLayoutHolder;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

public class KitManager {
    private final JavaPlugin plugin;
    private final MenuService menus;
    private final File file;
    private final Map<String, DuelKit> kits = new LinkedHashMap<String, DuelKit>();
    private final Map<UUID, KitEditorSession> sessions = new LinkedHashMap<UUID, KitEditorSession>();

    public KitManager(JavaPlugin plugin, MenuService menus) {
        this.plugin = plugin;
        this.menus = menus;
        this.file = new File(plugin.getDataFolder(), "kits.yml");
        this.load();
    }

    public void load() {
        this.kits.clear();
        YamlConfiguration configuration = YamlConfiguration.loadConfiguration((File)this.file);
        ConfigurationSection section = configuration.getConfigurationSection("kits");
        if (section == null) {
            return;
        }
        for (String name : section.getKeys(false)) {
            ConfigurationSection kitSection = section.getConfigurationSection(name);
            if (kitSection == null) continue;
            List storageList = kitSection.getList("storage", new ArrayList());
            ItemStack[] storage = KitManager.toArray(storageList, 36);
            ItemStack helmet = kitSection.getItemStack("helmet");
            ItemStack chestplate = kitSection.getItemStack("chestplate");
            ItemStack leggings = kitSection.getItemStack("leggings");
            ItemStack boots = kitSection.getItemStack("boots");
            ItemStack offhand = kitSection.getItemStack("offhand");
            this.kits.put(name.toLowerCase(), new DuelKit(name, storage, helmet, chestplate, leggings, boots, offhand));
        }
    }

    public void save() {
        YamlConfiguration configuration = new YamlConfiguration();
        for (DuelKit kit : this.kits.values()) {
            String path = "kits." + kit.getName();
            configuration.set(path + ".storage", KitManager.toList(kit.getStorageContents()));
            ItemStack[] editor = kit.toEditorContents();
            configuration.set(path + ".helmet", (Object)editor[36]);
            configuration.set(path + ".chestplate", (Object)editor[37]);
            configuration.set(path + ".leggings", (Object)editor[38]);
            configuration.set(path + ".boots", (Object)editor[39]);
            configuration.set(path + ".offhand", (Object)editor[40]);
        }
        try {
            configuration.save(this.file);
        }
        catch (IOException exception) {
            this.plugin.getLogger().severe("Failed to save kits.yml: " + exception.getMessage());
        }
    }

    public List<String> getKitNames() {
        ArrayList<String> names = new ArrayList<String>();
        for (DuelKit kit : this.kits.values()) {
            names.add(kit.getName());
        }
        return names;
    }

    public DuelKit getKit(String name) {
        return this.kits.get(name.toLowerCase());
    }

    public boolean removeKit(String name) {
        DuelKit removed = this.kits.remove(name.toLowerCase());
        if (removed != null) {
            this.save();
            return true;
        }
        return false;
    }

    public void saveKit(DuelKit kit) {
        this.kits.put(kit.getName().toLowerCase(), kit);
        this.save();
    }

    public boolean openCreateEditor(Player player, String kitName) {
        return this.openEditor(player, kitName, null);
    }

    public boolean openEditEditor(Player player, String kitName) {
        return this.openEditor(player, kitName, this.getKit(kitName));
    }

    private boolean openEditor(Player player, String kitName, DuelKit kit) {
        int index;
        if (kitName == null || kitName.isBlank()) {
            return false;
        }
        int size = this.menus.integer("menus.kit-editor.size", 54);
        Inventory inventory = Bukkit.createInventory((InventoryHolder)new KitEditorHolder(kitName), (int)size, (String)this.menus.colored("menus.kit-editor.title", "&8Kit Editor: %kit%", "%kit%", kitName));
        KitEditorHolder holder = (KitEditorHolder)inventory.getHolder();
        if (holder != null) {
            holder.setInventory(inventory);
        }
        ItemStack[] contents = kit == null ? new ItemStack[size] : kit.toEditorContents();
        int editableEnd = Math.min(size, 41);
        for (index = 0; index < editableEnd; ++index) {
            inventory.setItem(index, index < contents.length ? KitManager.cloneItem(contents[index]) : null);
        }
        inventory.setItem(this.menus.integer("menus.kit-editor.buttons.layout-help.slot", 41), this.menus.item("menus.kit-editor.buttons.layout-help", Material.BOOK, "&bLayout Guide", "&7Open a menu with example slots.", new String[0]));
        inventory.setItem(this.menus.integer("menus.kit-editor.buttons.save.slot", 45), this.menus.item("menus.kit-editor.buttons.save", Material.LIME_CONCRETE, "&aSave Kit", "&7Click to save this kit.", new String[0]));
        inventory.setItem(this.menus.integer("menus.kit-editor.buttons.cancel.slot", 49), this.menus.item("menus.kit-editor.buttons.cancel", Material.RED_CONCRETE, "&cCancel", "&7Discard changes and close.", new String[0]));
        for (index = editableEnd; index < size; ++index) {
            if (inventory.getItem(index) != null) continue;
            inventory.setItem(index, KitManager.createPlaceholder());
        }
        this.sessions.put(player.getUniqueId(), new KitEditorSession(player.getUniqueId(), kitName, inventory));
        player.openInventory(inventory);
        return true;
    }

    public boolean openLayoutGuide(Player player) {
        KitEditorSession session = this.getSession(player.getUniqueId());
        if (session == null) {
            return false;
        }
        int size = Math.max(54, this.menus.integer("menus.kit-editor-layout.size", 54));
        Inventory inventory = Bukkit.createInventory((InventoryHolder)new KitEditorLayoutHolder(session.getKitName()), (int)size, (String)this.menus.colored("menus.kit-editor-layout.title", "&8Kit Layout Guide", new String[0]));
        KitEditorLayoutHolder holder = (KitEditorLayoutHolder)inventory.getHolder();
        if (holder != null) {
            holder.setInventory(inventory);
        }
        inventory.setItem(this.menus.integer("menus.kit-editor-layout.entries.helmet.slot", 36), this.menus.item("menus.kit-editor-layout.entries.helmet", Material.LEATHER_HELMET, "&eHelmet Slot", "&7In the editor, put helmet items in slot &f36&7.", new String[0]));
        inventory.setItem(this.menus.integer("menus.kit-editor-layout.entries.chestplate.slot", 37), this.menus.item("menus.kit-editor-layout.entries.chestplate", Material.LEATHER_CHESTPLATE, "&eChestplate Slot", "&7In the editor, put chestplates in slot &f37&7.", new String[0]));
        inventory.setItem(this.menus.integer("menus.kit-editor-layout.entries.leggings.slot", 38), this.menus.item("menus.kit-editor-layout.entries.leggings", Material.LEATHER_LEGGINGS, "&eLeggings Slot", "&7In the editor, put leggings in slot &f38&7.", new String[0]));
        inventory.setItem(this.menus.integer("menus.kit-editor-layout.entries.boots.slot", 39), this.menus.item("menus.kit-editor-layout.entries.boots", Material.LEATHER_BOOTS, "&eBoots Slot", "&7In the editor, put boots in slot &f39&7.", new String[0]));
        inventory.setItem(this.menus.integer("menus.kit-editor-layout.entries.offhand.slot", 40), this.menus.item("menus.kit-editor-layout.entries.offhand", Material.SHIELD, "&eOffhand Slot", "&7In the editor, put offhand item in slot &f40&7.", new String[0]));
        inventory.setItem(this.layoutBackSlot(), this.menus.item("menus.kit-editor-layout.buttons.back", Material.OAK_DOOR, "&eBack", "&7Return to kit editor.", new String[0]));
        inventory.setItem(this.layoutCloseSlot(), this.menus.item("menus.kit-editor-layout.buttons.close", Material.BARRIER, "&cClose", "&7Close this menu.", new String[0]));
        if (this.menus.bool("menus.kit-editor-layout.filler.enabled", this.menus.bool("menus.kit-editor.filler.enabled", true))) {
            ItemStack filler = KitManager.createPlaceholder();
            for (int index = 0; index < size; ++index) {
                if (inventory.getItem(index) != null) continue;
                inventory.setItem(index, filler);
            }
        }
        player.openInventory(inventory);
        return true;
    }

    public KitEditorSession getSession(UUID playerId) {
        return this.sessions.get(playerId);
    }

    public void removeSession(UUID playerId) {
        this.sessions.remove(playerId);
    }

    public void markCancel(UUID playerId) {
        KitEditorSession session = this.sessions.get(playerId);
        if (session != null) {
            session.setCancelled(true);
        }
    }

    public boolean saveSession(UUID playerId, Inventory inventory) {
        KitEditorSession session = this.sessions.remove(playerId);
        if (session == null || session.isCancelled()) {
            return false;
        }
        DuelKit kit = DuelKit.fromEditor(session.getKitName(), inventory.getContents());
        this.saveKit(kit);
        return true;
    }

    public boolean hasKit(String name) {
        return this.kits.containsKey(name.toLowerCase());
    }

    public int editorLayoutHelpSlot() {
        return this.menus.integer("menus.kit-editor.buttons.layout-help.slot", 41);
    }

    public int editorSaveSlot() {
        return this.menus.integer("menus.kit-editor.buttons.save.slot", 45);
    }

    public int editorCancelSlot() {
        return this.menus.integer("menus.kit-editor.buttons.cancel.slot", 49);
    }

    public int layoutBackSlot() {
        return this.menus.integer("menus.kit-editor-layout.buttons.back.slot", 45);
    }

    public int layoutCloseSlot() {
        return this.menus.integer("menus.kit-editor-layout.buttons.close.slot", 49);
    }

    private static ItemStack[] toArray(List<?> list, int size) {
        ItemStack[] items = new ItemStack[size];
        for (int index = 0; index < size && index < list.size(); ++index) {
            ItemStack itemStack;
            Object object = list.get(index);
            if (!(object instanceof ItemStack)) continue;
            items[index] = itemStack = (ItemStack)object;
        }
        return items;
    }

    private static List<ItemStack> toList(ItemStack[] items) {
        ArrayList<ItemStack> list = new ArrayList<ItemStack>();
        Collections.addAll(list, items);
        return list;
    }

    private static ItemStack cloneItem(ItemStack itemStack) {
        return itemStack == null || itemStack.getType() == Material.AIR ? null : itemStack.clone();
    }

    private static ItemStack createPlaceholder() {
        ItemStack stack = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public static class KitEditorSession {
        private final UUID playerId;
        private final String kitName;
        private final Inventory inventory;
        private boolean cancelled;

        public KitEditorSession(UUID playerId, String kitName, Inventory inventory) {
            this.playerId = playerId;
            this.kitName = kitName;
            this.inventory = inventory;
        }

        public UUID getPlayerId() {
            return this.playerId;
        }

        public String getKitName() {
            return this.kitName;
        }

        public Inventory getInventory() {
            return this.inventory;
        }

        public boolean isCancelled() {
            return this.cancelled;
        }

        public void setCancelled(boolean cancelled) {
            this.cancelled = cancelled;
        }
    }
}

