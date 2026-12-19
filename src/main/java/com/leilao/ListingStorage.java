package com.leilao;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class ListingStorage {

    private final AuctionPlugin plugin;
    private final File file;
    private final Map<Integer, Listing> listings = new LinkedHashMap<>();
    private int nextId = 1;

    public ListingStorage(AuctionPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "listings.yml");
    }

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        nextId = yml.getInt("next-id", 1);
        ConfigurationSection sec = yml.getConfigurationSection("listings");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(key);
            if (s == null) continue;
            try {
                int id = Integer.parseInt(key);
                ItemStack item = ItemStack.deserializeBytes(Base64.getDecoder().decode(s.getString("item", "")));
                listings.put(id, new Listing(id, UUID.fromString(s.getString("seller")),
                        s.getString("seller-name", "?"), s.getDouble("price"), s.getLong("created"), item));
            } catch (Exception e) {
                plugin.getLogger().warning("Anúncio inválido ignorado: " + key);
            }
        }
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("next-id", nextId);
        for (Listing l : listings.values()) {
            String p = "listings." + l.id();
            yml.set(p + ".seller", l.seller().toString());
            yml.set(p + ".seller-name", l.sellerName());
            yml.set(p + ".price", l.price());
            yml.set(p + ".created", l.createdAt());
            yml.set(p + ".item", Base64.getEncoder().encodeToString(l.item().serializeAsBytes()));
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Falha ao salvar listings.yml: " + e.getMessage());
        }
    }

    public Listing add(UUID seller, String sellerName, double price, ItemStack item) {
        Listing l = new Listing(nextId++, seller, sellerName, price, System.currentTimeMillis(), item);
        listings.put(l.id(), l);
        save();
        return l;
    }

    public Listing get(int id) {
        return listings.get(id);
    }

    public Listing remove(int id) {
        Listing l = listings.remove(id);
        if (l != null) save();
        return l;
    }

    public Collection<Listing> all() {
        return listings.values();
    }
}
