/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.plugin.PluginManager
 */
package capy.cduels.data;

import java.lang.reflect.Method;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

public final class WorldGuardSupport {
    private WorldGuardSupport() {
    }

    public static boolean isEnabled(PluginManager pluginManager) {
        Plugin plugin = pluginManager.getPlugin("WorldGuard");
        return plugin != null && plugin.isEnabled();
    }

    public static boolean isInsideRegion(Location location, String regionName) {
        if (location == null || location.getWorld() == null || regionName == null || regionName.isBlank()) {
            return true;
        }
        try {
            Class<?> worldGuardClass = Class.forName("com.sk89q.worldguard.WorldGuard");
            Object worldGuard = worldGuardClass.getMethod("getInstance", new Class[0]).invoke(null, new Object[0]);
            Object platform = worldGuardClass.getMethod("getPlatform", new Class[0]).invoke(worldGuard, new Object[0]);
            Object regionContainer = platform.getClass().getMethod("getRegionContainer", new Class[0]).invoke(platform, new Object[0]);
            Object query = regionContainer.getClass().getMethod("createQuery", new Class[0]).invoke(regionContainer, new Object[0]);
            Class<?> bukkitAdapterClass = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Method adaptMethod = bukkitAdapterClass.getMethod("adapt", Location.class);
            Object adapted = adaptMethod.invoke(null, location);
            Object applicableRegions = query.getClass().getMethod("getApplicableRegions", adapted.getClass()).invoke(query, adapted);
            Object regions = applicableRegions.getClass().getMethod("getRegions", new Class[0]).invoke(applicableRegions, new Object[0]);
            if (regions instanceof Iterable) {
                Iterable iterable = (Iterable)regions;
                for (Object region : iterable) {
                    Method getId = region.getClass().getMethod("getId", new Class[0]);
                    Object id = getId.invoke(region, new Object[0]);
                    if (id == null || !regionName.equalsIgnoreCase(id.toString())) continue;
                    return true;
                }
            }
        }
        catch (ReflectiveOperationException ignored) {
            return false;
        }
        return false;
    }
}

