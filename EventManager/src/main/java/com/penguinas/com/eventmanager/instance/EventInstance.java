package com.penguinas.com.eventmanager.instance;

import com.penguinas.com.eventmanager.EventManager;
import com.penguinas.com.eventmanager.ActionExecutor;
import com.penguinas.com.eventmanager.loot.LootManager;
import com.penguinas.com.eventmanager.util.WEUtil;
import com.penguinas.com.eventmanager.util.WGUtil;
import com.penguinas.com.eventmanager.util.ChatUtil;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.boss.BossBar;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Inventory;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.entity.Player;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.Plugin;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.HandlerList;
import org.bukkit.Sound;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.Collections;
import java.util.HashSet;

public class EventInstance {
    public final EventManager plugin;
    public final String name;
    public final YamlConfiguration cfg;
    public final String id;

    private final List<Location> chestLocations = new ArrayList<>();
    private final Map<String, Integer> chestIndexMap = new HashMap<>();
    private final List<Inventory> chestInventories = new ArrayList<>();

    private final List<List<ArmorStand>> holograms = new ArrayList<>();
    private final Map<List<ArmorStand>, Location> hologramLocation = new HashMap<>();
    private final Map<List<ArmorStand>, List<String>> hologramLastLines = new HashMap<>();
    private final Map<List<ArmorStand>, Boolean> hologramLastVisible = new HashMap<>();

    private final Set<UUID> rewarded = ConcurrentHashMap.newKeySet();
    private final Set<UUID> participants = ConcurrentHashMap.newKeySet();
    private final Set<UUID> playersInRegion = ConcurrentHashMap.newKeySet();

    public BossBar bossBar;
    public BossBar openBossBar;
    private final Map<Player, BossBar> perPlayerEventBossbars = new HashMap<>();
    private final Map<Player, BossBar> perPlayerOpenBossbars = new HashMap<>();
    private final Map<String, Material> originalBlocks = new HashMap<>();

    public boolean opened = false;
    public Location center;
    public int durationSeconds;
    private int durationElapsed;
    public int openDelaySeconds;
    public int openElapsed;
    public BukkitRunnable tickTask;
    public String regionId;
    private String bossFormatCfg;
    private String bossOpenFormatCfg;
    private boolean startedSuccessfully = false;

    private BukkitTask gradualSearchTask;
    private Listener interactionListener;

    private final Set<Integer> activeWaveChests = ConcurrentHashMap.newKeySet();
    private final Map<Integer, BukkitTask> waveTasksByChest = new HashMap<>();

    public EventInstance(EventManager plugin, String name, YamlConfiguration cfg) {
        this.plugin = plugin;
        this.name = name;
        this.cfg = cfg;
        this.id = "event_" + name + "_" + System.currentTimeMillis();
    }

    public String getId() { return id; }
    public Location getCenter() { return center; }
    public List<Location> getChestLocations() { return chestLocations; }
    public Map<String, Integer> getChestIndexMap() { return chestIndexMap; }
    public List<Inventory> getChestInventories() { return chestInventories; }
    public boolean isOpened() { return opened; }
    public boolean isStartedSuccessfully() { return startedSuccessfully; }

    public void markPlayerPresent(UUID uuid) {
        if (uuid == null) return;
        playersInRegion.add(uuid);
        participants.add(uuid);
    }

    public boolean isPlayerInRegion(UUID uuid) {
        if (uuid == null) return false;
        return playersInRegion.contains(uuid);
    }

    public boolean wasParticipant(UUID u) { return participants.contains(u); }
    public void markPlayerRewarded(UUID u) { if (u != null) rewarded.add(u); }
    public boolean hasPlayerRewarded(UUID u) { return rewarded.contains(u); }

    private String posKey(int x, int y, int z) { return x + ":" + y + ":" + z; }

    private List<String> getStringListWithFallback(String path) {
        if (cfg.contains(path)) return cfg.getStringList(path);
        return plugin.getConfig().getStringList(path);
    }

    private String getStringWithFallback(String... candidates) {
        for (String p : candidates) {
            if (p == null) continue;
            if (cfg.contains(p)) return cfg.getString(p);
            if (plugin.getConfig().contains(p)) return plugin.getConfig().getString(p);
        }
        return "";
    }

    private String applyPlaceholdersToString(String template, int secondsLeft, Player player) {
        if (template == null) return "";
        String display = cfg.getString("display-name", name);
        String out = template;
        out = out.replace("%name%", display);
        out = out.replace("%display-name%", display);
        out = out.replace("%seconds%", String.valueOf(Math.max(0, secondsLeft)));
        out = out.replace("%seconds_remove%", String.valueOf(Math.max(0, secondsLeft)));
        out = out.replace("%reward_amount%", String.valueOf(cfg.getInt("reward-amount", plugin.getConfig().getInt("default-event.reward-amount", 0))));
        if (center != null) {
            out = out.replace("%x%", String.valueOf(center.getBlockX()));
            out = out.replace("%y%", String.valueOf(center.getBlockY()));
            out = out.replace("%z%", String.valueOf(center.getBlockZ()));
            out = out.replace("%world%", center.getWorld().getName());
        } else {
            out = out.replace("%x%", "").replace("%y%", "").replace("%z%", "").replace("%world%", "");
        }
        out = out.replace("%player_name%", (player == null) ? "" : player.getName());
        out = out.replace("%duration_minutes%", String.valueOf(cfg.getInt("duration-seconds", plugin.getConfig().getInt("default-event.duration-seconds", 600)) / 60));
        return ChatUtil.colorize(out);
    }

    public String format(String template, int secondsLeft, Player player) { return applyPlaceholdersToString(template, secondsLeft, player); }
    public String format(String template, int secondsLeft) { return format(template, secondsLeft, null); }
    public String format(String template) { return format(template, 0, null); }

