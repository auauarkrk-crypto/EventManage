package com.penguinas.com.eventmanager.util;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

public class WGUtil {

    private final Plugin plugin;

    public WGUtil(Plugin plugin) {
        this.plugin = plugin;
    }

    public boolean hasWG() {
        return plugin.getServer().getPluginManager().getPlugin("WorldGuard") != null;
    }

    @SuppressWarnings("unchecked")
    public boolean hasRegionInRadius(Location center, int radius) {
        if (center == null) return false;
        if (!hasWG()) return false;
        try {
            Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
            Object wg = wgClass.getMethod("getInstance").invoke(null);
            Object platform = wgClass.getMethod("getPlatform").invoke(wg);
            Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
            Class<?> bukkitAdapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Method adaptMethod = bukkitAdapter.getMethod("adapt", World.class);
            Object weWorld = adaptMethod.invoke(null, center.getWorld());
            Method getManager = container.getClass().getMethod("get", Class.forName("com.sk89q.worldedit.world.World"));
            Object regionManager = getManager.invoke(container, weWorld);
            if (regionManager == null) return false;
            Method getRegions = regionManager.getClass().getMethod("getRegions");
            Object regions = getRegions.invoke(regionManager);
            if (regions instanceof Map) {
                Map<String, Object> map = (Map<String, Object>) regions;
                int cx = center.getBlockX(), cy = center.getBlockY(), cz = center.getBlockZ();
                for (Map.Entry<String, Object> entry : map.entrySet()) {
                    if ("__global__".equalsIgnoreCase(entry.getKey())) continue;
                    Object prot = entry.getValue();
                    Method getMin = prot.getClass().getMethod("getMinimumPoint");
                    Method getMax = prot.getClass().getMethod("getMaximumPoint");
                    Object min = getMin.invoke(prot);
                    Object max = getMax.invoke(prot);
                    Method gx = min.getClass().getMethod("getBlockX");
                    Method gy = min.getClass().getMethod("getBlockY");
                    Method gz = min.getClass().getMethod("getBlockZ");
                    int minx = ((Number) gx.invoke(min)).intValue();
                    int miny = ((Number) gy.invoke(min)).intValue();
                    int minz = ((Number) gz.invoke(min)).intValue();
                    int maxx = ((Number) gx.invoke(max)).intValue();
                    int maxy = ((Number) gy.invoke(max)).intValue();
                    int maxz = ((Number) gz.invoke(max)).intValue();
                    if (!(maxx < cx - radius || minx > cx + radius || maxz < cz - radius || minz > cz + radius || maxy < cy - radius || miny > cy + radius))
                        return true;
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("WGUtil.hasRegionInRadius failed: " + t.getMessage());
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    public boolean hasAnyRegionExceptGlobalInRadius(Location center, int radius) {
        if (center == null) return false;
        if (!hasWG()) return false;
        try {
            Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
            Object wg = wgClass.getMethod("getInstance").invoke(null);
            Object platform = wgClass.getMethod("getPlatform").invoke(wg);
            Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
            Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object weWorld = adapter.getMethod("adapt", World.class).invoke(null, center.getWorld());
            Object regionManager = container.getClass()
                    .getMethod("get", Class.forName("com.sk89q.worldedit.world.World"))
                    .invoke(container, weWorld);
            if (regionManager == null) return false;
            Map<String, Object> regions = (Map<String, Object>) regionManager.getClass().getMethod("getRegions").invoke(regionManager);
            int cx = center.getBlockX();
            int cy = center.getBlockY();
            int cz = center.getBlockZ();
            for (Map.Entry<String, Object> e : regions.entrySet()) {
                if ("__global__".equalsIgnoreCase(e.getKey())) continue;
                Object r = e.getValue();
                Object min = r.getClass().getMethod("getMinimumPoint").invoke(r);
                Object max = r.getClass().getMethod("getMaximumPoint").invoke(r);
                int minx = ((Number) min.getClass().getMethod("getBlockX").invoke(min)).intValue();
                int miny = ((Number) min.getClass().getMethod("getBlockY").invoke(min)).intValue();
                int minz = ((Number) min.getClass().getMethod("getBlockZ").invoke(min)).intValue();
                int maxx = ((Number) max.getClass().getMethod("getBlockX").invoke(max)).intValue();
                int maxy = ((Number) max.getClass().getMethod("getBlockY").invoke(max)).intValue();
                int maxz = ((Number) max.getClass().getMethod("getBlockZ").invoke(max)).intValue();
                if (!(maxx < cx - radius || minx > cx + radius || maxz < cz - radius || minz > cz + radius || maxy < cy - radius || miny > cy + radius))
                    return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    @SuppressWarnings("unchecked")
    public boolean canCreateRegion(Location min, Location max) {
        if (!hasWG()) return false;
        try {
            Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
            Object wg = wgClass.getMethod("getInstance").invoke(null);
            Object platform = wgClass.getMethod("getPlatform").invoke(wg);
            Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
            Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object weWorld = adapter.getMethod("adapt", World.class).invoke(null, min.getWorld());
            Object regionManager = container.getClass()
                    .getMethod("get", Class.forName("com.sk89q.worldedit.world.World"))
                    .invoke(container, weWorld);
            if (regionManager == null) return false;
            Map<String, Object> regions = (Map<String, Object>) regionManager.getClass().getMethod("getRegions").invoke(regionManager);
            int minx = min.getBlockX(), miny = min.getBlockY(), minz = min.getBlockZ();
            int maxx = max.getBlockX(), maxy = max.getBlockY(), maxz = max.getBlockZ();
            for (Map.Entry<String, Object> e : regions.entrySet()) {
                if ("__global__".equalsIgnoreCase(e.getKey())) continue;
                Object r = e.getValue();
                Object rmin = r.getClass().getMethod("getMinimumPoint").invoke(r);
                Object rmax = r.getClass().getMethod("getMaximumPoint").invoke(r);
                int rminx = ((Number) rmin.getClass().getMethod("getBlockX").invoke(rmin)).intValue();
                int rminy = ((Number) rmin.getClass().getMethod("getBlockY").invoke(rmin)).intValue();
                int rminz = ((Number) rmin.getClass().getMethod("getBlockZ").invoke(rmin)).intValue();
                int rmaxx = ((Number) rmax.getClass().getMethod("getBlockX").invoke(rmax)).intValue();
                int rmaxy = ((Number) rmax.getClass().getMethod("getBlockY").invoke(rmax)).intValue();
                int rmaxz = ((Number) rmax.getClass().getMethod("getBlockZ").invoke(rmax)).intValue();
                if (!(rmaxx < minx || rminx > maxx || rmaxz < minz || rminz > maxz || rmaxy < miny || rminy > maxy))
                    return false;
            }
            return true;
        } catch (Throwable ignored) {}
        return false;
    }

    @SuppressWarnings("unchecked")
    public String createRegion(String id, Location min, Location max) {
        try {
            if (!hasWG()) return null;
            Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
            Object wg = wgClass.getMethod("getInstance").invoke(null);
            Object platform = wgClass.getMethod("getPlatform").invoke(wg);
            Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
            Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object weWorld = adapter.getMethod("adapt", World.class).invoke(null, min.getWorld());
            Object regionManager = container.getClass()
                    .getMethod("get", Class.forName("com.sk89q.worldedit.world.World"))
                    .invoke(container, weWorld);
            if (regionManager == null) return null;
            Class<?> vec = Class.forName("com.sk89q.worldedit.math.BlockVector3");
            Object vmin = vec.getMethod("at", int.class, int.class, int.class)
                    .invoke(null, min.getBlockX(), min.getBlockY(), min.getBlockZ());
            Object vmax = vec.getMethod("at", int.class, int.class, int.class)
                    .invoke(null, max.getBlockX(), max.getBlockY(), max.getBlockZ());
            Class<?> cuboid = Class.forName("com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion");
            Constructor<?> ctor = cuboid.getConstructor(String.class, vec, vec);
            Object region = ctor.newInstance(id, vmin, vmax);
            regionManager.getClass()
                    .getMethod("addRegion", Class.forName("com.sk89q.worldguard.protection.regions.ProtectedRegion"))
                    .invoke(regionManager, region);
            return id;
        } catch (Throwable t) {
            plugin.getLogger().warning("WGUtil.createRegion failed: " + t.getMessage());
            return null;
        }
    }

    public void deleteRegion(String id, Location center) {
        try {
            if (!hasWG()) return;
            Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
            Object wg = wgClass.getMethod("getInstance").invoke(null);
            Object platform = wgClass.getMethod("getPlatform").invoke(wg);
            Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
            Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object weWorld = adapter.getMethod("adapt", World.class).invoke(null, center.getWorld());
            Object regionManager = container.getClass()
                    .getMethod("get", Class.forName("com.sk89q.worldedit.world.World"))
                    .invoke(container, weWorld);
            if (regionManager == null) return;
            regionManager.getClass().getMethod("removeRegion", String.class).invoke(regionManager, id);
        } catch (Throwable t) {
            plugin.getLogger().warning("WGUtil.deleteRegion failed: " + t.getMessage());
        }
    }

    private Object getRegionManagerForWorld(World world) throws Exception {
        Class<?> wgClass = Class.forName("com.sk89q.worldguard.WorldGuard");
        Object wg = wgClass.getMethod("getInstance").invoke(null);
        Object platform = wgClass.getMethod("getPlatform").invoke(wg);
        Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
        Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
        Object weWorld = adapter.getMethod("adapt", World.class).invoke(null, world);
        Method get = container.getClass().getMethod("get", Class.forName("com.sk89q.worldedit.world.World"));
        return get.invoke(container, weWorld);
    }

    public boolean setRegionPriority(String id, Location center, int priority) {
        if (!hasWG() || center == null) return false;
        try {
            Object regionManager = getRegionManagerForWorld(center.getWorld());
            if (regionManager == null) return false;
            Method getRegion = null;
            try { getRegion = regionManager.getClass().getMethod("getRegion", String.class); } catch (Throwable ignored) {}
            Object region = null;
            if (getRegion != null) region = getRegion.invoke(regionManager, id);
            if (region == null) {
                try {
                    Method getRegions = regionManager.getClass().getMethod("getRegions");
                    Object map = getRegions.invoke(regionManager);
                    if (map instanceof Map) region = ((Map<?,?>)map).get(id);
                } catch (Throwable ignored) {}
            }
            if (region == null) return false;
            try {
                Method setPriority = region.getClass().getMethod("setPriority", int.class);
                setPriority.invoke(region, priority);
                return true;
            } catch (Throwable t) {}
            try {
                Method set = regionManager.getClass().getMethod("setRegionPriority", String.class, int.class);
                set.invoke(regionManager, id, priority);
                return true;
            } catch (Throwable ignored) {}
        } catch (Throwable t) {
            plugin.getLogger().warning("WGUtil.setRegionPriority failed: " + t.getMessage());
        }
        return false;
    }

    public boolean setRegionFlag(String id, Location center, String flagName, String flagValue) {
        if (!hasWG() || center == null || flagName == null) return false;
        try {
            Object regionManager = getRegionManagerForWorld(center.getWorld());
            if (regionManager == null) return false;
            Object region = null;
            try {
                Method getRegion = regionManager.getClass().getMethod("getRegion", String.class);
                region = getRegion.invoke(regionManager, id);
            } catch (Throwable ignored) {}
            if (region == null) {
                try {
                    Method getRegions = regionManager.getClass().getMethod("getRegions");
                    Object map = getRegions.invoke(regionManager);
                    if (map instanceof Map) region = ((Map<?,?>)map).get(id);
                } catch (Throwable ignored) {}
            }
            if (region == null) return false;

            String constName = flagName.trim().toUpperCase().replace('-', '_');
            Class<?> flagsClass = Class.forName("com.sk89q.worldguard.protection.flags.Flags");
            Field f = null;
            Object flagObj = null;
            try {
                f = flagsClass.getField(constName);
                flagObj = f.get(null);
            } catch (Throwable ignored) {
                try {
                    f = flagsClass.getField("FLAG_" + constName);
                    flagObj = f.get(null);
                } catch (Throwable ignored2) {}
            }

            if (flagObj == null) return false;

            Object parsedValue = null;
            String flagClassName = flagObj.getClass().getName();
            if (flagClassName.toLowerCase().contains("stateflag")) {
                try {
                    Class<?> stateClass = Class.forName("com.sk89q.worldguard.protection.flags.StateFlag$State");
                    String val = flagValue == null ? "ALLOW" : flagValue.trim().toUpperCase();
                    if (val.equals("ALLOW") || val.equals("TRUE") || val.equals("ON")) {
                        parsedValue = Enum.valueOf((Class) stateClass, "ALLOW");
                    } else {
                        parsedValue = Enum.valueOf((Class) stateClass, "DENY");
                    }
                } catch (Throwable ignored) {}
            } else {
                try {
                    parsedValue = Boolean.valueOf(flagValue != null && (flagValue.equalsIgnoreCase("allow") || flagValue.equalsIgnoreCase("true") || flagValue.equalsIgnoreCase("on")));
                } catch (Throwable ignored) {}
            }

            try {
                Method setFlag = region.getClass().getMethod("setFlag", Class.forName("com.sk89q.worldguard.protection.flags.Flag"), Object.class);
                setFlag.invoke(region, flagObj, parsedValue);
                return true;
            } catch (Throwable t) {
                try {
                    Method getFlags = region.getClass().getMethod("getFlags");
                    Object flagsMap = getFlags.invoke(region);
                    if (flagsMap instanceof Map) {
                        ((Map) flagsMap).put(flagObj, parsedValue);
                        return true;
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("WGUtil.setRegionFlag failed for flag " + flagName + ": " + t.getMessage());
        }
        return false;
    }
}