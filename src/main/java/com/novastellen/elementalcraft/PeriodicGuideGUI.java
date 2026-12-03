package com.novastellen.elementalcraft;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.*;

public class PeriodicGuideGUI implements Listener {

    public static class GuideHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private final ElementalCraft plugin;

    public PeriodicGuideGUI(ElementalCraft plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, int page) {
        List<ElementRegistry.ElementData> list = new ArrayList<>(plugin.getRegistry().all());
        Inventory inv = Bukkit.createInventory(new GuideHolder(), 54, ChatColor.DARK_AQUA + "Periodic Table (Page " + (page + 1) + ")");
        int start = page * 45;
        for (int i = 0; i < 45 && start + i < list.size(); i++) {
            inv.setItem(i, plugin.createCollectedElementTube(list.get(start + i), 1));
        }
        ItemStack next = new ItemStack(Material.ARROW);
        ItemMeta nm = next.getItemMeta();
        if (nm != null) { nm.setDisplayName(ChatColor.GREEN + "Next Page ->"); next.setItemMeta(nm); }
        inv.setItem(53, next);
        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof GuideHolder)) return;
        e.setCancelled(true);
        if (e.getRawSlot() == 53 && e.getWhoClicked() instanceof Player p) {
            String title = e.getView().getTitle();
            int cur = title.contains("2") ? 2 : (title.contains("1") ? 1 : 0);
            open(p, cur % 3);
        }
    }
}
