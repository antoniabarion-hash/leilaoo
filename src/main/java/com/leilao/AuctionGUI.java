package com.leilao;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.text.NumberFormat;
import java.util.*;

public class AuctionGUI implements Listener {

    public enum Mode { ALL, MINE }

    public enum Sort {
        PRICE_ASC("Menor preço", Comparator.comparingDouble((Listing l) -> l.price())),
        PRICE_DESC("Maior preço", Comparator.comparingDouble((Listing l) -> l.price()).reversed()),
        RECENT("Mais recente", Comparator.comparingLong((Listing l) -> l.createdAt()).reversed());

        final String label;
        final Comparator<Listing> comparator;

        Sort(String label, Comparator<Listing> comparator) {
            this.label = label;
            this.comparator = comparator;
        }

        Sort next() {
            Sort[] v = values();
            return v[(ordinal() + 1) % v.length];
        }
    }

    static class AhHolder implements InventoryHolder {
        final Mode mode;
        final int page;
        final Sort sort;
        final boolean hasNext;
        Inventory inv;

        AhHolder(Mode mode, int page, Sort sort, boolean hasNext) {
            this.mode = mode;
            this.page = page;
            this.sort = sort;
            this.hasNext = hasNext;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    // Slots da linha de baixo
    private static final int PER_PAGE = 45;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_FILTER = 47;
    private static final int SLOT_ENDER = 48;
    private static final int SLOT_ANVIL = 49;
    private static final int SLOT_WAND = 50;
    private static final int SLOT_CHEST = 51;
    private static final int SLOT_NEXT = 53;

    private final AuctionPlugin plugin;
    private final NamespacedKey idKey;

    public AuctionGUI(AuctionPlugin plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "listing_id");
    }

    public static String money(double v) {
        return "$" + NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-BR")).format(v);
    }

    private static Component t(String s, NamedTextColor c) {
        return Component.text(s, c).decoration(TextDecoration.ITALIC, false);
    }

    private ItemStack icon(Material m, Component name, List<Component> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(name);
        if (lore != null) meta.lore(lore);
        it.setItemMeta(meta);
        return it;
    }

    public void open(Player p, Mode mode, int page, Sort sort) {
        List<Listing> all = new ArrayList<>(plugin.storage().all());
        if (mode == Mode.MINE) all.removeIf(l -> !l.seller().equals(p.getUniqueId()));
        all.sort(sort.comparator);

        int maxPage = Math.max(0, (all.size() - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, maxPage));
        boolean hasNext = all.size() > (page + 1) * PER_PAGE;

        AhHolder holder = new AhHolder(mode, page, sort, hasNext);
        String title = (mode == Mode.ALL ? "Leilão" : "Meus itens") + " (Pág. " + (page + 1) + ")";
        Inventory inv = Bukkit.createInventory(holder, 54, Component.text(title));
        holder.inv = inv;

        int from = page * PER_PAGE;
        int to = Math.min(all.size(), from + PER_PAGE);
        for (int i = from; i < to; i++) {
            inv.setItem(i - from, listingIcon(all.get(i), mode));
        }

        // Linha de baixo
        if (page > 0) {
            inv.setItem(SLOT_PREV, icon(Material.ARROW, t("Página anterior", NamedTextColor.YELLOW), null));
        }

        List<Component> filterLore = new ArrayList<>();
        for (Sort s : Sort.values()) {
            filterLore.add(s == sort ? t("▶ " + s.label, NamedTextColor.GREEN) : t("  " + s.label, NamedTextColor.GRAY));
        }
        filterLore.add(Component.empty());
        filterLore.add(t("Clique para alterar o filtro", NamedTextColor.YELLOW));
        inv.setItem(SLOT_FILTER, icon(Material.HOPPER, t("Filtro", NamedTextColor.GOLD), filterLore));

        inv.setItem(SLOT_ENDER, icon(Material.ENDER_CHEST, t("Em breve", NamedTextColor.DARK_GRAY), null));

        inv.setItem(SLOT_ANVIL, icon(Material.ANVIL, t("Leilão - Página " + (page + 1), NamedTextColor.GOLD),
                List.of(t("Clique para atualizar", NamedTextColor.YELLOW))));

        inv.setItem(SLOT_WAND, icon(Material.BLAZE_ROD, t("Em breve", NamedTextColor.DARK_GRAY), null));

        if (mode == Mode.ALL) {
            inv.setItem(SLOT_CHEST, icon(Material.CHEST, t("Meus itens", NamedTextColor.GOLD),
                    List.of(t("Veja os itens que você anunciou.", NamedTextColor.GRAY),
                            t("Botão direito no item para removê-lo.", NamedTextColor.GRAY))));
        } else {
            inv.setItem(SLOT_CHEST, icon(Material.CHEST, t("Voltar ao leilão", NamedTextColor.GOLD), null));
        }

        if (hasNext) {
            inv.setItem(SLOT_NEXT, icon(Material.ARROW, t("Próxima página", NamedTextColor.YELLOW), null));
        }

        p.openInventory(inv);
    }

