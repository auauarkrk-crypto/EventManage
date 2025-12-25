package com.penguinas.com.eventmanager.commands;

import com.penguinas.com.eventmanager.EventManager;
import com.penguinas.com.eventmanager.instance.EventInstance;
import com.penguinas.com.eventmanager.listener.EditorSessions;
import com.penguinas.com.eventmanager.loot.LootItem;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.Material;
import org.bukkit.Location;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class EveCommand implements CommandExecutor, TabCompleter {
    private final EventManager plugin;
    private final List<String> subcommands = Arrays.asList("create", "edit", "spawn", "reload", "tp", "stop", "open", "key", "help");

    public EveCommand(EventManager plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("eve")) return false;
        if (args.length == 0) {
            sender.sendMessage("§eСледующий автоматический ивент через: " + plugin.getConfig().getInt("auto-event.interval-minutes", 45) + " минут");
            showHelp(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (!plugin.isLicensed()) {
            if (!sub.equals("key") && !sub.equals("help")) {
                sender.sendMessage("§cПлагин не активирован. Введите лицензионный ключ: /eve key <ключ>");
                return true;
            }
        }
        if (sub.equals("help")) {
            showHelp(sender);
            return true;
        }
        switch (sub) {
            case "create":
                return handleCreate(sender, args);
            case "edit":
                return handleEdit(sender, args);
            case "spawn":
                return handleSpawn(sender, args);
            case "reload":
                return handleReload(sender);
            case "tp":
                return handleTp(sender, args);
            case "stop":
                return handleStop(sender, args);
            case "open":
                return handleOpen(sender, args);
            case "key":
                return handleKey(sender, args);
            default:
                sender.sendMessage("§cНеизвестная подкоманда. Используйте /eve help для списка команд.");
                return true;
        }
    }

    private void showHelp(CommandSender sender) {
        sender.sendMessage("§6╭────────§r §bПомощь §6────────╮");
        sender.sendMessage("§6/eve create <name> §7- §fСоздать конфигурацию ивента");
        sender.sendMessage("§6/eve edit <name> loot §7- §fОткрыть редактор лута для ивента");
        sender.sendMessage("§6/eve edit <name> chance §7- §fОткрыть редактор шансов лута");
        sender.sendMessage("§6/eve spawn <name> §7- §fЗапустить ивент вручную");
        sender.sendMessage("§6/eve open <name> §7- §fПринудительно открыть сундук ивента");
        sender.sendMessage("§6/eve tp <name> §7- §fТелепорт к активного ивента");
        sender.sendMessage("§6/eve stop <name> §7- §fОстановить активный ивент");
        sender.sendMessage("§6/eve key <key> §7- §fАктивировать лицензию плагина");
        sender.sendMessage("§6/eve reload §7- §fПерезагрузить конфиг");
        sender.sendMessage("§6/eve help §7- §fПоказать эту подсказку");
        sender.sendMessage("§6╰─────────────────────────────╯");
    }

    private boolean handleCreate(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cЭту команду может выполнить только игрок.");
            return true;
        }
        if (!sender.hasPermission("eventmanager.create")) {
            sender.sendMessage("§cНет доступа.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("§cИспользование: /eve create <имя>");
            return true;
        }
        String name = args[1];
        File f = new File(plugin.getConfigService().getEventsFolder(), name + ".yml");
        if (f.exists()) {
            sender.sendMessage("§cФайл ивента уже существует: " + name);
            return true;
        }
        try {
            plugin.getConfigService().createEventFromTemplate(name);
            YamlConfiguration cfg = plugin.getConfigService().loadEvent(name);
            if (cfg != null) {
                String playerWorld = ((Player) sender).getWorld().getName();
                cfg.set("world", playerWorld);
                if (!cfg.contains("chest-material")) cfg.set("chest-material", "STONE");
                try {
                    plugin.getConfigService().saveEvent(name, cfg);
                } catch (IOException ignored) {}
            }
            createEmptyLootFile(name);
            sender.sendMessage("§aИвент '" + name + "' создан. Файл: plugins/" + plugin.getName() + "/events/" + name + ".yml");
        } catch (Throwable t) {
            sender.sendMessage("§cОшибка при создании файла: " + t.getMessage());
        }
        return true;
    }

    private boolean handleEdit(CommandSender sender, String[] args) {
        if (!sender.hasPermission("eventmanager.edit")) {
            sender.sendMessage("§cНет доступа.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("§cИспользование: /eve edit <имя> [loot|chance]");
            return true;
        }
        String name = args[1];
        if (args.length >= 3) {
            String mode = args[2].toLowerCase(Locale.ROOT);
            if (mode.equals("loot")) {
                if (!(sender instanceof Player)) {
                    sender.sendMessage("§cТолько игрок может редактировать лут.");
                    return true;
                }
                Player p = (Player) sender;
                Inventory inv = Bukkit.createInventory(null, 54, "Настройка Лута: " + name);
                List<LootItem> items = plugin.getLootManager() != null ? plugin.getLootManager().getLootFor(name) : new ArrayList<>();
                int slot = 0;
                for (LootItem li : items) {
                    ItemStack it = null;
                    if (li != null && li.item != null) it = li.item.clone();
                    if (it != null) {
                        it.setAmount(Math.max(1, li == null ? 1 : li.minAmount));
                        inv.setItem(slot, it);
                    }
                    slot++;
                    if (slot >= inv.getSize()) break;
                }
                p.openInventory(inv);
                EditorSessions.openLootEditor(p.getUniqueId(), name);
                return true;
            } else if (mode.equals("chance")) {
                if (!(sender instanceof Player)) {
                    sender.sendMessage("§cТолько игрок может редактировать шансы.");
                    return true;
                }
                Player p = (Player) sender;
                Inventory inv = Bukkit.createInventory(null, 54, "Настройка Шансов Лута: " + name);
                List<LootItem> items = plugin.getLootManager() != null ? plugin.getLootManager().getLootFor(name) : new ArrayList<>();
                int slot = 0;
                for (LootItem li : items) {
                    ItemStack it = null;
                    if (li != null && li.item != null) it = li.item.clone();
                    if (it != null) {
                        it.setAmount(Math.max(1, li == null ? 1 : li.minAmount));
                        ItemMeta meta = it.getItemMeta();
                        if (meta != null) {
                            List<String> lore = new ArrayList<>();
                            if (meta.hasLore()) {
                                for (String l : meta.getLore()) {
                                    String s = l == null ? "" : l.replaceAll("§[0-9A-FK-ORa-fk-or]", "").trim().toLowerCase();
                                    if (s.contains("пкм") || s.contains("лкм") || s.contains("shift") || s.startsWith("шанс") || s.startsWith("chance")) {
                                        continue;
                                    }
                                    lore.add(l);
                                }
                            }
                            lore.add("§aПКМ +1%");
                            lore.add("§aSHIFT+ПКМ +10%");
                            lore.add("§cЛКМ -1%");
                            lore.add("§cSHIFT+ЛКМ -10%");
                            lore.add("§fШанс: " + (li == null ? 100 : li.chance) + "%");
                            meta.setLore(lore);
                            it.setItemMeta(meta);
                        }
                        inv.setItem(slot, it);
                    }
                    slot++;
                    if (slot >= inv.getSize()) break;
                }
                p.openInventory(inv);
                EditorSessions.openChanceEditor(p.getUniqueId(), name);
                return true;
            }
        }
        sender.sendMessage("§cНеизвестная подкоманда. Используйте /eve help для списка команд.");
        return true;
    }

    private boolean handleSpawn(CommandSender sender, String[] args) {
        if (!sender.hasPermission("eventmanager.spawn")) {
            sender.sendMessage("§cНет доступа.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("§cИспользование: /eve spawn <имя>");
            return true;
        }
        String name = args[1];
        YamlConfiguration cfg = plugin.getConfigService().loadEvent(name);
        if (cfg == null) {
            sender.sendMessage("§cИвент не найден: " + name);
            return true;
        }
        plugin.spawnEvent(name);
        sender.sendMessage("§aЗапуск ивента '" + name + "' (ручной).");
        EventInstance found = null;
        for (EventInstance e : plugin.getActiveEvents().values()) {
            if (e != null && e.name.equalsIgnoreCase(name)) { found = e; break; }
        }
        if (found != null && sender instanceof Player) {
            Player p = (Player) sender;
            Location center = found.getCenter();
            if (center != null) {
                p.teleport(center);
                p.sendMessage("§aТелепортировано к центру ивента: " + center.getBlockX() + "," + center.getBlockY() + "," + center.getBlockZ());
            } else {
                p.sendMessage("§cИвент запущен, но центр ещё не определён (подождите секунду).");
            }
        }
        return true;
    }

    private boolean handleReload(CommandSender sender) {
        plugin.reloadConfig();
        if (plugin.getLootManager() != null) plugin.getLootManager().reload();
        sender.sendMessage("§aКонфигурация перезагружена.");
        return true;
    }

    private boolean handleTp(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cТолько игрок может телепортироваться.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("§cИспользование: /eve tp <active-event-name>");
            return true;
        }
        String name = args[1];
        EventInstance found = null;
        for (EventInstance ei : plugin.getActiveEvents().values()) {
            if (ei.name.equalsIgnoreCase(name)) { found = ei; break; }
        }
        if (found == null) {
            sender.sendMessage("§cАктивный ивент не найден: " + name);
            return true;
        }
        Player p = (Player) sender;
        Location center = found.getCenter();
        if (center != null) p.teleport(center);
        sender.sendMessage("§aТелепорт к ивенту " + name);
        return true;
    }

    private boolean handleStop(CommandSender sender, String[] args) {
        if (!sender.hasPermission("eventmanager.respawn")) {
            sender.sendMessage("§cНет доступа.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("§cИспользование: /eve stop <active-event-name>");
            return true;
        }
        String name = args[1];
        EventInstance found = null;
        for (EventInstance ei : plugin.getActiveEvents().values()) {
            if (ei.name.equalsIgnoreCase(name)) { found = ei; break; }
        }
        if (found == null) {
            sender.sendMessage("§cАктивный ивент не найден: " + name);
            return true;
        }
        found.stop();
        sender.sendMessage("§aИвент " + name + " остановлен.");
        return true;
    }

    private boolean handleOpen(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cТолько игрок может открыть ивент.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage("§cИспользование: /eve open <active-event-name>");
            return true;
        }
        String name = args[1];
        EventInstance found = null;
        for (EventInstance ei : plugin.getActiveEvents().values()) {
            if (ei.name.equalsIgnoreCase(name)) { found = ei; break; }
        }
        if (found == null) {
            sender.sendMessage("§cАктивный ивент не найден: " + name);
            return true;
        }
        Player p = (Player) sender;
        found.openForPlayer(p);
        sender.sendMessage("§aСундуки ивента " + name + " принудительно открыты.");
        return true;
    }

    private boolean handleKey(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cИспользование: /eve key <ключ>");
            return true;
        }
        String key = args[1];
        boolean ok = plugin.getLicenseManager().validateAndSet(key);
        if (ok) {
            sender.sendMessage("§aКлюч принят. Плагин активирован.");
        } else {
            sender.sendMessage("§cНеверный ключ.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> res = new ArrayList<>();
        if (args.length == 1) {
            String start = args[0].toLowerCase(Locale.ROOT);
            for (String s : subcommands) {
                if (s.startsWith(start)) res.add(s);
            }
            return res;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            List<String> names = plugin.getConfigService().listEventNames();
            if (sub.equals("create")) {
                return res;
            }
            for (String n : names) {
                if (n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) res.add(n);
            }
            return res;
        }
        return Collections.emptyList();
    }

    private void createEmptyLootFile(String name) {
        try {
            File lootDir = new File(plugin.getDataFolder(), "loot");
            if (!lootDir.exists()) {
                if (!lootDir.mkdirs()) return;
            }
            File out = new File(lootDir, name + "_loot.yml");
            if (out.exists()) return;
            YamlConfiguration yc = new YamlConfiguration();
            yc.set("items", new ArrayList<>());
            yc.save(out);
        } catch (Exception ignored) {}
    }
}