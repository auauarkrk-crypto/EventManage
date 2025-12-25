package com.penguinas.com.eventmanager.economy;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.Plugin;
import java.util.logging.Level;
import com.penguinas.com.eventmanager.EventManager;

public class EconomyManager {
    private final EventManager plugin;
    private Economy economy;
    private boolean vaultPresent = false;
    private boolean essentialsPresent = false;

    public EconomyManager(EventManager plugin) {
        this.plugin = plugin;
        if (plugin.getServer().getPluginManager().getPlugin("Vault") != null) {
            RegisteredServiceProvider<Economy> rsp = plugin.getServer().getServicesManager().getRegistration(Economy.class);
            if (rsp != null) {
                economy = rsp.getProvider();
                vaultPresent = (economy != null);
            }
        }
        essentialsPresent = plugin.getServer().getPluginManager().getPlugin("Essentials") != null;
        if (!vaultPresent && !essentialsPresent) {
            plugin.getLogger().log(Level.WARNING, "No economy plugin found (Vault/Essentials).");
        }
    }

    public boolean give(String playerName, double amount) {
        if (vaultPresent && economy != null) {
            economy.depositPlayer(playerName, amount);
            return true;
        } else if (essentialsPresent) {
            plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), "eco give " + playerName + " " + ((int) amount));
            return true;
        } else {
            return false;
        }
    }
}