    private Material parseMaterial(String name, Material fallback) {
        if (name == null) return fallback;
        try {
            Material m = Material.matchMaterial(name);
            if (m != null) return m;
            return Material.valueOf(name.toUpperCase());
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private List<String> getHologramTemplate(boolean openedPhase) {
        if (openedPhase) {
            if (cfg.contains("hologram.remove")) return cfg.getStringList("hologram.remove");
            if (cfg.contains("holograms.end.lines")) return cfg.getStringList("holograms.end.lines");
        } else {
            if (cfg.contains("hologram.start")) return cfg.getStringList("hologram.start");
            if (cfg.contains("holograms.activate.lines")) return cfg.getStringList("holograms.activate.lines");
        }
        return new ArrayList<>();
    }

    void ensureSurfaceYForLocation(Location loc) {
        if (loc == null) return;
        try {
            World w = loc.getWorld();
            if (w == null) return;
            int x = loc.getBlockX();
            int z = loc.getBlockZ();
            int surfaceY = Math.max(w.getMinHeight(), Math.min(w.getMaxHeight() - 1, w.getHighestBlockYAt(x, z) + 1));
            loc.setY(surfaceY);
        } catch (Throwable ignored) {}
    }

    private void recordOriginalBlocks(Location center, int radius) {
        if (center == null) return;
        try {
            World w = center.getWorld();
            int cx = center.getBlockX();
            int cy = center.getBlockY();
            int cz = center.getBlockZ();
            int minX = cx - radius;
            int maxX = cx + radius;
            int minZ = cz - radius;
            int maxZ = cz + radius;
            int minY = Math.max(w.getMinHeight(), cy - 10);
            int maxY = Math.min(w.getMaxHeight() - 1, cy + 10);
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    for (int y = minY; y <= maxY; y++) {
                        Block b = w.getBlockAt(x, y, z);
                        originalBlocks.put(posKey(x, y, z), b.getType());
                    }
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to record original blocks: " + t.getMessage());
        }
    }

    private void restoreOriginalBlocks() {
        try {
            if (originalBlocks.isEmpty()) return;
            if (center == null) { originalBlocks.clear(); return; }
            World w = center.getWorld();
            for (Map.Entry<String, Material> e : new HashMap<>(originalBlocks).entrySet()) {
                try {
                    String[] p = e.getKey().split(":");
                    if (p.length < 3) continue;
                    int x = Integer.parseInt(p[0]);
                    int y = Integer.parseInt(p[1]);
                    int z = Integer.parseInt(p[2]);
                    Block b = w.getBlockAt(x, y, z);
                    Material orig = e.getValue();
                    if (orig != null) b.setType(orig);
                } catch (Throwable ignored) {}
            }
            originalBlocks.clear();
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to restore original blocks: " + t.getMessage());
        }
    }

    private void shuffleInventoryContents(Inventory inv) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack it : inv.getContents()) {
            if (it != null) items.add(it.clone());
        }
        Collections.shuffle(items);
        inv.clear();
        int size = inv.getSize();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < size; i++) slots.add(i);
        Collections.shuffle(slots);
        int idx = 0;
        for (ItemStack it : items) {
            if (idx >= slots.size()) break;
            inv.setItem(slots.get(idx++), it);
        }
    }

    private void createChestInventories() {
        chestInventories.clear();
        chestIndexMap.clear();
        int configuredSlots = cfg.getInt("inventory-slots", -1);
        for (int i = 0; i < chestLocations.size(); i++) {
            Location loc = chestLocations.get(i);
            int slots = 27;
            if (configuredSlots > 0) slots = configuredSlots;
            slots = Math.max(9, Math.min(54, ((slots + 8) / 9) * 9));
            Inventory inv = Bukkit.createInventory(null, slots, ChatUtil.colorize(cfg.getString("display-name", name)));
            java.util.List<com.penguinas.com.eventmanager.loot.LootItem> loot = plugin.getLootManager().getLootFor(name);
            plugin.getLootManager().fillInventoryFromLootList(inv, loot);
            shuffleInventoryContents(inv);
            chestInventories.add(inv);

            int bx = loc.getBlockX();
            int by = loc.getBlockY();
            int bz = loc.getBlockZ();
            chestIndexMap.put(posKey(bx, by, bz), i);
            chestIndexMap.put(posKey(bx, by + 1, bz), i);
            chestIndexMap.put(posKey(bx, by - 1, bz), i);
        }
    }

    private boolean hologramExistsAt(Location loc) {
        synchronized (holograms) {
            for (Location l : hologramLocation.values()) {
                if (l == null) continue;
                if (l.getWorld().equals(loc.getWorld()) &&
                        l.getBlockX() == loc.getBlockX() &&
                        l.getBlockY() == loc.getBlockY() &&
                        l.getBlockZ() == loc.getBlockZ()) return true;
            }
        }
        return false;
    }

    private void placeChests() {
        Material chestMat = Material.CHEST;
        String matName = cfg.getString("chest-material", plugin.getConfig().getString("default-event.chest-material", "CHEST"));
        try { chestMat = parseMaterial(matName, Material.CHEST); } catch (Throwable ignored) {}

        plugin.getLogger().info("[EventDebug] placeChests: placing material=" + chestMat + " for " + chestLocations.size() + " locations");

        for (Location rawLoc : chestLocations) {
            if (rawLoc == null) continue;
            try {
                World w = rawLoc.getWorld();
                if (w == null) { plugin.getLogger().warning("[EventDebug] placeChests: world is null for loc, skipping"); continue; }
                int bx = rawLoc.getBlockX();
                int by = rawLoc.getBlockY();
                int bz = rawLoc.getBlockZ();

                Location loc = new Location(w, bx, by, bz);

                Chunk chunk = w.getChunkAt(bx >> 4, bz >> 4);
                if (!chunk.isLoaded()) chunk.load();

                Block b = w.getBlockAt(bx, by, bz);
                plugin.getLogger().info("[EventDebug] before setType at " + posKey(bx,by,bz) + " current=" + b.getType() + " target=" + chestMat);
                try { b.setType(chestMat, false); } catch (Throwable t) {
                    plugin.getLogger().warning("[EventDebug] setType failed at " + posKey(bx,by,bz) + ": " + t.getMessage());
                }
                Block after = w.getBlockAt(bx, by, bz);
                plugin.getLogger().info("[EventDebug] after setType at " + posKey(bx,by,bz) + " actual=" + after.getType());

                if (after.getState() instanceof Chest) {
                    try {
                        Chest ch = (Chest) after.getState();
                        Integer idx = chestIndexMap.get(posKey(bx, by, bz));
                        if (idx != null && idx >= 0 && idx < chestInventories.size()) {
                            Inventory src = chestInventories.get(idx);
                            Inventory dest = ch.getBlockInventory();
                            dest.clear();
                            ItemStack[] contents = src.getContents();
                            int limit = Math.min(dest.getSize(), contents.length);
                            for (int s = 0; s < limit; s++) dest.setItem(s, contents[s]);
                            plugin.getLogger().info("[EventDebug] copied " + limit + " items into chest at " + posKey(bx,by,bz));
                        } else {
                            ch.getBlockInventory().clear();
                            java.util.List<com.penguinas.com.eventmanager.loot.LootItem> loot = plugin.getLootManager().getLootFor(name);
                            plugin.getLootManager().fillInventoryFromLootList(ch.getBlockInventory(), loot);
                            shuffleInventoryContents(ch.getBlockInventory());
                            plugin.getLogger().info("[EventDebug] filled chest inventory at " + posKey(bx,by,bz));
                        }
                    } catch (Throwable t) {
                        plugin.getLogger().warning("[EventDebug] chest inventory error at " + posKey(bx,by,bz) + ": " + t.getMessage());
                    }
                } else {
                    plugin.getLogger().info("[EventDebug] placed non-container block " + chestMat + " at " + posKey(bx,by,bz));
                }
            } catch (Throwable t) {
                plugin.getLogger().warning("[EventDebug] Error placing block for event " + name + ": " + t.getMessage());
            }
        }
    }

    void createHologram(Location loc, List<String> lines) {
        if (loc == null) return;
        Location blockLoc = new Location(loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
        if (hologramExistsAt(blockLoc)) {
            plugin.getLogger().info("[EventDebug] createHologram skipped (exists) at " + blockLoc.getBlockX() + "," + blockLoc.getBlockY() + "," + blockLoc.getBlockZ());
            return;
        }
        try {
            double offX = cfg.getDouble("hologram.hologram-offset.x", plugin.getConfig().getDouble("default-event.hologram-offset.x", 0.5));
            double offZ = cfg.getDouble("hologram.hologram-offset.z", plugin.getConfig().getDouble("default-event.hologram-offset.z", 0.5));
            double baseOffsetY = cfg.getDouble("hologram.hologram-offset.y", plugin.getConfig().getDouble("default-event.hologram-offset.y", 1.75));
            double lineSpacing = cfg.getDouble("hologram.line-spacing", plugin.getConfig().getDouble("default-event.hologram.line-spacing", 0.25));
            int bx = blockLoc.getBlockX();
            int by = blockLoc.getBlockY();
            int bz = blockLoc.getBlockZ();
            Location base = new Location(blockLoc.getWorld(), bx + offX, by + baseOffsetY + (Math.max(1, lines.size()) - 1) * lineSpacing, bz + offZ);
            plugin.getLogger().info("[EventDebug] createHologram at block " + bx + "," + by + "," + bz + " baseY=" + base.getY() + " lines=" + lines.size());
            List<ArmorStand> group = new ArrayList<>();
            for (int i = 0; i < Math.max(1, lines.size()); i++) {
                double yOffset = - i * lineSpacing;
                Location lineLoc = base.clone().add(0.0, yOffset, 0.0);
                try {
                    ArmorStand as = (ArmorStand) lineLoc.getWorld().spawnEntity(lineLoc, EntityType.ARMOR_STAND);
                    as.setVisible(false);
                    as.setGravity(false);
                    try { as.setMarker(true); } catch (Throwable ignored) {}
                    String text = ChatUtil.colorize(lines.get(Math.min(i, lines.size()-1)));
                    as.setCustomName(text);
                    as.setCustomNameVisible(true);
                    group.add(as);
                    plugin.getLogger().info("[EventDebug] spawned hologram line at " + lineLoc.getX() + "," + lineLoc.getY() + "," + lineLoc.getZ() + " text='" + text + "'");
                } catch (Throwable t) {
                    plugin.getLogger().warning("[EventDebug] Failed to spawn hologram armorstand: " + t.getMessage());
                }
            }
            if (!group.isEmpty()) {
                synchronized (holograms) {
                    holograms.add(group);
                    hologramLocation.put(group, blockLoc.clone());
                    hologramLastLines.put(group, new ArrayList<>(lines));
                    hologramLastVisible.put(group, Boolean.TRUE);
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[EventDebug] createHologram error: " + t.getMessage());
        }
    }

    private void updateHolograms(int secondsLeft, boolean openedPhase) {
        try {
            List<String> template = getHologramTemplate(openedPhase);
            if (template == null) template = new ArrayList<>();
            List<String> lines = buildHoloLines(template, secondsLeft);
            int maxDistance = cfg.getInt("hologram.max-distance", plugin.getConfig().getInt("default-event.hologram.max-distance", 64));
            List<List<ArmorStand>> snapshot;
            synchronized (holograms) { snapshot = new ArrayList<>(holograms); }
            for (List<ArmorStand> group : snapshot) {
                if (group == null || group.isEmpty()) {
                    synchronized (holograms) {
                        holograms.remove(group);
                        hologramLocation.remove(group);
                        hologramLastLines.remove(group);
                        hologramLastVisible.remove(group);
                    }
                    continue;
                }
                if (group.size() != Math.max(1, lines.size())) {
                    for (ArmorStand as : new ArrayList<>(group)) { try { if (!as.isDead()) as.remove(); } catch (Throwable ignored) {} }
                    Location loc;
                    synchronized (holograms) { loc = hologramLocation.get(group); holograms.remove(group); hologramLocation.remove(group); hologramLastLines.remove(group); hologramLastVisible.remove(group); }
                    if (loc != null) createHologram(loc, lines);
                    continue;
                }
                List<String> last = hologramLastLines.get(group);
                boolean changedText = last == null || !last.equals(lines);
                if (changedText) {
                    for (int i = 0; i < group.size(); i++) {
                        ArmorStand as = group.get(i);
                        String text = ChatUtil.colorize(lines.get(Math.min(i, lines.size()-1)));
                        try { if (!as.isDead()) as.setCustomName(text); } catch (Throwable ignored) {}
                    }
                    hologramLastLines.put(group, new ArrayList<>(lines));
                }
                ArmorStand first = group.get(0);
                boolean show = false;
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getWorld() != first.getWorld()) continue;
                    double dist = p.getLocation().distance(first.getLocation());
                    if (dist <= maxDistance) { show = true; break; }
                }
                Boolean lastVis = hologramLastVisible.get(group);
                boolean visChanged = lastVis == null || lastVis != show;
                if (visChanged) {
                    for (ArmorStand as : group) {
                        try { if (!as.isDead()) as.setCustomNameVisible(show); } catch (Throwable ignored) {}
                    }
                    hologramLastVisible.put(group, show);
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("updateHolograms error: " + t.getMessage());
        }
    }

    private void removeHolograms() {
        synchronized (holograms) {
            for (List<ArmorStand> group : new ArrayList<>(holograms)) {
                if (group == null) continue;
                for (ArmorStand as : new ArrayList<>(group)) {
                    try { if (!as.isDead()) as.remove(); } catch (Throwable ignored) {}
                }
                hologramLocation.remove(group);
                holograms.remove(group);
                hologramLastLines.remove(group);
                hologramLastVisible.remove(group);
            }
            holograms.clear();
            hologramLocation.clear();
            hologramLastLines.clear();
            hologramLastVisible.clear();
        }
    }

    private List<String> buildHoloLines(List<String> template, int secondsLeft) {
        List<String> out = new ArrayList<>();
        if (template == null) return out;
        for (String s : template) {
            String replaced = s.replace("%name%", cfg.getString("display-name", name))
                    .replace("%display-name%", cfg.getString("display-name", name))
                    .replace("%x%", center == null ? "" : String.valueOf(center.getBlockX()))
                    .replace("%y%", center == null ? "" : String.valueOf(center.getBlockY()))
                    .replace("%z%", center == null ? "" : String.valueOf(center.getBlockZ()))
                    .replace("%seconds%", String.valueOf(Math.max(0, secondsLeft)))
                    .replace("%seconds_remove%", String.valueOf(Math.max(0, secondsLeft)))
                    .replace("%reward_amount%", String.valueOf(cfg.getInt("reward-amount", plugin.getConfig().getInt("default-event.reward-amount", 0))));
            out.add(ChatUtil.colorize(replaced));
        }
        return out;
    }

    public void start() {
        startedSuccessfully = false;
        World world = Bukkit.getWorld(getStringWithFallback("world", "world"));
        if (world == null) return;
        double settingCenterX = cfg.getDouble("setting.center.x", cfg.getDouble("center.x", 0.0));
        double settingCenterZ = cfg.getDouble("setting.center.z", cfg.getDouble("center.z", 0.0));
        int radiusSetting = cfg.getInt("setting.radius", cfg.getInt("radius", 0));
        final int radius = radiusSetting > 0 ? radiusSetting : Math.max(0,
                Math.max(Math.abs(cfg.getInt("spawn-radius.max-x", 0) - cfg.getInt("spawn-radius.min-x", 0)),
                        Math.abs(cfg.getInt("spawn-radius.max-z", 0) - cfg.getInt("spawn-radius.min-z", 0))
                ));
        final int minx = cfg.contains("setting.center.x") ? (int)Math.round(settingCenterX - radius) : cfg.getInt("spawn-radius.min-x", plugin.getConfig().getInt("default-event.spawn-radius.min-x"));
        final int maxx = cfg.contains("setting.center.x") ? (int)Math.round(settingCenterX + radius) : cfg.getInt("spawn-radius.max-x", plugin.getConfig().getInt("default-event.spawn-radius.max-x"));
        final int minz = cfg.contains("setting.center.z") ? (int)Math.round(settingCenterZ - radius) : cfg.getInt("spawn-radius.min-z", plugin.getConfig().getInt("default-event.spawn-radius.min-z"));
        final int maxz = cfg.contains("setting.center.z") ? (int)Math.round(settingCenterZ + radius) : cfg.getInt("spawn-radius.max-z", plugin.getConfig().getInt("default-event.spawn-radius.max-z"));
        final int miny = cfg.getInt("setting.min-y", cfg.getInt("height.min-y", plugin.getConfig().getInt("default-event.height.min-y")));
        final int maxy = cfg.getInt("setting.max-y", cfg.getInt("height.max-y", plugin.getConfig().getInt("default-event.height.max-y")));
        final boolean surfaceOnlyCfg = cfg.getBoolean("spawn.surface-only", plugin.getConfig().getBoolean("spawn.surface-only", true));
        final int maxTries = cfg.getInt("spawn.max-tries", plugin.getConfig().getInt("spawn.max-tries", 20));
        final int maxTriesInsideChunk = cfg.getInt("spawn.max-tries-inside-chunk", plugin.getConfig().getInt("default-event.spawn.max-tries-inside-chunk", 200));
        final int chunkProcessInterval = cfg.getInt("spawn.chunk-process-interval-ticks", plugin.getConfig().getInt("default-event.spawn.chunk-process-interval-ticks", 10));
        final int regionRx = cfg.getInt("setting.region-radius.x", plugin.getConfig().getInt("default-event.region-radius.x", 35));
        final int regionRy = cfg.getInt("setting.region-radius.y", plugin.getConfig().getInt("default-event.region-radius.y", 255));
        final int regionRz = cfg.getInt("setting.region-radius.z", plugin.getConfig().getInt("default-event.region-radius.z", 35));
        final int checkRadiusCfg = Math.max(regionRx, regionRz);
        boolean checkRegion = cfg.getBoolean("setting.check-region", cfg.getBoolean("setting.checkRegion", true));
        boolean wgPresent = plugin.getServer().getPluginManager().getPlugin("WorldGuard") != null;
        WGUtil wg = wgPresent ? new WGUtil(plugin) : null;
        if (checkRegion && !wgPresent) {
            plugin.getLogger().info("WorldGuard not present; skipping region checks for event " + name);
            checkRegion = false;
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        final List<org.bukkit.block.Biome> whitelistBiomes = new ArrayList<>();
        List<String> allowBiomesList = new ArrayList<>();
        if (cfg.contains("allowed-biomes")) allowBiomesList = cfg.getStringList("allowed-biomes");
        else if (cfg.contains("setting.white-list-biomes")) allowBiomesList = cfg.getStringList("setting.white-list-biomes");
        else if (cfg.contains("white-list-biomes")) allowBiomesList = cfg.getStringList("white-list-biomes");
        for (String s : allowBiomesList) {
            if (s == null) continue;
            try { whitelistBiomes.add(org.bukkit.block.Biome.valueOf(s.trim().toUpperCase())); } catch (Throwable ignored) {}
        }
        final List<Material> whitelistBlocks = new ArrayList<>();
        List<String> wb = new ArrayList<>();
        if (cfg.contains("setting.white-list-blocks")) wb = cfg.getStringList("setting.white-list-blocks");
        else if (cfg.contains("white-list-blocks")) wb = cfg.getStringList("white-list-blocks");
        for (String s : wb) {
            if (s == null) continue;
            try { whitelistBlocks.add(Material.valueOf(s.trim().toUpperCase())); } catch (Throwable ignored) {}
        }
        Location found = null;
        for (int attempt = 0; attempt < maxTries; attempt++) {
            int x = rnd.nextInt(minx, maxx + 1);
            int z = rnd.nextInt(minz, maxz + 1);
            int chunkX = x >> 4;
            int chunkZ = z >> 4;
            if (!world.isChunkLoaded(chunkX, chunkZ)) continue;
            int y;
            if (surfaceOnlyCfg) {
                try { y = Math.max(miny, Math.min(world.getHighestBlockYAt(x, z) + 1, maxy)); }
                catch (Throwable t) { y = rnd.nextInt(miny, maxy + 1); }
            } else { y = rnd.nextInt(miny, maxy + 1); }
            try {
                Location cand = new Location(world, x, y, z);
                if (checkRegion) {
                    try { if (wg.hasRegionInRadius(cand, checkRadiusCfg)) continue; } catch (Throwable ignored) { continue; }
                }
                Block below = world.getBlockAt(x, Math.max(1, Math.min(y - 1, world.getMaxHeight() - 1)), z);
                Material belowMat = below.getType();
                if (!whitelistBlocks.isEmpty() && !whitelistBlocks.contains(belowMat)) continue;
                if (!whitelistBiomes.isEmpty() && !whitelistBiomes.contains(world.getBiome(x, z))) continue;
                Block at = world.getBlockAt(x, y, z);
                boolean atAir;
                try { atAir = at.isPassable() || at.isEmpty(); } catch (Throwable ex) { atAir = true; }
                if (surfaceOnlyCfg) {
                    if (belowMat.isSolid() && atAir) { found = cand; break; }
                } else {
                    if (atAir) { found = cand; break; }
                }
            } catch (Throwable ignored) {}
        }
        if (found != null) {
            center = found;
            continueAfterCenterFound(world, chunkProcessInterval);
            return;
        }
        int randomX = rnd.nextInt(minx, maxx + 1);
        int randomZ = rnd.nextInt(minz, maxz + 1);
        int chunkX = randomX >> 4;
        int chunkZ = randomZ >> 4;
        boolean wasLoadedBefore = world.isChunkLoaded(chunkX, chunkZ);
        Chunk singleChunk = null;
        try {
            try {
                singleChunk = world.getChunkAt(chunkX, chunkZ);
                if (!wasLoadedBefore) {
                    try { singleChunk.load(); } catch (Throwable t) {
                        plugin.getLogger().warning("Failed to load single chunk for event " + name + ": " + t.getMessage());
                    }
                }
            } catch (Throwable t) {
                plugin.getLogger().warning("Could not obtain chunk " + chunkX + "," + chunkZ + " for event " + name + ": " + t.getMessage());
            }
            if (singleChunk != null) {
                int baseX = chunkX << 4;
                int baseZ = chunkZ << 4;
                for (int attempt = 0; attempt < maxTriesInsideChunk; attempt++) {
                    int x = baseX + rnd.nextInt(0, 16);
                    int z = baseZ + rnd.nextInt(0, 16);
                    int y;
                    if (surfaceOnlyCfg) {
                        try { y = Math.max(miny, Math.min(world.getHighestBlockYAt(x, z) + 1, maxy)); }
                        catch (Throwable t) { y = rnd.nextInt(miny, maxy + 1); }
                    } else { y = rnd.nextInt(miny, maxy + 1); }
                    Location cand = new Location(world, x, y, z);
                    if (checkRegion) {
                        try { if (wg.hasRegionInRadius(cand, checkRadiusCfg)) continue; } catch (Throwable ignored) { continue; }
                    }
                    try {
                        Block below = world.getBlockAt(x, Math.max(1, Math.min(y - 1, world.getMaxHeight() - 1)), z);
                        Material belowMat = below.getType();
                        boolean blockOk = whitelistBlocks.isEmpty() || whitelistBlocks.contains(belowMat);
                        boolean biomeOk = whitelistBiomes.isEmpty() || whitelistBiomes.contains(world.getBiome(x, z));
                        if (!blockOk || !biomeOk) continue;
                        Block at = world.getBlockAt(x, y, z);
                        boolean atAir;
                        try { atAir = at.isPassable() || at.isEmpty(); } catch (Throwable ex) { atAir = true; }
                        if (surfaceOnlyCfg) {
                            if (belowMat.isSolid() && atAir) {
                                center = cand;
                                continueAfterCenterFound(world, chunkProcessInterval);
                                return;
                            }
                        } else {
                            if (atAir) {
                                center = cand;
                                continueAfterCenterFound(world, chunkProcessInterval);
                                return;
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }
            if (checkRegion && wg != null) {
                try {
                    int fx = (minx + maxx) / 2;
                    int fz = (minz + maxz) / 2;
                    int fy;
                    try { fy = Math.max(miny, Math.min(maxy, world.getHighestBlockYAt(fx, fz) + 1)); } catch (Throwable t) { fy = Math.max(miny, Math.min(maxy, (miny + maxy) / 2)); }
                    center = new Location(world, fx, fy, fz);
                    continueAfterCenterFound(world, chunkProcessInterval);
                } catch (Throwable ignored) {}
            }
            for (int i = 0; i < maxTries; i++) {
                int x = rnd.nextInt(minx, maxx + 1);
                int z = rnd.nextInt(minz, maxz + 1);
                int y = Math.max(miny, Math.min(maxy, (miny + maxy) / 2));
                try {
                    if (!whitelistBiomes.isEmpty()) {
                        org.bukkit.block.Biome b = world.getBiome(x, z);
                        if (!whitelistBiomes.contains(b)) continue;
                    }
                    if (!whitelistBlocks.isEmpty()) {
                        Block below = world.getBlockAt(x, Math.max(1, Math.min(y - 1, world.getMaxHeight()-1)), z);
                        if (!whitelistBlocks.contains(below.getType())) continue;
                    }
                    center = new Location(world, x, y, z);
                    continueAfterCenterFound(world, chunkProcessInterval);
                    return;
                } catch (Throwable ignored) {}
            }
            int fx = (minx + maxx) / 2;
            int fz = (minz + maxz) / 2;
            int fy;
            try { fy = Math.max(miny, Math.min(maxy, world.getHighestBlockYAt(fx, fz) + 1)); } catch (Throwable t) { fy = Math.max(miny, Math.min(maxy, (miny + maxy) / 2)); }
            center = new Location(world, fx, fy, fz);
            continueAfterCenterFound(world, chunkProcessInterval);
        } finally {
            try {
                if (singleChunk != null && !wasLoadedBefore) {
                    try { /* keep chunk loaded to avoid race */ } catch (Throwable ignored) {}
                }
            } catch (Throwable ignored) {}
        }
    }

    private void continueAfterCenterFound(World world, int chunkProcessInterval) {
        if (center == null || world == null) {
            plugin.getLogger().warning("Event " + name + " continueAfterCenterFound called with null center/world.");
            return;
        }

        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        boolean checkRegion = cfg.getBoolean("setting.check-region", cfg.getBoolean("setting.checkRegion", true));
        boolean wgPresent = plugin.getServer().getPluginManager().getPlugin("WorldGuard") != null;

        if (checkRegion && wgPresent) {
            try {
                WGUtil wg = new WGUtil(plugin);

                int regionRx = cfg.getInt("setting.region-radius.x", plugin.getConfig().getInt("default-event.region-radius.x", 35));
                int regionRy = cfg.getInt("setting.region-radius.y", plugin.getConfig().getInt("default-event.region-radius.y", 255));
                int regionRz = cfg.getInt("setting.region-radius.z", plugin.getConfig().getInt("default-event.region-radius.z", 35));
                int checkRadius = Math.max(regionRx, regionRz);

                if (wg.hasRegionInRadius(center, checkRadius)) {
                    String msg = "WorldGuard region conflict near chosen center for event " + name + ". Aborting spawn.";
                    plugin.getLogger().warning(msg);
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        if (p.isOp() || p.hasPermission("eventmanager.admin")) p.sendMessage(ChatUtil.colorize("§c" + msg));
                    }
                    return;
                }

                String created = wg.createRegion(id, center.clone().add(-regionRx, -regionRy / 2, -regionRz), center.clone().add(regionRx, regionRy / 2, regionRz));
                if (created == null) {
                    String msg = "Failed to create required WorldGuard region for event " + name + " — aborting spawn.";
                    plugin.getLogger().warning(msg);
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        if (p.isOp() || p.hasPermission("eventmanager.admin")) p.sendMessage(ChatUtil.colorize("§c" + msg));
                    }
                    return;
                } else {
                    regionId = created;
                    java.util.List<String> cfgFlags = new java.util.ArrayList<>();
                    if (cfg.contains("setting.flags")) cfgFlags = cfg.getStringList("setting.flags");
                    if ((cfgFlags == null || cfgFlags.isEmpty()) && cfg.contains("flags")) cfgFlags = cfg.getStringList("flags");
                    try {
                        if (cfg.contains("setting.region-priority")) {
                            int pr = cfg.getInt("setting.region-priority", 0);
                            if (pr != 0) {
                                try { wg.setRegionPriority(regionId, center, pr); } catch (Throwable ignored) {}
                            }
                        }
                        if (cfgFlags != null && !cfgFlags.isEmpty()) {
                            for (String raw : cfgFlags) {
                                if (raw == null) continue;
                                String line = raw.trim();
                                if (line.isEmpty()) continue;
                                String[] parts = line.split("\\s+", 2);
                                if (parts.length < 2) continue;
                                String flagName = parts[0].trim();
                                String flagValue = parts[1].trim();
                                try { wg.setRegionFlag(regionId, center, flagName, flagValue); } catch (Throwable ignored) {}
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable t) {
                plugin.getLogger().warning("Error while creating WorldGuard region for event " + name + ": " + t.getMessage());
                return;
            }
        }

        boolean schematicEnabled = cfg.getBoolean("schematic-enabled", plugin.getConfig().getBoolean("default-event.schematic-enabled", true));
        int schematicUndoRadius = cfg.getInt("schematic-undo-radius", plugin.getConfig().getInt("default-event.schematic-undo-radius", 30));
        if (schematicEnabled) {
            recordOriginalBlocks(center, Math.min(schematicUndoRadius, 64));
            String schem = cfg.getString("schematic", "");
            if (schem != null && !schem.isEmpty()) {
                WEUtil we = new WEUtil(plugin);
                if (we.isWorldEditPresent()) {
                    try {
                        Method m = null;
                        try { m = WEUtil.class.getMethod("pasteSchematicAsync", String.class, int.class, int.class, int.class, String.class); } catch (Throwable ignored) {}
                        if (m != null) {
                            try { m.invoke(we, schem, center.getBlockX(), center.getBlockY(), center.getBlockZ(), world.getName()); }
                            catch (Throwable t) {
                                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                                    try { we.pasteSchematic(schem, center.getBlockX(), center.getBlockY(), center.getBlockZ(), world.getName()); }
                                    catch (Throwable e) { plugin.getLogger().warning("Schematic paste failed: " + e.getMessage()); }
                                }, 20L);
                            }
                        } else {
                            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                                try { we.pasteSchematic(schem, center.getBlockX(), center.getBlockY(), center.getBlockZ(), world.getName()); }
                                catch (Throwable e) { plugin.getLogger().warning("Schematic paste failed: " + e.getMessage()); }
                            }, 20L);
                        }
                    } catch (Throwable t) {
                        plugin.getLogger().warning("Failed to request schematic paste: " + t.getMessage());
                    }
                }
            }
        }

        chestLocations.clear();

        int chestCount = cfg.getInt("chest-count", plugin.getConfig().getInt("default-event.chest-count", 1));
        List<?> offsets = cfg.getList("chest-offsets");
        if (offsets != null && !offsets.isEmpty()) {
            for (Object o : offsets) {
                if (!(o instanceof java.util.Map)) continue;
                @SuppressWarnings("unchecked")
                java.util.Map<String, Object> m = (java.util.Map<String, Object>) o;
                int ox = ((Number) m.getOrDefault("x", 0)).intValue();
                int oy = ((Number) m.getOrDefault("y", 0)).intValue();
                int oz = ((Number) m.getOrDefault("z", 0)).intValue();
                Location loc = center.clone().add(ox, oy, oz);
                if (!m.containsKey("y") || ((Number)m.getOrDefault("y", 0)).intValue() == 0) {
                    ensureSurfaceYForLocation(loc);
                }
                loc = new Location(loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
                chestLocations.add(loc);
            }
        } else {
            for (int i = 0; i < chestCount; i++) {
                int rx = center.getBlockX() + rnd.nextInt(-3, 4);
                int rz = center.getBlockZ() + rnd.nextInt(-3, 4);
                Location loc = new Location(world, rx, center.getBlockY(), rz);
                ensureSurfaceYForLocation(loc);
                loc = new Location(loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
                chestLocations.add(loc);
            }
        }

        createChestInventories();
        placeChests();

        boolean holoEnabled = cfg.contains("hologram.holograms-enabled") ? cfg.getBoolean("hologram.holograms-enabled") :
                plugin.getConfig().getBoolean("default-event.holograms-enabled", true);
        if (holoEnabled) {
            for (Location loc : chestLocations) {
                List<String> template = getHologramTemplate(false);
                if (template == null || template.isEmpty()) {
                    template = new ArrayList<>();
                    template.add(cfg.getString("display-name", name));
                    template.add("&fОткроется через &b%seconds% сек.");
                }
                List<String> lines = buildHoloLines(template, cfg.getInt("open-delay-seconds", plugin.getConfig().getInt("default-event.open-delay-seconds", 30)));
                createHologram(loc, lines);
            }
            try { updateHolograms(cfg.getInt("open-delay-seconds", openDelaySeconds), false); } catch (Throwable ignored) {}
        }

        registerInteractionListener();
        durationSeconds = cfg.getInt("duration-seconds", plugin.getConfig().getInt("default-event.duration-seconds", 600));
        openDelaySeconds = cfg.getInt("open-delay-seconds", plugin.getConfig().getInt("default-event.open-delay-seconds", 30));
        durationElapsed = 0;
        openElapsed = 0;
        opened = false;
        bossFormatCfg = getStringWithFallback("bossbar.bossbar-remove-format", "§6%name% §7— осталось: %seconds% сек");
        bossOpenFormatCfg = getStringWithFallback("bossbar.bossbar-open-format", "§eОткрытие через: %seconds% сек — %name%");
        String colorStr = getStringWithFallback("bossbar.bossbar-color", "bossbar-color", "bossbar.color", "bossbar-color");
        String styleStr = getStringWithFallback("bossbar.bossbar-style", "bossbar-style", "bossbar.style", "bossbar-style");
        BarColor color = resolveBarColor(colorStr, BarColor.PINK);
        BarStyle style = resolveBarStyle(styleStr, BarStyle.SOLID);
        boolean visibleAllOpen = cfg.getBoolean("bossbar.show-to-all-open", cfg.getBoolean("bossbar.bossbar-visible-to-all", true));
        int radiusOpen = cfg.getInt("bossbar.radius-show-bossbar-open", 200);
        if (cfg.getBoolean("bossbar.bossbar-enabled", plugin.getConfig().getBoolean("default-event.bossbar.bossbar-enabled", true))) {
            String title = applyPlaceholdersToString(bossOpenFormatCfg, openDelaySeconds, null);
            openBossBar = Bukkit.createBossBar(title, color, style);
            if (visibleAllOpen) {
                for (Player p : Bukkit.getOnlinePlayers()) openBossBar.addPlayer(p);
            } else {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (center == null) break;
                    if (p.getWorld() != center.getWorld()) continue;
                    double dist = p.getLocation().distance(center);
                    if (dist <= radiusOpen) openBossBar.addPlayer(p);
                }
            }
        }
        List<String> messages = getStringListWithFallback("messages.start");
        for (String m : messages) {
            String mm = applyPlaceholdersToString(m, openDelaySeconds, null);
            Bukkit.broadcastMessage(mm);
        }
        tickTask = new BukkitRunnable() {
            @Override
            public void run() {
                try {
                    if (!opened) {
                        openElapsed++;
                        int leftOpen = openDelaySeconds - openElapsed;
                        if (openBossBar != null) {
                            openBossBar.setProgress(Math.max(0.0, leftOpen / (double)Math.max(1, openDelaySeconds)));
                            openBossBar.setTitle(applyPlaceholdersToString(bossOpenFormatCfg, leftOpen, null));
                            refreshBossbarPlayers(openBossBar, "open");
                        }
                        updateHolograms(openDelaySeconds - openElapsed, false);
                        if (openDelaySeconds - openElapsed <= 0) openEvent();
                    } else {
                        durationElapsed++;
                        int left = durationSeconds - durationElapsed;
                        if (bossBar != null) {
                            bossBar.setProgress(Math.max(0.0, left / (double)Math.max(1, durationSeconds)));
                            bossBar.setTitle(applyPlaceholdersToString(bossFormatCfg, left, null));
                            refreshBossbarPlayers(bossBar, "remove");
                        }
                        updateHolograms(durationSeconds - durationElapsed, true);
                        if (left <= 0) { stop(); cancel(); }
                    }
                } catch (Throwable t) {
                    plugin.getLogger().warning("Tick error in event " + name + ": " + t.getMessage());
                }
            }
        };
        tickTask.runTaskTimer(plugin, 20L, 20L);
        startedSuccessfully = true;
        plugin.getLogger().info("Event started: " + id + " center=" + (center == null ? "null" : (center.getBlockX() + "," + center.getBlockY() + "," + center.getBlockZ())));
    }

    public void openEvent() {
        if (opened) return;
        opened = true;

        createChestInventories();

        if (openBossBar != null) openBossBar.removeAll();
        for (BossBar b : perPlayerOpenBossbars.values()) b.removeAll();
        perPlayerOpenBossbars.clear();

        String removeTitle = applyPlaceholdersToString(bossFormatCfg, Math.max(0, durationSeconds - durationElapsed), null);
        BarColor removeColor = resolveBarColor(cfg.getString("bossbar.bossbar-color-remove", "GREEN"), BarColor.GREEN);
        BarStyle removeStyle = resolveBarStyle(cfg.getString("bossbar.bossbar-style-remove", "SEGMENTED_12"), BarStyle.SEGMENTED_12);
        if (bossBar != null) try { bossBar.removeAll(); } catch (Throwable ignored) {}
        bossBar = Bukkit.createBossBar(removeTitle, removeColor, removeStyle);
        boolean visibleAllRemove = cfg.getBoolean("bossbar.show-to-all-remove", true);
        int radiusRemove = cfg.getInt("bossbar.radius-show-bossbar-remove", 0);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (visibleAllRemove) {
                bossBar.addPlayer(p);
            } else if (center != null && p.getWorld() == center.getWorld() && p.getLocation().distance(center) <= radiusRemove) {
                bossBar.addPlayer(p);
            }
        }

        if (bossBar != null) {
            int left = durationSeconds - durationElapsed;
            bossBar.setProgress(Math.max(0.0, left / (double)Math.max(1, durationSeconds)));
            bossBar.setTitle(applyPlaceholdersToString(bossFormatCfg, left, null));
            refreshBossbarPlayers(bossBar, "remove");
        }

        removeHolograms();

        boolean waveEnabled = cfg.getBoolean("chest-wave.enabled", false);
        boolean perChest = cfg.getBoolean("chest-wave.per-chest", true);
        boolean allChests = cfg.getBoolean("chest-wave.all-chests", false);

        if (waveEnabled && allChests) {
            List<String> openMsgs = getStringListWithFallback("messages.open");
            int secondsRemove = Math.max(0, durationSeconds - durationElapsed);
            for (String m : openMsgs) Bukkit.broadcastMessage(applyPlaceholdersToString(m, secondsRemove, null));

            ActionExecutor.executeActions(plugin, getStringListWithFallback("actions.on-open"), this, null);

            Location dropLoc = (center != null) ? center : (chestLocations.isEmpty() ? center : chestLocations.get(0));
            if (dropLoc == null && !chestLocations.isEmpty()) dropLoc = chestLocations.get(0);
            if (dropLoc != null) spawnLootWavesFromAllChests(dropLoc, null);

            List<String> holoTemplate = getHologramTemplate(true);
            if (holoTemplate == null || holoTemplate.isEmpty()) {
                holoTemplate = new ArrayList<>();
                holoTemplate.add(cfg.getString("display-name", name));
                holoTemplate.add("Ивент открыт!");
            }
            List<String> holoLines = buildHoloLines(holoTemplate, Math.max(0, durationSeconds - durationElapsed));
            for (Location loc : chestLocations) {
                try { createHologram(loc, holoLines); } catch (Throwable ignored) {}
            }
            if (chestLocations.isEmpty() && center != null) {
                try { createHologram(center, holoLines); } catch (Throwable ignored) {}
            }
            updateHolograms(Math.max(0, durationSeconds - durationElapsed), true);
            return;
        }

        List<String> holoTemplate = getHologramTemplate(true);
        if (holoTemplate == null || holoTemplate.isEmpty()) {
            holoTemplate = new ArrayList<>();
            holoTemplate.add(cfg.getString("display-name", name));
            holoTemplate.add("Ивент открыт!");
        }

        int secondsRemove = Math.max(0, durationSeconds - durationElapsed);
        List<String> holoLines = buildHoloLines(holoTemplate, secondsRemove);

        boolean any = false;
        for (Location loc : chestLocations) {
            if (loc == null) continue;
            createHologram(loc, holoLines);
            any = true;
        }

        if (!any && center != null) {
            createHologram(center, holoLines);
        }

        updateHolograms(secondsRemove, true);

        for (String m : getStringListWithFallback("messages.open")) {
            Bukkit.broadcastMessage(applyPlaceholdersToString(m, secondsRemove, null));
        }

    }

    public void stop() {
        if (tickTask != null) tickTask.cancel();
        if (gradualSearchTask != null) { gradualSearchTask.cancel(); gradualSearchTask = null; }
        unregisterInteractionListener();
        for (Location loc : chestLocations) {
            try { Block b = loc.getBlock(); b.setType(Material.AIR); } catch (Throwable ignored) {}
        }
        removeHolograms();
        try { restoreOriginalBlocks(); } catch (Throwable ignored) {}
        if (regionId != null && center != null && plugin.getServer().getPluginManager().getPlugin("WorldGuard") != null) {
            WGUtil wg = new WGUtil(plugin);
            try { wg.deleteRegion(regionId, center); } catch (Throwable ignored) {}
        }
        if (bossBar != null) bossBar.removeAll();
        if (openBossBar != null) openBossBar.removeAll();
        for (BossBar pb : perPlayerEventBossbars.values()) pb.removeAll();
        perPlayerEventBossbars.clear();
        for (BossBar pb : perPlayerOpenBossbars.values()) pb.removeAll();
        perPlayerOpenBossbars.clear();
        List<String> messages = getStringListWithFallback("messages.finish");
        for (String m : messages) {
            String mm = applyPlaceholdersToString(m, 0, null);
            Bukkit.broadcastMessage(mm);
        }
        List<String> rewardActions = getStringListWithFallback("actions.reward");
        if (rewardActions != null && !rewardActions.isEmpty()) {
            for (UUID u : new HashSet<>(playersInRegion)) {
                try {
                    Player online = Bukkit.getPlayer(u);
                    if (online != null && online.isOnline()) {
                        ActionExecutor.executeActions(plugin, rewardActions, this, online);
                    } else {
                        String playerName = Bukkit.getOfflinePlayer(u).getName();
                        if (playerName == null) playerName = "unknown";
                        for (String a : rewardActions) {
                            String replaced = applyPlaceholdersToString(a, 0, null).replace("%player_name%", playerName);
                            if (replaced.startsWith("[CONSOLE]")) {
                                String cmd = replaced.substring("[CONSOLE]".length()).trim();
                                try { Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd); } catch (Throwable ignored) {}
                            } else {
                                try { ActionExecutor.executeActions(plugin, java.util.Arrays.asList(replaced), this, null); } catch (Throwable ignored) {}
                            }
                        }
                    }
                } catch (Throwable t) {
                    plugin.getLogger().warning("Failed to give reward to participant " + u + ": " + t.getMessage());
                }
            }
        }
        plugin.removeActive(id);
    }

    public void onPlayerJoin(Player p) {
        try {
            if (openBossBar != null) refreshBossbarPlayers(openBossBar, "open");
            if (bossBar != null) refreshBossbarPlayers(bossBar, "remove");
        } catch (Throwable ignored) {}
    }

    private void refreshBossbarPlayers(BossBar bar, String phase) {
        if (bar == null) return;
        boolean showAll;
        int radius;
        if ("open".equals(phase)) {
            showAll = cfg.getBoolean("bossbar.show-to-all-open", cfg.getBoolean("bossbar.bossbar-visible-to-all", true));
            radius = cfg.getInt("bossbar.radius-show-bossbar-open", 200);
        } else {
            showAll = cfg.getBoolean("bossbar.show-to-all-remove", true);
            radius = cfg.getInt("bossbar.radius-show-bossbar-remove", 0);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean contains = bar.getPlayers().contains(p);
            if (showAll) {
                if (!contains) bar.addPlayer(p);
            } else {
                if (center == null) {
                    if (contains) bar.removePlayer(p);
                } else {
                    if (p.getWorld() != center.getWorld()) {
                        if (contains) bar.removePlayer(p);
                    } else {
                        double dist = p.getLocation().distance(center);
                        if (dist <= radius) {
                            if (!contains) bar.addPlayer(p);
                        } else {
                            if (contains) bar.removePlayer(p);
                        }
                    }
                }
            }
        }
    }


    public void spawnLootWavesForChest(int chestIdx, Location triggerLoc, Player triggerPlayer) {
        if (chestIdx < 0 || chestIdx >= chestInventories.size()) return;
        if (activeWaveChests.contains(chestIdx)) return;
        boolean perChest = cfg.getBoolean("chest-wave.per-chest", true);
        if (!perChest) {
            spawnLootWavesFromAllChests(triggerLoc, triggerPlayer);
            return;
        }
        Inventory inv = chestInventories.get(chestIdx);
        if (inv == null) return;
        int waves = Math.max(1, cfg.getInt("chest-wave.waves", 3));
        int itemsPerWave = Math.max(1, cfg.getInt("chest-wave.items-per-wave", 5));
        int interval = Math.max(1, cfg.getInt("chest-wave.interval-seconds", 5));
        boolean removeOnDrop = cfg.getBoolean("chest-wave.remove-on-drop", true);
        List<ItemStack> pool = new ArrayList<>();
        for (ItemStack it : inv.getContents()) {
            if (it != null) pool.add(it.clone());
        }
        if (pool.isEmpty()) return;
        Collections.shuffle(pool);
        activeWaveChests.add(chestIdx);
        final int totalWaves = waves;
        final List<ItemStack> workingPool = new ArrayList<>(pool);
        final ThreadLocalRandom rnd = ThreadLocalRandom.current();

        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int wave = 0;
            @Override
            public void run() {
                try {
                    if (wave >= totalWaves || workingPool.isEmpty()) {
                        activeWaveChests.remove(chestIdx);
                        BukkitTask t = waveTasksByChest.remove(chestIdx);
                        if (t != null) t.cancel();
                        return;
                    }
                    int toDrop = Math.min(itemsPerWave, workingPool.size());
                    for (int i = 0; i < toDrop; i++) {
                        ItemStack it = workingPool.remove(0);
                        if (it == null) continue;
                        Location dropLoc = (triggerLoc != null) ? triggerLoc.clone().add(0.5, 1.0, 0.5)
                                : (center != null ? center.clone().add(0.5, 1.0, 0.5) : null);
                        if (dropLoc != null) {
                            org.bukkit.entity.Item dropped = dropLoc.getWorld().dropItem(dropLoc, it);
                            if (dropped != null) {
                                dropped.setPickupDelay(40);
                                double angle = rnd.nextDouble() * Math.PI * 2.0;
                                double horizSpeed = 0.4 + rnd.nextDouble() * 0.8;
                                double upSpeed = 0.8 + rnd.nextDouble() * 0.6;
                                org.bukkit.util.Vector vel = new org.bukkit.util.Vector(Math.cos(angle) * horizSpeed,
                                        upSpeed,
                                        Math.sin(angle) * horizSpeed);
                                dropped.setVelocity(vel);
                            }
                        }
                        if (removeOnDrop) {
                            try { inv.removeItem(it); } catch (Throwable ignored) {}
                        }
                    }
                    wave++;
                } catch (Throwable t) {
                    plugin.getLogger().warning("Loot wave error for event " + name + ": " + t.getMessage());
                    activeWaveChests.remove(chestIdx);
                    BukkitTask tt = waveTasksByChest.remove(chestIdx);
                    if (tt != null) tt.cancel();
                }
            }
        }, 0L, interval * 20L);
        waveTasksByChest.put(chestIdx, task);
    }

    public void spawnLootWavesFromAllChests(Location triggerLoc, Player triggerPlayer) {
        if (chestInventories.isEmpty()) return;
        int waves = Math.max(1, cfg.getInt("chest-wave.waves", 3));
        int itemsPerWave = Math.max(1, cfg.getInt("chest-wave.items-per-wave", 5));
        int interval = Math.max(1, cfg.getInt("chest-wave.interval-seconds", 5));
        boolean removeOnDrop = cfg.getBoolean("chest-wave.remove-on-drop", true);
        List<ItemStack> pool = new ArrayList<>();
        for (Inventory inv : chestInventories) {
            if (inv == null) continue;
            for (ItemStack it : inv.getContents()) {
                if (it != null) pool.add(it.clone());
            }
        }
        if (pool.isEmpty()) return;
        Collections.shuffle(pool);
        final int syntheticKey = -1;
        if (activeWaveChests.contains(syntheticKey)) return;
        activeWaveChests.add(syntheticKey);
        final List<ItemStack> workingPool = new ArrayList<>(pool);
        final ThreadLocalRandom rnd = ThreadLocalRandom.current();

        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int wave = 0;
            @Override
            public void run() {
                try {
                    if (wave >= waves || workingPool.isEmpty()) {
                        activeWaveChests.remove(syntheticKey);
                        BukkitTask t = waveTasksByChest.remove(syntheticKey);
                        if (t != null) t.cancel();
                        return;
                    }
                    int toDrop = Math.min(itemsPerWave, workingPool.size());
                    for (int i = 0; i < toDrop; i++) {
                        ItemStack it = workingPool.remove(0);
                        if (it == null) continue;
                        Location dropLoc = (triggerLoc != null) ? triggerLoc.clone().add(0.5, 1.0, 0.5)
                                : (center != null ? center.clone().add(0.5, 1.0, 0.5) : null);
                        if (dropLoc != null) {
                            org.bukkit.entity.Item dropped = dropLoc.getWorld().dropItem(dropLoc, it);
                            if (dropped != null) {
                                dropped.setPickupDelay(40);
                                double angle = rnd.nextDouble() * Math.PI * 2.0;
                                double horizSpeed = 0.4 + rnd.nextDouble() * 0.8;
                                double upSpeed = 0.8 + rnd.nextDouble() * 0.6;
                                org.bukkit.util.Vector vel = new org.bukkit.util.Vector(Math.cos(angle) * horizSpeed,
                                        upSpeed,
                                        Math.sin(angle) * horizSpeed);
                                dropped.setVelocity(vel);
                            }
                        }
                        if (removeOnDrop) {
                            for (Inventory inv : chestInventories) {
                                try { inv.removeItem(it); break; } catch (Throwable ignored) {}
                            }
                        }
                    }
                    wave++;
                } catch (Throwable t) {
                    plugin.getLogger().warning("Loot wave (all chests) error for event " + name + ": " + t.getMessage());
                    activeWaveChests.remove(syntheticKey);
                    BukkitTask tt = waveTasksByChest.remove(syntheticKey);
                    if (tt != null) tt.cancel();
                }
            }
        }, 0L, interval * 20L);
        waveTasksByChest.put(syntheticKey, task);
    }

    private void registerInteractionListener() {
        if (interactionListener != null) return;

        interactionListener = new Listener() {
            @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
            public void onPlayerInteract(PlayerInteractEvent e) {
                try {
                    if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
                    if (e.getClickedBlock() == null) return;

                    Player p = e.getPlayer();
                    Location blkLoc = e.getClickedBlock().getLocation();

                    Integer idx = chestIndexMap.get(posKey(
                            blkLoc.getBlockX(),
                            blkLoc.getBlockY(),
                            blkLoc.getBlockZ()
                    ));
                    if (idx == null) {
                        idx = chestIndexMap.get(posKey(blkLoc.getBlockX(), blkLoc.getBlockY() + 1, blkLoc.getBlockZ()));
                        if (idx == null) idx = chestIndexMap.get(posKey(blkLoc.getBlockX(), blkLoc.getBlockY() - 1, blkLoc.getBlockZ()));
                    }

                    if (idx == null) return;

                    e.setCancelled(true);

                    if (!opened) {
                        int secondsLeft = Math.max(0, openDelaySeconds - openElapsed);
                        String msg = cfg.getString("messages.cannot-open", "&cСундук ещё не открыт! Ожидайте %seconds% сек.");
                        p.sendMessage(applyPlaceholdersToString(msg, secondsLeft, p));
                        return;
                    }

                    boolean waveEnabled = cfg.getBoolean("chest-wave.enabled", false);
                    boolean perChest = cfg.getBoolean("chest-wave.per-chest", true);
                    boolean allChests = cfg.getBoolean("chest-wave.all-chests", false);

                    if (activeWaveChests.contains(-1) || activeWaveChests.contains(idx)) {
                        String busyMsg = cfg.getString("messages.chest-wave-busy", "&cСундук сейчас выбрасывает лут. Подождите.");
                        p.sendMessage(applyPlaceholdersToString(busyMsg, 0, p));
                        return;
                    }

                    if (waveEnabled) {
                        if (perChest && !allChests) {
                            spawnLootWavesForChest(idx, blkLoc, p);
                            return;
                        } else if (allChests) {
                            spawnLootWavesFromAllChests(blkLoc, p);
                            return;
                        }
                    }

                    if (idx >= 0 && idx < chestInventories.size()) {
                        p.openInventory(chestInventories.get(idx));
                    } else {
                        if (!chestInventories.isEmpty()) p.openInventory(chestInventories.get(0));
                    }

                } catch (Throwable t) {
                    plugin.getLogger().warning("Interaction listener error for event " + name + ": " + t.getMessage());
                }
            }
        };

        plugin.getServer().getPluginManager().registerEvents(interactionListener, plugin);
    }
    private void unregisterInteractionListener() {
        if (interactionListener == null) return;
        try { HandlerList.unregisterAll(interactionListener); } catch (Throwable ignored) {}
        interactionListener = null;
    }

    private BarColor resolveBarColor(String value, BarColor fallback) {
        if (value == null) return fallback;
        try { return BarColor.valueOf(value.toUpperCase()); }
        catch (IllegalArgumentException e) {
            String v = value.toUpperCase();
            if (v.equals("ORANGE") || v.equals("GOLD")) return BarColor.YELLOW;
            if (v.equals("CYAN")) return BarColor.BLUE;
            if (v.equals("PINK") || v.equals("MAGENTA")) return BarColor.PINK;
            if (v.equals("GREEN")) return BarColor.GREEN;
            if (v.equals("RED")) return BarColor.RED;
            if (v.equals("WHITE")) return BarColor.WHITE;
            if (v.equals("PURPLE")) return BarColor.PURPLE;
            return fallback;
        }
    }

    public void forceOpenChests(Player opener) {
        try {
            if (!opened) openEvent();

            if (chestInventories.isEmpty()) createChestInventories();
            if (chestInventories.isEmpty()) return;

            Inventory inv = chestInventories.get(0);
            if (opener != null) opener.openInventory(inv);
        } catch (Throwable t) {
            plugin.getLogger().warning("forceOpenChests error for event " + name + ": " + t.getMessage());
        }
    }

    public void placeBlockAtCenter(String materialName) {
        if (center == null) return;
        try {
            String param = (materialName != null && !materialName.isBlank()) ? materialName.trim() : cfg.getString("chest-material", plugin.getConfig().getString("default-event.chest-material", "STONE"));
            World w = center.getWorld();
            if (w == null) return;
            int x = center.getBlockX(), y = center.getBlockY(), z = center.getBlockZ();
            String key = posKey(x, y, z);
            if (!originalBlocks.containsKey(key)) {
                try { originalBlocks.put(key, w.getBlockAt(x, y, z).getType()); } catch (Throwable ignored) {}
            }
            Block b = w.getBlockAt(x, y, z);
            boolean placed = false;
            try {
                org.bukkit.block.data.BlockData bd = Bukkit.createBlockData(param);
                b.setBlockData(bd, false);
                placed = true;
            } catch (Throwable ignoredData) {}
            if (!placed) {
                String base = param;
                int colon = param.indexOf(':');
                if (colon > 0) base = param.substring(0, colon);
                base = base.replace("minecraft:", "").toUpperCase();
                Material mat = parseMaterial(base, Material.STONE);
                try { b.setType(mat, false); } catch (Throwable t) { b.setType(mat); }
            }
            plugin.getLogger().info("[EventDebug] placeBlockAtCenter: placed " + param + " at " + key);
        } catch (Throwable t) {
            plugin.getLogger().warning("placeBlockAtCenter error: " + t.getMessage());
        }
    }

    public void forceStartAt(Location loc) {
        try {
            if (loc == null) return;
            this.center = loc.clone();
            World w = center.getWorld();
            int chunkProcessInterval = cfg.getInt("spawn.chunk-process-interval-ticks", plugin.getConfig().getInt("default-event.spawn.chunk-process-interval-ticks", 10));
            continueAfterCenterFound(w, chunkProcessInterval);
            try {
                try {
                    java.lang.reflect.Method m = plugin.getClass().getMethod("addActive", String.class, EventInstance.class);
                    if (m != null) {
                        m.invoke(plugin, this.id, this);
                    }
                } catch (NoSuchMethodException ignored) {}
            } catch (Throwable ignored) {}
        } catch (Throwable t) {
            plugin.getLogger().warning("forceStartAt error for event " + name + ": " + t.getMessage());
        }
    }

    public void removeHologramsMatching(String targetPattern) {
        if (targetPattern == null || targetPattern.trim().isEmpty()) return;
        String target = targetPattern.replace("%name%", this.name);
        List<List<ArmorStand>> copy;
        synchronized (holograms) { copy = new ArrayList<>(holograms); }
        for (List<ArmorStand> group : copy) {
            if (group == null) continue;
            boolean matched = false;
            for (ArmorStand as : new ArrayList<>(group)) {
                try {
                    String cn = as.getCustomName();
                    if (cn != null && cn.contains(target)) {
                        try { if (!as.isDead()) as.remove(); } catch (Throwable ignored) {}
                        matched = true;
                    }
                } catch (Throwable ignored) {}
            }
            if (matched) {
                synchronized (holograms) {
                    holograms.remove(group);
                    hologramLocation.remove(group);
                    hologramLastLines.remove(group);
                    hologramLastVisible.remove(group);
                }
            }
        }
    }

    public void createHologramAtCenter(List<String> lines) {
        if (center == null) return;
        try {
            List<String> toUse = lines;
            if (toUse == null || toUse.isEmpty()) toUse = getHologramTemplate(false);
            createHologram(center, toUse);
        } catch (Throwable t) {
            plugin.getLogger().warning("createHologramAtCenter error: " + t.getMessage());
        }
    }

    public void openForPlayer(Player p) {
        if (p == null) return;
        try {
            if (!opened) openEvent();
            if (chestInventories.isEmpty()) createChestInventories();
            if (chestInventories.isEmpty()) return;
            Inventory inv = chestInventories.get(0);
            p.openInventory(inv);
        } catch (Throwable t) {
            plugin.getLogger().warning("openForPlayer error for event " + name + ": " + t.getMessage());
        }
    }

    public void fillInventoryFromLootList(org.bukkit.inventory.Inventory inv, java.util.List<com.penguinas.com.eventmanager.loot.LootItem> list) {
        if (inv == null) return;
        inv.clear();
        if (list == null || list.isEmpty()) return;
        java.util.concurrent.ThreadLocalRandom rnd = java.util.concurrent.ThreadLocalRandom.current();
        java.util.List<org.bukkit.inventory.ItemStack> pool = new java.util.ArrayList<>();
        for (com.penguinas.com.eventmanager.loot.LootItem li : list) {
            if (li == null || li.item == null) continue;
            int chance = Math.max(0, li.chance);
            int roll = rnd.nextInt(100) + 1;
            if (chance < 100 && roll > chance) continue;
            int amount = Math.max(1, li.minAmount);
            if (li.randomAmount) {
                int max = Math.max(amount, li.maxAmount);
                amount = amount + rnd.nextInt(Math.max(1, max - amount + 1));
            } else {
                amount = Math.min(li.maxAmount, amount);
            }
            org.bukkit.inventory.ItemStack is = li.item.clone();
            int stackMax = Math.max(1, is.getMaxStackSize());
            int toSet = Math.max(1, Math.min(stackMax, amount));
            is.setAmount(toSet);
            pool.add(is);
        }
        java.util.Collections.shuffle(pool);
        int slot = 0;
        for (org.bukkit.inventory.ItemStack it : pool) {
            if (slot >= inv.getSize()) break;
            inv.setItem(slot++, it);
        }
    }

    private BarStyle resolveBarStyle(String value, BarStyle fallback) {
        if (value == null) return fallback;
        try { return BarStyle.valueOf(value.toUpperCase()); } catch (IllegalArgumentException e) { return fallback; }
    }
}