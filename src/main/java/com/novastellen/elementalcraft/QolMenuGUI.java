package com.novastellen.elementalcraft;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.List;
import java.util.UUID;

public class QolMenuGUI implements Listener {

    public static class QolHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private final ElementalCraft plugin;

    public QolMenuGUI(ElementalCraft plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        UUID id = player.getUniqueId();
        Inventory inv = Bukkit.createInventory(new QolHolder(), 27, ChatColor.DARK_GREEN + "ElementalCraft QoL & VFX Menu");

        inv.setItem(10, makeToggle(Material.ELYTRA, "Elemental Wings & Orb Aura VFX",
            plugin.getQol().isWingsVfxEnabled(id), "Shows merged training wings, halos & held Orb orbits"));
        inv.setItem(12, makeToggle(Material.FEATHER, "Walk, Sprint & Speed Animations",
            plugin.getQol().isMovementVfxEnabled(id), "Merged footsteps, speed wind-lines, jump/land rings & effect trails"));
        inv.setItem(14, makeToggle(Material.POTION, "Passive Elemental Buffs",
            plugin.getQol().isPassiveBuffsEnabled(id), "Speed, Jump Boost, Fire Res, Strength, etc. from merged Orbs/Power"));

        ItemStack formsBtn = new ItemStack(Material.NETHER_STAR);
        ItemMeta fm = formsBtn.getItemMeta();
        if (fm != null) {
            fm.setDisplayName(ChatColor.GOLD + "Open 12 Forms Menu");
            fm.setLore(List.of(ChatColor.GRAY + "View, unseal & train your custom Forms 1st to 12th"));
            formsBtn.setItemMeta(fm);
        }
        inv.setItem(16, formsBtn);

        player.openInventory(inv);
    }

    private ItemStack makeToggle(Material mat, String title, boolean on, String desc) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.setDisplayName((on ? ChatColor.GREEN + "✔ " : ChatColor.RED + "✖ ") + title);
            meta.setLore(List.of(
                ChatColor.GRAY + desc,
                ChatColor.YELLOW + "Status: " + (on ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF")
            ));
            it.setItemMeta(meta);
        }
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof QolHolder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int raw = e.getRawSlot();
        if (raw == 10) {
            plugin.getQol().toggleWingsVfx(p);
            open(p);
        } else if (raw == 12) {
            plugin.getQol().toggleMovementVfx(p);
            open(p);
        } else if (raw == 14) {
            plugin.getQol().togglePassiveBuffs(p);
            open(p);
        } else if (raw == 16) {
            p.performCommand("chem forms");
        }
    }
}
