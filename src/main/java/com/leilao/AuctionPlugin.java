package com.leilao;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

public class AuctionPlugin extends JavaPlugin {

    private Economy economy;
    private ListingStorage storage;
    private AuctionGUI gui;

    @Override
    public void onEnable() {
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            getLogger().severe("Nenhum plugin de economia (Vault) encontrado. Desativando.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        economy = rsp.getProvider();

        storage = new ListingStorage(this);
        storage.load();

        gui = new AuctionGUI(this);
        getServer().getPluginManager().registerEvents(gui, this);

        AhCommand cmd = new AhCommand(this);
        getCommand("ah").setExecutor(cmd);
        getCommand("ah").setTabCompleter(cmd);
    }

    @Override
    public void onDisable() {
        if (storage != null) storage.save();
    }

    public Economy economy() { return economy; }
    public ListingStorage storage() { return storage; }
    public AuctionGUI gui() { return gui; }
}