    private ItemStack listingIcon(Listing l, Mode mode) {
        ItemStack it = l.item().clone();
        ItemMeta meta = it.getItemMeta();
        List<Component> lore = meta.hasLore() ? new ArrayList<>(Objects.requireNonNull(meta.lore())) : new ArrayList<>();
        lore.add(Component.empty());
        lore.add(t("Vendedor: ", NamedTextColor.GRAY).append(t(l.sellerName(), NamedTextColor.WHITE)));
        lore.add(t("Preço: ", NamedTextColor.GRAY).append(t(money(l.price()), NamedTextColor.GREEN)));
        lore.add(Component.empty());
        lore.add(mode == Mode.ALL
                ? t("Clique esquerdo para comprar", NamedTextColor.YELLOW)
                : t("Clique direito para remover do leilão", NamedTextColor.RED));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.INTEGER, l.id());
        it.setItemMeta(meta);
        return it;
    }

    private void reopen(Player p, Mode mode, int page, Sort sort) {
        Bukkit.getScheduler().runTask(plugin, () -> open(p, mode, page, sort));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof AhHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof AhHolder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;

        int slot = e.getSlot();
        ClickType click = e.getClick();

        if (slot < PER_PAGE) {
            ItemStack clicked = e.getCurrentItem();
            if (clicked == null || clicked.getType() == Material.AIR || !clicked.hasItemMeta()) return;
            Integer id = clicked.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.INTEGER);
            if (id == null) return;

            Listing l = plugin.storage().get(id);
            if (l == null) {
                p.sendMessage(t("Este item não está mais disponível.", NamedTextColor.RED));
                reopen(p, h.mode, h.page, h.sort);
                return;
            }

            if (h.mode == Mode.MINE) {
                if (click.isRightClick() && l.seller().equals(p.getUniqueId())) {
                    Listing removed = plugin.storage().remove(id);
                    if (removed != null) {
                        giveItem(p, removed.item());
                        p.sendMessage(t("Item removido do leilão.", NamedTextColor.GREEN));
                    }
                    reopen(p, Mode.MINE, h.page, h.sort);
                }
                return;
            }

            if (click.isLeftClick()) buy(p, l, h);
            return;
        }

        switch (slot) {
            case SLOT_PREV -> {
                if (h.page > 0) reopen(p, h.mode, h.page - 1, h.sort);
            }
            case SLOT_NEXT -> {
                if (h.hasNext) reopen(p, h.mode, h.page + 1, h.sort);
            }
            case SLOT_FILTER -> reopen(p, h.mode, 0, h.sort.next());
            case SLOT_ANVIL -> reopen(p, h.mode, h.page, h.sort);
            case SLOT_CHEST -> reopen(p, h.mode == Mode.ALL ? Mode.MINE : Mode.ALL, 0, h.sort);
            default -> {
            }
        }
    }

    private void buy(Player p, Listing l, AhHolder h) {
        if (l.seller().equals(p.getUniqueId())) {
            p.sendMessage(t("Você não pode comprar seu próprio item. Use \"Meus itens\" para removê-lo.", NamedTextColor.RED));
            return;
        }
        var eco = plugin.economy();
        if (!eco.has(p, l.price())) {
            p.sendMessage(t("Você não tem dinheiro suficiente (" + money(l.price()) + ").", NamedTextColor.RED));
            return;
        }
        Listing removed = plugin.storage().remove(l.id());
        if (removed == null) {
            p.sendMessage(t("Este item acabou de ser vendido.", NamedTextColor.RED));
            reopen(p, h.mode, h.page, h.sort);
            return;
        }
        if (!eco.withdrawPlayer(p, l.price()).transactionSuccess()) {
            plugin.storage().add(l.seller(), l.sellerName(), l.price(), l.item());
            p.sendMessage(t("Falha na transação.", NamedTextColor.RED));
            reopen(p, h.mode, h.page, h.sort);
            return;
        }
        OfflinePlayer seller = Bukkit.getOfflinePlayer(l.seller());
        eco.depositPlayer(seller, l.price());
        giveItem(p, l.item());
        p.sendMessage(t("Você comprou o item por " + money(l.price()) + "!", NamedTextColor.GREEN));
        Player online = seller.getPlayer();
        if (online != null) {
            online.sendMessage(t(p.getName() + " comprou seu item por " + money(l.price()) + "!", NamedTextColor.GREEN));
        }
        reopen(p, h.mode, h.page, h.sort);
    }

    private void giveItem(Player p, ItemStack item) {
        Map<Integer, ItemStack> left = p.getInventory().addItem(item);
        left.values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
    }
}
