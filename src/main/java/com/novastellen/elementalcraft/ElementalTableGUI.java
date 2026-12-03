package com.novastellen.elementalcraft;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class ElementalTableGUI implements Listener {

    public static class TableHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private final ElementalCraft plugin;
    private final ImaginationEngine engine;

    private static final int[] INPUT_SLOTS = {10, 11, 12};
    private static final int OUTPUT_SLOT = 16;

    public ElementalTableGUI(ElementalCraft plugin, ImaginationEngine engine) {
        this.plugin = plugin;
        this.engine = engine;
    }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(new TableHolder(), 27, ChatColor.DARK_AQUA + "⚗ Elemental Table (Infinite Merge)");
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta pm = pane.getItemMeta();
        if (pm != null) { pm.setDisplayName(" "); pane.setItemMeta(pm); }
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);
        for (int s : INPUT_SLOTS) inv.setItem(s, null);
        inv.setItem(OUTPUT_SLOT, null);

        ItemStack btn = new ItemStack(Material.NETHER_STAR);
        ItemMeta bm = btn.getItemMeta();
        if (bm != null) {
            bm.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "✦ Synthesize / Infuse (2 or 3 Slots)");
            bm.setLore(List.of(
                ChatColor.GRAY + "• 2 or 3 Element Tubes -> Merged Fusion/Trinity Orb",
                ChatColor.GRAY + "• 2 or 3 Elemental Orbs -> Custom 12-Form Superpower",
                ChatColor.GRAY + "• Power Core + 1 or 2 Orbs -> Infuse More Elements!",
                ChatColor.LIGHT_PURPLE + "Server AI Minion designs 12 custom Forms for every combo!"
            ));
            btn.setItemMeta(bm);
        }
        inv.setItem(14, btn);

        ItemStack formsBtn = new ItemStack(Material.PAPER);
        ItemMeta fm = formsBtn.getItemMeta();
        if (fm != null) {
            fm.setItemModel(new NamespacedKey("elementalcraft", "gui_forms_menu"));
            fm.setDisplayName(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "⚔ Open 12 Forms Menu");
            fm.setLore(List.of(
                ChatColor.GRAY + "View, unseal, equip, and train Forms 1st to 12th",
                ChatColor.DARK_GRAY + "Shortcut: /forms, Double-Sneak, or press F"
            ));
            formsBtn.setItemMeta(fm);
        }
        inv.setItem(22, formsBtn);

        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof TableHolder)) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;

        int raw = e.getRawSlot();
        if (raw >= 0 && raw < 27) {
            boolean isInput = false;
            for (int s : INPUT_SLOTS) if (s == raw) isInput = true;
            if (!isInput && raw != OUTPUT_SLOT) {
                e.setCancelled(true);
                if (raw == 14) tryMerge(e.getInventory(), player);
                else if (raw == 22) plugin.openFormsMenu(player);
            }
        }
    }

    private void tryMerge(Inventory inv, Player player) {
        List<ItemStack> inputs = new ArrayList<>();
        for (int s : INPUT_SLOTS) {
            ItemStack it = inv.getItem(s);
            if (it != null && !it.getType().isAir()) inputs.add(it);
        }
        if (inputs.size() < 2) {
            player.sendMessage(ChatColor.RED + "Place 2 or 3 Tubes, Orbs, or a Power Core + Orbs in the left slots!");
            return;
        }

        boolean allTubes = inputs.stream().allMatch(it -> "element_tube".equals(plugin.getChemType(it)));
        boolean allOrbs = inputs.stream().allMatch(it -> "orb".equals(plugin.getChemType(it)));
        long powerCount = inputs.stream().filter(it -> "custom_power".equals(plugin.getChemType(it))).count();
        long orbCount = inputs.stream().filter(it -> "orb".equals(plugin.getChemType(it))).count();
        boolean isInfusion = (powerCount == 1 && orbCount >= 1 && (powerCount + orbCount == inputs.size()));

        if (!allTubes && !allOrbs && !isInfusion) {
            player.sendMessage(ChatColor.RED + "Use 2-3 Tubes, 2-3 Orbs, or 1 Power Core + 1-2 Orbs!");
            return;
        }

        String existingName = "";
        String existingPrompt = "";
        List<String> lineageParts = new ArrayList<>();
        List<ElementRegistry.ElementData> combined = new ArrayList<>();

        for (ItemStack it : inputs) {
            String t = plugin.getChemType(it);
            if ("custom_power".equals(t)) {
                ImaginationEngine.BoundPower old = plugin.readPower(it);
                if (old != null) {
                    existingName = old.powerName();
                    existingPrompt = old.imaginationPrompt();
                    if (old.mergedLineage() != null && !old.mergedLineage().isBlank()) {
                        lineageParts.add(old.mergedLineage());
                    } else {
                        lineageParts.add(old.powerName());
                    }
                }
            } else if ("orb".equals(t) && it.hasItemMeta() && it.getItemMeta().hasDisplayName()) {
                lineageParts.add(ChatColor.stripColor(it.getItemMeta().getDisplayName()));
            }
            for (ElementRegistry.ElementData ed : plugin.getItemElements(it)) {
                if (!combined.contains(ed)) combined.add(ed);
            }
            it.setAmount(it.getAmount() - 1);
        }

        if (allTubes) {
            ItemStack orb = plugin.createElementalOrb(combined);
            inv.setItem(OUTPUT_SLOT, orb);
            player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.2f, 1.3f);
            VfxEngine.playMergeSynthesisBurst(plugin, player, combined, false);
            player.sendMessage(ChatColor.LIGHT_PURPLE + "✦ Synthesized " + orb.getItemMeta().getDisplayName()
                + ChatColor.GRAY + " [" + VfxEngine.describeMergedVisualStyle(combined) + "]!");
        } else {
            String pname = existingName.isBlank() ? engine.generatePowerName(combined, existingPrompt) : existingName;
            String lineage = String.join(" + ", lineageParts);
            if (lineage.length() > 72) lineage = lineage.substring(0, 69) + "...";
            ImaginationEngine.BoundPower bp = new ImaginationEngine.BoundPower(pname, combined, existingPrompt, lineage, 1);
            String pKey = plugin.getFormMastery().powerKey(combined);
            plugin.getFormMastery().ensureInitialized(player.getUniqueId(), pKey);

            // Deploy Server-Side AI Minion to craft 12 custom Forms for this exact combination!
            plugin.getAiMinion().deployMinionAsync(player, pKey, pname, existingPrompt, combined, false);

            int active = plugin.getFormMastery().getSelectedForm(player.getUniqueId(), pKey);
            ItemStack core = plugin.createCustomPowerItem(bp, active);
            inv.setItem(OUTPUT_SLOT, core);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f, 1.1f);
            VfxEngine.playMergeSynthesisBurst(plugin, player, combined, true);
            player.sendMessage(ChatColor.GOLD + "★ Forged 12-Form Power: " + ChatColor.AQUA + pname
                + ChatColor.LIGHT_PURPLE + " [" + VfxEngine.describeMergedVisualStyle(combined) + "]!");
            player.sendMessage(ChatColor.YELLOW + "🔒 All 12 Forms start sealed (0/12) — open /forms or run /chem power imagine <idea>!");
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof TableHolder)) return;
        for (int s : INPUT_SLOTS) {
            ItemStack it = e.getInventory().getItem(s);
            if (it != null && !it.getType().isAir()) e.getPlayer().getInventory().addItem(it);
        }
        ItemStack out = e.getInventory().getItem(OUTPUT_SLOT);
        if (out != null && !out.getType().isAir()) e.getPlayer().getInventory().addItem(out);
    }
}
