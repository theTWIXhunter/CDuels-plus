/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 */
package capy.cduels.data;

import org.bukkit.Location;

public class Arena {
    private final String name;
    private String worldName;
    private Location spawnOne;
    private Location spawnTwo;
    private Location regionCornerOne;
    private Location regionCornerTwo;
    private boolean restoreRegion;
    private boolean disabled;

    public Arena(String name, String worldName) {
        this.name = name;
        this.worldName = worldName;
    }

    public String getName() {
        return this.name;
    }

    public String getWorldName() {
        return this.worldName;
    }

    public void setWorldName(String worldName) {
        this.worldName = worldName;
    }

    public Location getSpawnOne() {
        return this.spawnOne;
    }

    public void setSpawnOne(Location spawnOne) {
        this.spawnOne = spawnOne;
    }

    public Location getSpawnTwo() {
        return this.spawnTwo;
    }

    public void setSpawnTwo(Location spawnTwo) {
        this.spawnTwo = spawnTwo;
    }

    public Location getRegionCornerOne() {
        return this.regionCornerOne;
    }

    public void setRegionCornerOne(Location regionCornerOne) {
        this.regionCornerOne = regionCornerOne == null ? null : regionCornerOne.clone();
        if (!this.hasRegion()) {
            this.restoreRegion = false;
        }
    }

    public Location getRegionCornerTwo() {
        return this.regionCornerTwo;
    }

    public void setRegionCornerTwo(Location regionCornerTwo) {
        this.regionCornerTwo = regionCornerTwo == null ? null : regionCornerTwo.clone();
        if (!this.hasRegion()) {
            this.restoreRegion = false;
        }
    }

    public boolean hasRegion() {
        return this.regionCornerOne != null
            && this.regionCornerTwo != null
            && this.regionCornerOne.getWorld() != null
            && this.regionCornerTwo.getWorld() != null
            && this.regionCornerOne.getWorld().getUID().equals(this.regionCornerTwo.getWorld().getUID())
            && (this.worldName == null || this.worldName.equalsIgnoreCase(this.regionCornerOne.getWorld().getName()));
    }

    public boolean isRegionRestoreEnabled() {
        return this.restoreRegion && this.hasRegion();
    }

    public boolean isDisabled() {
        return this.disabled;
    }

    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }

    public boolean contains(Location location) {
        if (!this.hasRegion() || location == null || location.getWorld() == null
            || !this.regionCornerOne.getWorld().getUID().equals(location.getWorld().getUID())) {
            return false;
        }
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        return x >= Math.min(this.regionCornerOne.getBlockX(), this.regionCornerTwo.getBlockX())
            && x <= Math.max(this.regionCornerOne.getBlockX(), this.regionCornerTwo.getBlockX())
            && y >= Math.min(this.regionCornerOne.getBlockY(), this.regionCornerTwo.getBlockY())
            && y <= Math.max(this.regionCornerOne.getBlockY(), this.regionCornerTwo.getBlockY())
            && z >= Math.min(this.regionCornerOne.getBlockZ(), this.regionCornerTwo.getBlockZ())
            && z <= Math.max(this.regionCornerOne.getBlockZ(), this.regionCornerTwo.getBlockZ());
    }

    public boolean isBelowRegion(Location location) {
        return this.hasRegion()
            && location != null
            && location.getWorld() != null
            && this.regionCornerOne.getWorld().getUID().equals(location.getWorld().getUID())
            && location.getBlockY() < Math.min(this.regionCornerOne.getBlockY(), this.regionCornerTwo.getBlockY());
    }

    public void setRegionRestoreEnabled(boolean restoreRegion) {
        this.restoreRegion = restoreRegion && this.hasRegion();
    }

    public boolean isReady() {
        return this.spawnOne != null && this.spawnTwo != null && this.spawnOne.getWorld() != null && this.spawnTwo.getWorld() != null;
    }
}

