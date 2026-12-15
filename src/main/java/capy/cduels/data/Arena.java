/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 */
package capy.cduels.data;

import org.bukkit.Location;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Arena {
    private final String name;
    private String worldName;
    private final List<Location> playerSpawns = new ArrayList<>();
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
        return this.getPlayerSpawn(1);
    }

    public void setSpawnOne(Location spawnOne) {
        this.setPlayerSpawn(1, spawnOne);
    }

    public Location getSpawnTwo() {
        return this.getPlayerSpawn(2);
    }

    public void setSpawnTwo(Location spawnTwo) {
        this.setPlayerSpawn(2, spawnTwo);
    }

    public Location getPlayerSpawn(int number) {
        return number < 1 || number > this.playerSpawns.size() ? null : this.playerSpawns.get(number - 1);
    }

    public void setPlayerSpawn(int number, Location spawn) {
        if (number < 1) {
            return;
        }
        while (this.playerSpawns.size() < number) {
            this.playerSpawns.add(null);
        }
        this.playerSpawns.set(number - 1, spawn == null ? null : spawn.clone());
    }

    public int getPlayerSpawnCount() {
        int count = 0;
        while (count < this.playerSpawns.size() && this.playerSpawns.get(count) != null
            && this.playerSpawns.get(count).getWorld() != null) {
            count++;
        }
        return count;
    }

    public List<Location> getPlayerSpawns() {
        return Collections.unmodifiableList(new ArrayList<>(this.playerSpawns.subList(0, this.getPlayerSpawnCount())));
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
        return this.isReadyForPlayers(2);
    }

    public boolean isReadyForPlayers(int playerCount) {
        if (playerCount < 2 || this.getPlayerSpawnCount() < playerCount) {
            return false;
        }
        Location firstSpawn = this.getPlayerSpawn(1);
        if (firstSpawn == null || firstSpawn.getWorld() == null
            || this.worldName != null && !this.worldName.equalsIgnoreCase(firstSpawn.getWorld().getName())) {
            return false;
        }
        for (int number = 2; number <= playerCount; number++) {
            Location spawn = this.getPlayerSpawn(number);
            if (spawn == null || spawn.getWorld() == null
                || !firstSpawn.getWorld().getUID().equals(spawn.getWorld().getUID())) {
                return false;
            }
        }
        return true;
    }
}

