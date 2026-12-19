package com.leilao;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class AhCommand implements CommandExecutor, TabCompleter {

    private final AuctionPlugin plugin;

    public AhCommand(AuctionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Apenas jogadores podem usar este comando.");
            return true;
        }
        if (!player.hasPermission("leilao.use")) {
            player.sendMessage(Component.text("Sem permissão.", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            plugin.gui().open(player, AuctionGUI.Mode.ALL, 0, AuctionGUI.Sort.RECENT);
            return true;
        }

        String sub = args[0].toLowerCase();
        if (sub.equals("sell") || sub.equals("vender")) {
            if (args.length < 2) {
                player.sendMessage(Component.text("Uso: /ah " + sub + " <preço>", NamedTextColor.RED));
                return true;
            }
            double price;
            try {
                price = Double.parseDouble(args[1].replace(",", "."));
            } catch (NumberFormatException e) {
                player.sendMessage(Component.text("Preço inválido.", NamedTextColor.RED));
                return true;
            }
            if (!Double.isFinite(price) || price <= 0) {
                player.sendMessage(Component.text("O preço deve ser maior que zero.", NamedTextColor.RED));
                return true;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand.getType() == Material.AIR) {
                player.sendMessage(Component.text("Segure um item na mão para vender.", NamedTextColor.RED));
                return true;
            }
            ItemStack toSell = hand.clone();
            player.getInventory().setItemInMainHand(null);
            plugin.storage().add(player.getUniqueId(), player.getName(), price, toSell);
            player.sendMessage(Component.text("Item anunciado por " + AuctionGUI.money(price) + "!", NamedTextColor.GREEN));
            return true;
        }

        player.sendMessage(Component.text("Uso: /ah | /ah sell <preço> | /ah vender <preço>", NamedTextColor.RED));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("sell", "vender");
        return List.of();
    }
}
