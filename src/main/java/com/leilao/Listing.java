package com.leilao;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public record Listing(int id, UUID seller, String sellerName, double price, long createdAt, ItemStack item) {
}
