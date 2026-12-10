/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.GameMode
 *  org.bukkit.Location
 *  org.bukkit.entity.Player
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.PlayerInventory
 */
package capy.cduels.data;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public class PlayerStateSnapshot {
    private final ItemStack[] storageContents;
    private final ItemStack helmet;
    private final ItemStack chestplate;
    private final ItemStack leggings;
    private final ItemStack boots;
    private final ItemStack offhand;
    private final Location location;
    private final GameMode gameMode;
    private final double health;
    private final int foodLevel;
    private final float saturation;
    private final int level;
    private final float experience;

    public PlayerStateSnapshot(Player player) {
        PlayerInventory inventory = player.getInventory();
        this.storageContents = PlayerStateSnapshot.cloneItems(inventory.getStorageContents());
        this.helmet = PlayerStateSnapshot.cloneItem(inventory.getHelmet());
        this.chestplate = PlayerStateSnapshot.cloneItem(inventory.getChestplate());
        this.leggings = PlayerStateSnapshot.cloneItem(inventory.getLeggings());
        this.boots = PlayerStateSnapshot.cloneItem(inventory.getBoots());
        this.offhand = PlayerStateSnapshot.cloneItem(inventory.getItemInOffHand());
        this.location = player.getLocation().clone();
        this.gameMode = player.getGameMode();
        this.health = player.getHealth();
        this.foodLevel = player.getFoodLevel();
        this.saturation = player.getSaturation();
        this.level = player.getLevel();
        this.experience = player.getExp();
    }

    public void restore(Player player) {
        PlayerInventory inventory = player.getInventory();
        inventory.setStorageContents(PlayerStateSnapshot.cloneItems(this.storageContents));
        inventory.setHelmet(PlayerStateSnapshot.cloneItem(this.helmet));
        inventory.setChestplate(PlayerStateSnapshot.cloneItem(this.chestplate));
        inventory.setLeggings(PlayerStateSnapshot.cloneItem(this.leggings));
        inventory.setBoots(PlayerStateSnapshot.cloneItem(this.boots));
        inventory.setItemInOffHand(PlayerStateSnapshot.cloneItem(this.offhand));
        player.setGameMode(this.gameMode);
        player.setFoodLevel(this.foodLevel);
        player.setSaturation(this.saturation);
        player.setLevel(this.level);
        player.setExp(this.experience);
        if (this.location != null && this.location.getWorld() != null) {
            player.teleport(this.location);
        }
        double maxHealth = player.getMaxHealth();
        player.setHealth(Math.min(this.health, maxHealth));
        player.updateInventory();
    }

    private static ItemStack[] cloneItems(ItemStack[] items) {
        ItemStack[] copy = new ItemStack[items.length];
        for (int index = 0; index < items.length; ++index) {
            copy[index] = PlayerStateSnapshot.cloneItem(items[index]);
        }
        return copy;
    }

    private static ItemStack cloneItem(ItemStack itemStack) {
        return itemStack == null ? null : itemStack.clone();
    }
}

