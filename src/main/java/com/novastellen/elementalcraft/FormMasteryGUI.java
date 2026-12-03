package com.novastellen.elementalcraft;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class FormMasteryGUI implements Listener {

    public static class FormHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private final ElementalCraft plugin;
    private final FormMasteryManager mastery;

    private static final int[] FORM_SLOTS = {
        10, 11, 12, 13, 14, 15,
        19, 20, 21, 22, 23, 24
    };

    public FormMasteryGUI(ElementalCraft plugin, FormMasteryManager mastery) {
        this.plugin = plugin;
        this.mastery = mastery;
    }

    private ItemStack findHeldPowerItem(Player player) {
        ItemStack main = player.getInventory().getItemInMainHand();
        if (plugin.readPower(main) != null) return main;
        ItemStack off = player.getInventory().getItemInOffHand();
        if (plugin.readPower(off) != null) return off;
        return null;
    }

    private void updateHeldPowerItem(Player player, ImaginationEngine.BoundPower bp, int activeForm) {
        ItemStack main = player.getInventory().getItemInMainHand();
        if (plugin.readPower(main) != null) {
            player.getInventory().setItemInMainHand(plugin.createCustomPowerItem(bp, activeForm));
            return;
        }
        ItemStack off = player.getInventory().getItemInOffHand();
        if (plugin.readPower(off) != null) {
            player.getInventory().setItemInOffHand(plugin.createCustomPowerItem(bp, activeForm));
        }
    }

    private String progressBar(int cur, int max) {
        int filled = Math.min(10, (int) Math.round((Math.min(cur, max) * 10.0) / Math.max(1, max)));
        StringBuilder sb = new StringBuilder();
        sb.append(ChatColor.DARK_GRAY).append("[");
        for (int i = 0; i < 10; i++) {
            sb.append(i < filled ? ChatColor.GREEN + "█" : ChatColor.GRAY + "░");
        }
        sb.append(ChatColor.DARK_GRAY).append("] ");
        int pct = Math.min(100, (int) Math.round((cur * 100.0) / Math.max(1, max)));
        sb.append(ChatColor.WHITE).append(pct).append("%");
        return sb.toString();
    }

    public void open(Player player) {
        UUID uuid = player.getUniqueId();
        ItemStack heldItem = findHeldPowerItem(player);
        ImaginationEngine.BoundPower held = plugin.readPower(heldItem);
        List<ElementRegistry.ElementData> elems = held != null ? held.elements() : List.of();
        String pKey = mastery.powerKey(elems);
        String powerTitle = held != null ? held.powerName() : "No Power Held";
        String prompt = held != null ? held.imaginationPrompt() : "";
        boolean isMeditation = mastery.needsMeditation(elems);

        mastery.ensureInitialized(uuid, pKey);
        int unlockedMax = mastery.getUnlockedMax(uuid, pKey);
        int selected = mastery.getSelectedForm(uuid, pKey);
        int stage = mastery.getEvolutionStage(uuid, pKey);
        FormArchitectMinion.PowerBlueprint blueprint = plugin.getAiMinion().getOrSynthesize(pKey, powerTitle, prompt, elems);

        Inventory inv = Bukkit.createInventory(new FormHolder(), 54, ChatColor.DARK_PURPLE + "⚔ 12 Forms: " + powerTitle);

        ItemStack bg = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta bgm = bg.getItemMeta();
        if (bgm != null) { bgm.setDisplayName(" "); bg.setItemMeta(bgm); }
        for (int i = 0; i < 54; i++) inv.setItem(i, bg);

        ItemStack accent = new ItemStack(Material.PURPLE_STAINED_GLASS_PANE);
        ItemMeta acm = accent.getItemMeta();
        if (acm != null) { acm.setDisplayName(" "); accent.setItemMeta(acm); }
        for (int s : new int[]{0, 2, 3, 5, 6, 8, 9, 17, 18, 26, 27, 35, 36, 44, 45, 53}) {
            inv.setItem(s, accent);
        }

        // Slot 1: Elemental Table shortcut
        ItemStack tableBtn = new ItemStack(Material.IRON_BLOCK);
        ItemMeta tbm = tableBtn.getItemMeta();
        if (tbm != null) {
            tbm.setItemModel(new NamespacedKey("elementalcraft", "elemental_table"));
            tbm.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "⚗ Open Elemental Table");
            tbm.setLore(List.of(ChatColor.GRAY + "Merge Tubes, Orbs, or Infuse your Power"));
            tableBtn.setItemMeta(tbm);
        }
        inv.setItem(1, tableBtn);

        // Slot 4: Power Info, AI Minion Synergy & Controls
        ItemStack header = new ItemStack(Material.NETHER_STAR);
        ItemMeta hm = header.getItemMeta();
        if (hm != null) {
            hm.setItemModel(new NamespacedKey("elementalcraft", unlockedMax > 0 ? ("power_form_" + selected) : "power_core"));
            hm.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "★ " + powerTitle);
            String csv = elems.isEmpty() ? "Hold a Power Core to view its Forms"
                : String.join(", ", elems.stream().map(ElementRegistry.ElementData::symbol).toList());
            List<String> hLore = new ArrayList<>();
            hLore.add(ChatColor.AQUA + "Unsealed Forms: " + ChatColor.WHITE + unlockedMax + " / 12");
            if (unlockedMax > 0) {
                hLore.add(ChatColor.GREEN + "Active Form: " + ChatColor.WHITE + mastery.getFormDisplayTitle(selected, blueprint));
            } else {
                hLore.add(ChatColor.RED + "Active Form: " + ChatColor.GRAY + "0/12 Sealed — Train First Form!");
            }
            hLore.add(ChatColor.LIGHT_PURPLE + "AI Minion Synergy: " + ChatColor.YELLOW + blueprint.synergyTitle());
            hLore.add(ChatColor.GRAY + " • " + blueprint.synergyDesc());
            hLore.add(ChatColor.YELLOW + "Growth Path: " + ChatColor.WHITE + mastery.getTrainingMethodLabel(elems));
            hLore.add(ChatColor.GRAY + "Visual Style: " + ChatColor.WHITE + VfxEngine.describeMergedVisualStyle(elems));
            hLore.add(ChatColor.GRAY + "Merged Elements: " + ChatColor.WHITE + csv);
            hLore.add(ChatColor.DARK_AQUA + "Controls: " + ChatColor.WHITE + "Shift+Left = Menu | Shift+Right = Switch | Click = Cast");
            hm.setLore(hLore);
            header.setItemMeta(hm);
        }
        inv.setItem(4, header);

        // Slot 7: QoL & VFX Settings
        ItemStack qolBtn = new ItemStack(Material.COMPASS);
        ItemMeta qm = qolBtn.getItemMeta();
        if (qm != null) {
            qm.setDisplayName(ChatColor.GREEN + "" + ChatColor.BOLD + "⚙ VFX & Buff Settings");
            qm.setLore(List.of(ChatColor.GRAY + "Toggle Wings, Walk/Speed Trails & Passive Buffs"));
            qolBtn.setItemMeta(qm);
        }
        inv.setItem(7, qolBtn);

        // Slots 10..15 & 19..24: All 12 Strictly Locked Custom Forms
        int nextTarget = Math.min(FormMasteryManager.MAX_FORMS, unlockedMax + 1);
        for (int f = 1; f <= FormMasteryManager.MAX_FORMS; f++) {
            boolean unlocked = mastery.isFormMastered(uuid, pKey, f);
            boolean isNext = (!unlocked && f == nextTarget && unlockedMax < FormMasteryManager.MAX_FORMS);
            int reps = mastery.getReps(uuid, pKey, f);
            int reqReps = mastery.getRequiredReps(f);
            long remMs = mastery.getRemainingMillis(uuid, pKey, f);
            int uses = mastery.getFormUses(uuid, pKey, f);
            double cdSec = mastery.getCooldownMillis(f) / 1000.0;
            double dmg = 6.5 + (f * 2.8) + (elems.size() * 1.8);
            double reach = 7.5 + (f * 1.45);
            FormArchitectMinion.CustomFormSpec spec = blueprint.form(f);

            ItemStack icon = new ItemStack(unlocked ? Material.PAPER : Material.IRON_BARS);
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.setItemModel(new NamespacedKey("elementalcraft", unlocked ? ("form_" + f) : "form_locked"));
                String prefix = unlocked
                    ? (f == selected ? ChatColor.GOLD + "★ " : ChatColor.GREEN + "✔ ")
                    : (isNext ? ChatColor.YELLOW + "🔒 " : ChatColor.RED + "✖ ");
                meta.setDisplayName(prefix + (unlocked ? ChatColor.AQUA : ChatColor.RED) + "" + ChatColor.BOLD
                    + FormMasteryManager.ORDINAL_NAMES[f - 1]
                    + ChatColor.WHITE + ": " + spec.customTitle());

                List<String> lore = new ArrayList<>();
                if (unlocked) {
                    lore.add(f == selected ? ChatColor.GOLD + "★ CURRENTLY ACTIVE" : ChatColor.GREEN + "✔ UNSEALED — Click to Equip!");
                } else if (isNext) {
                    lore.add(isMeditation
                        ? ChatColor.YELLOW + "🔒 LOCKED (TRAINING) — Meditate at Meditation Station!"
                        : ChatColor.YELLOW + "🔒 LOCKED (TRAINING) — Click to Train or Practice in Combat!");
                } else {
                    lore.add(ChatColor.RED + "✖ SEALED — Unseal " + FormMasteryManager.ORDINAL_NAMES[f - 2] + " first!");
                }
                lore.add(ChatColor.LIGHT_PURPLE + "Style: " + ChatColor.WHITE + spec.style().display());
                lore.add(ChatColor.GRAY + spec.flavorText());
                String repLabel = isMeditation ? "Meditation: " : "Training: ";
                lore.add(ChatColor.GRAY + repLabel + progressBar(reps, reqReps) + ChatColor.GRAY + " (" + Math.min(reps, reqReps) + "/" + reqReps + ")");
                lore.add(ChatColor.GRAY + "IRL Conditioning: " + (remMs <= 0L ? ChatColor.GREEN + "✔ Ready" : ChatColor.YELLOW + mastery.formatDuration(remMs)));
                lore.add(ChatColor.DARK_AQUA + "Stats: " + ChatColor.WHITE + String.format(Locale.US, "%.1f", dmg) + " DMG "
                    + ChatColor.DARK_GRAY + "| " + ChatColor.WHITE + String.format(Locale.US, "%.1f", reach) + "m "
                    + ChatColor.DARK_GRAY + "| " + ChatColor.YELLOW + String.format(Locale.US, "%.1fs", cdSec) + " CD");
                if (unlocked) {
                    lore.add(ChatColor.GRAY + "Times Cast: " + ChatColor.WHITE + uses);
                }
                meta.setLore(lore);
                icon.setItemMeta(meta);
            }
            inv.setItem(FORM_SLOTS[f - 1], icon);
        }

        // Slot 38: Wings & Manifestation Tracker
        ItemStack evo = new ItemStack(Material.ELYTRA);
        ItemMeta em = evo.getItemMeta();
        if (em != null) {
            em.setItemModel(new NamespacedKey("elementalcraft", "gui_wings_evo"));
            em.setDisplayName(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "✦ Wings & Training Manifestation");
            String nextLine = stage < 6
                ? ChatColor.YELLOW + "Next Stage: " + ChatColor.WHITE + mastery.getEvolutionStageName(stage + 1)
                : ChatColor.GOLD + "★ MAX SOVEREIGN EVOLUTION REACHED!";
            em.setLore(List.of(
                ChatColor.AQUA + "Merged Style: " + ChatColor.WHITE + VfxEngine.describeMergedVisualStyle(elems),
                ChatColor.GREEN + "Current: " + ChatColor.WHITE + mastery.getEvolutionStageName(stage),
                nextLine,
                ChatColor.GRAY + "Wing glimpses flicker at 25%, 50%, and 75% reps!"
            ));
            evo.setItemMeta(em);
        }
        inv.setItem(38, evo);

        // Slot 40 (Middle): Train / Meditate directly
        ItemStack mid = new ItemStack(isMeditation ? Material.OAK_SLAB : Material.ENDER_PEARL);
        ItemMeta mm = mid.getItemMeta();
        if (mm != null) {
            mm.setItemModel(new NamespacedKey("elementalcraft", isMeditation ? "meditation_station" : "orb_custom"));
            if (unlockedMax >= FormMasteryManager.MAX_FORMS) {
                mm.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "★ All 12 Forms Unsealed!");
                mm.setLore(List.of(
                    ChatColor.GREEN + "You have unsealed every Form of this Power!",
                    ChatColor.GRAY + "Keep honing your Forms in battle."
                ));
            } else if (isMeditation) {
                mm.setDisplayName(ChatColor.AQUA + "" + ChatColor.BOLD + "✦ Meditate (" + FormMasteryManager.ORDINAL_NAMES[nextTarget - 1] + ")");
                mm.setLore(List.of(
                    ChatColor.GRAY + "This power unseals Forms through " + ChatColor.AQUA + "Meditation" + ChatColor.GRAY + ".",
                    ChatColor.YELLOW + "Craft Meditation Station:",
                    ChatColor.WHITE + " Row 1: [Empty] [Cobblestone] [Empty]",
                    ChatColor.WHITE + " Row 2: [Plank] [Plank] [Plank]",
                    ChatColor.WHITE + " Row 3: [Plank] [Plank] [Plank]",
                    ChatColor.GREEN + "Click here near your Station (or right-click it)!"
                ));
            } else {
                mm.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "✦ Train Form (" + FormMasteryManager.ORDINAL_NAMES[nextTarget - 1] + ")");
                mm.setLore(List.of(
                    ChatColor.GRAY + "This power unseals Forms through " + ChatColor.GOLD + "Form Practice" + ChatColor.GRAY + ".",
                    ChatColor.GRAY + "Fighting & casting unlocked Forms counts automatically,",
                    ChatColor.GREEN + "or click here to run 1 drill & Orb Sky Release!"
                ));
            }
            mid.setItemMeta(mm);
        }
        inv.setItem(40, mid);

        // Slot 42: Switch to Next Unsealed Form
        ItemStack cycle = new ItemStack(Material.PAPER);
        ItemMeta cm = cycle.getItemMeta();
        if (cm != null) {
            cm.setItemModel(new NamespacedKey("elementalcraft", "gui_forms_menu"));
            cm.setDisplayName(ChatColor.AQUA + "" + ChatColor.BOLD + "↻ Switch Next Unsealed Form");
            cm.setLore(List.of(
                ChatColor.GRAY + "Switches your Power Core to the next unlocked Form",
                ChatColor.DARK_GRAY + "(Shortcut: Shift + Right-Click while holding Power Core)"
            ));
            cycle.setItemMeta(cm);
        }
        inv.setItem(42, cycle);

        // Slot 49: Close
        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta clm = close.getItemMeta();
        if (clm != null) {
            clm.setDisplayName(ChatColor.RED + "✖ Close Forms Menu");
            close.setItemMeta(clm);
        }
        inv.setItem(49, close);

        player.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof FormHolder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player player)) return;

        ItemStack heldItem = findHeldPowerItem(player);
        ImaginationEngine.BoundPower bp = plugin.readPower(heldItem);
        List<ElementRegistry.ElementData> elems = bp != null ? bp.elements() : List.of();
        String pKey = mastery.powerKey(elems);
        UUID uuid = player.getUniqueId();

        int raw = e.getRawSlot();
        if (raw == 1) { plugin.openTableMenu(player); return; }
        if (raw == 7) { plugin.openQolMenu(player); return; }
        if (raw == 49) { player.closeInventory(); return; }

        int unlockedMax = mastery.getUnlockedMax(uuid, pKey);
        int nextTarget = Math.min(FormMasteryManager.MAX_FORMS, unlockedMax + 1);
        for (int i = 0; i < FormMasteryManager.MAX_FORMS; i++) {
            if (FORM_SLOTS[i] == raw) {
                int f = i + 1;
                if (mastery.isFormMastered(uuid, pKey, f)) {
                    mastery.setSelectedForm(uuid, pKey, f);
                    if (bp != null) {
                        updateHeldPowerItem(player, bp, f);
                        FormArchitectMinion.PowerBlueprint blue = plugin.getAiMinion().getOrSynthesize(
                            pKey, bp.powerName(), bp.imaginationPrompt(), elems);
                        player.sendMessage(ChatColor.GREEN + "Equipped " + ChatColor.GOLD + mastery.getFormDisplayTitle(f, blue) + "!");
                    }
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.35f);
                    open(player);
                } else if (f == nextTarget && unlockedMax < FormMasteryManager.MAX_FORMS) {
                    runTrainingFromMenu(player, bp, elems);
                } else {
                    player.sendMessage(ChatColor.RED + "🔒 Locked! Unseal " + FormMasteryManager.ORDINAL_NAMES[f - 2] + " first!");
                    player.playSound(player.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 0.9f, 0.8f);
                }
                return;
            }
        }

        if (raw == 40) {
            if (unlockedMax < FormMasteryManager.MAX_FORMS) {
                runTrainingFromMenu(player, bp, elems);
            }
            return;
        }

        if (raw == 42) {
            if (unlockedMax <= 0) {
                player.sendMessage(ChatColor.RED + "🔒 All 12 Forms are sealed! Train First Form first.");
                player.playSound(player.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 0.9f, 0.8f);
                return;
            }
            int next = (mastery.getSelectedForm(uuid, pKey) % unlockedMax) + 1;
            mastery.setSelectedForm(uuid, pKey, next);
            if (bp != null) updateHeldPowerItem(player, bp, next);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.3f);
            open(player);
        }
    }

    private void runTrainingFromMenu(Player player, ImaginationEngine.BoundPower bp, List<ElementRegistry.ElementData> elems) {
        if (bp == null) {
            player.closeInventory();
            player.sendMessage(ChatColor.RED + "Hold your Custom Power Core in your hand to train!");
            return;
        }
        player.closeInventory();
        if (mastery.needsMeditation(elems)) {
            if (!plugin.isNearMeditationStation(player.getLocation(), 5.0)) {
                player.sendMessage(ChatColor.YELLOW + "✦ This power requires Meditation! Place a Meditation Station nearby and right-click it.");
                player.sendMessage(ChatColor.GRAY + "Recipe: Row 1 [ ][Cobblestone][ ], Row 2 & 3 [Any Planks].");
                return;
            }
            plugin.performMeditation(player, bp);
        } else {
            int mastered = mastery.recordIntensePractice(player, bp);
            VfxEngine.playChestToSkyOrbRelease(plugin, player, plugin.createElementalOrb(elems), elems);
            if (mastered > 0) updateHeldPowerItem(player, bp, mastered);
        }
    }
}
