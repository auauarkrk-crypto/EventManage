package com.penguinas.com.eventmanager.loot;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;

public final class SNBTItemSerializer {
    private SNBTItemSerializer() {}

    private static String getVersion() {
        String pkg = Bukkit.getServer().getClass().getPackage().getName();
        return pkg.substring(pkg.lastIndexOf('.') + 1);
    }

    public static String toSNBT(ItemStack item) throws Exception {
        if (item == null) return "";
        try {
            String version = getVersion();
            Class<?> craftItemClass = Class.forName("org.bukkit.craftbukkit." + version + ".inventory.CraftItemStack");
            Method asNMS = craftItemClass.getMethod("asNMSCopy", ItemStack.class);
            Object nmsItem = asNMS.invoke(null, item);
            Class<?> nbtClass = Class.forName("net.minecraft.nbt.NBTTagCompound");
            Object nbt = nbtClass.getConstructor().newInstance();
            Method saveMethod = null;
            try { saveMethod = nmsItem.getClass().getMethod("save", nbtClass); }
            catch (NoSuchMethodException e) { saveMethod = nmsItem.getClass().getMethod("save", Class.forName("net.minecraft.server." + version + ".NBTTagCompound")); }
            Object saved = saveMethod.invoke(nmsItem, nbt);
            return saved.toString();
        } catch (Throwable t) {
            return ItemSerializer.toBase64(item);
        }
    }

    public static ItemStack fromSNBT(String snbt) throws Exception {
        if (snbt == null || snbt.isEmpty()) return null;
        try {
            String version = getVersion();
            Class<?> mojang = Class.forName("net.minecraft.nbt.MojangsonParser");
            Method parse = mojang.getMethod("parse", String.class);
            Object nbt = parse.invoke(null, snbt);
            Class<?> itemClazz = null;
            try { itemClazz = Class.forName("net.minecraft.world.item.ItemStack"); }
            catch (ClassNotFoundException ignored) {
                try { itemClazz = Class.forName("net.minecraft.server." + version + ".ItemStack"); } catch (Throwable ignored2) {}
            }
            if (itemClazz == null) return null;
            Method fromNBT = null;
            try { fromNBT = itemClazz.getMethod("a", nbt.getClass()); }
            catch (NoSuchMethodException e) {
                try { fromNBT = itemClazz.getMethod("a", Class.forName("net.minecraft.nbt.NBTTagCompound")); }
                catch (NoSuchMethodException ignored) {}
            }
            Object nmsItem;
            if (fromNBT != null) nmsItem = fromNBT.invoke(null, nbt);
            else {
                try {
                    Method load = itemClazz.getMethod("load", nbt.getClass());
                    nmsItem = load.invoke(null, nbt);
                } catch (Throwable ex) { nmsItem = null; }
            }
            if (nmsItem == null) return null;
            Class<?> craftItemClass = Class.forName("org.bukkit.craftbukkit." + version + ".inventory.CraftItemStack");
            Method asBukkit = null;
            try { asBukkit = craftItemClass.getMethod("asBukkitCopy", nmsItem.getClass()); }
            catch (NoSuchMethodException ex) {
                for (Method m : craftItemClass.getMethods()) {
                    if (m.getName().equals("asBukkitCopy") && m.getParameterCount() == 1) { asBukkit = m; break; }
                }
            }
            if (asBukkit == null) return null;
            Object bukkitItem = asBukkit.invoke(null, nmsItem);
            if (bukkitItem instanceof ItemStack) return (ItemStack) bukkitItem;
            return null;
        } catch (Throwable t) {
            try {
                return ItemSerializer.fromBase64(snbt);
            } catch (Throwable ignored) {
                return null;
            }
        }
    }
}