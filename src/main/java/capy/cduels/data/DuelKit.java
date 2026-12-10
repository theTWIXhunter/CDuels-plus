/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Material
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.PlayerInventory
 */
package capy.cduels.data;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public class DuelKit {
    private final String name;
    private final ItemStack[] storageContents;
    private final ItemStack helmet;
    private final ItemStack chestplate;
    private final ItemStack leggings;
    private final ItemStack boots;
    private final ItemStack offhand;

    public DuelKit(String name, ItemStack[] storageContents, ItemStack helmet, ItemStack chestplate, ItemStack leggings, ItemStack boots, ItemStack offhand) {
        this.name = name;
        this.storageContents = DuelKit.cloneArray(storageContents);
        this.helmet = DuelKit.cloneItem(helmet);
        this.chestplate = DuelKit.cloneItem(chestplate);
        this.leggings = DuelKit.cloneItem(leggings);
        this.boots = DuelKit.cloneItem(boots);
        this.offhand = DuelKit.cloneItem(offhand);
    }

    public String getName() {
        return this.name;
    }

    public ItemStack[] getStorageContents() {
        return DuelKit.cloneArray(this.storageContents);
    }

    public void apply(Player player) {
        PlayerInventory inventory = player.getInventory();
        inventory.setStorageContents(this.getStorageContents());
        inventory.setHelmet(DuelKit.cloneItem(this.helmet));
        inventory.setChestplate(DuelKit.cloneItem(this.chestplate));
        inventory.setLeggings(DuelKit.cloneItem(this.leggings));
        inventory.setBoots(DuelKit.cloneItem(this.boots));
        inventory.setItemInOffHand(DuelKit.cloneItem(this.offhand));
        player.updateInventory();
    }

    public ItemStack[] toEditorContents() {
        ItemStack[] contents = new ItemStack[54];
        System.arraycopy(this.storageContents, 0, contents, 0, Math.min(this.storageContents.length, 36));
        contents[36] = DuelKit.cloneItem(this.helmet);
        contents[37] = DuelKit.cloneItem(this.chestplate);
        contents[38] = DuelKit.cloneItem(this.leggings);
        contents[39] = DuelKit.cloneItem(this.boots);
        contents[40] = DuelKit.cloneItem(this.offhand);
        return contents;
    }

    public static DuelKit fromPlayer(String name, Player player) {
        PlayerInventory inventory = player.getInventory();
        return new DuelKit(name, inventory.getStorageContents(), inventory.getHelmet(), inventory.getChestplate(), inventory.getLeggings(), inventory.getBoots(), inventory.getItemInOffHand());
    }

    public static DuelKit fromEditor(String name, ItemStack[] contents) {
        ItemStack[] storage = new ItemStack[36];
        System.arraycopy(contents, 0, storage, 0, Math.min(36, contents.length));
        return new DuelKit(name, storage, DuelKit.safe(contents, 36), DuelKit.safe(contents, 37), DuelKit.safe(contents, 38), DuelKit.safe(contents, 39), DuelKit.safe(contents, 40));
    }

    public ItemStack getPreviewIcon() {
        for (ItemStack itemStack : this.storageContents) {
            if (itemStack == null || itemStack.getType() == Material.AIR) continue;
            return itemStack.clone();
        }
        return new ItemStack(Material.DIAMOND_SWORD);
    }

    private static ItemStack safe(ItemStack[] contents, int index) {
        return index < contents.length ? DuelKit.cloneItem(contents[index]) : null;
    }

    private static ItemStack[] cloneArray(ItemStack[] source) {
        ItemStack[] copy = new ItemStack[source == null ? 0 : source.length];
        if (source != null) {
            for (int index = 0; index < source.length; ++index) {
                copy[index] = DuelKit.cloneItem(source[index]);
            }
        }
        return copy;
    }

    private static ItemStack cloneItem(ItemStack itemStack) {
        return itemStack == null || itemStack.getType() == Material.AIR ? null : itemStack.clone();
    }
}

