package com.novastellen.elementalcraft;

import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class FormMasteryManager {

    public static final int MAX_FORMS = 12;

    public static final String[] ORDINAL_NAMES = {
        "First Form", "Second Form", "Third Form", "Fourth Form",
        "Fifth Form", "Sixth Form", "Seventh Form", "Eighth Form",
        "Ninth Form", "Tenth Form", "Eleventh Form", "Twelfth Form"
    };

    public static final String[] EVOLUTION_STAGE_NAMES = {
        "Stage 0: Sealed Dormant Sparks (0/12 Forms Unsealed)",
        "Stage 1: Flickering Elemental Wing Buds (Forms 1-2)",
        "Stage 2: Fledgling Elemental Wings (Forms 3-4)",
        "Stage 3: Swept Elemental Wings + Back Sigil (Forms 5-6)",
        "Stage 4: Radiant Full Wings + Orbiting Orbs (Forms 7-8)",
        "Stage 5: Ascended 4-Wing Manifestation + Crown Halo (Forms 9-10)",
        "Stage 6: Sovereign 6-Wing Zenith + Sacred Rings (Forms 11-12)"
    };

    private static final double[] DEFAULT_IRL_DAYS = {
        0.25, 0.5, 1.0, 1.5, 2.0, 3.0, 4.0, 5.0, 6.5, 8.0, 10.0, 14.0
    };

    private static final int[] DEFAULT_REPS = {
        10, 20, 35, 55, 85, 125, 180, 250, 350, 500, 700, 1000
    };

    private static final double[] DEFAULT_COOLDOWNS = {
        3.0, 4.0, 5.0, 6.0, 7.0, 8.5, 9.5, 11.0, 12.0, 13.5, 15.0, 18.0
    };

    private final ElementalCraft plugin;
    private final File file;
    private YamlConfiguration cfg;

    public FormMasteryManager(ElementalCraft plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "mastery.yml");
        reload();
    }

    public void reload() {
        if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    public void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save mastery.yml: " + e.getMessage());
        }
    }

    public String powerKey(List<ElementRegistry.ElementData> elements) {
        if (elements == null || elements.isEmpty()) return "default";
        List<String> syms = new ArrayList<>();
        for (ElementRegistry.ElementData ed : elements) {
            syms.add(ed.symbol().toLowerCase(Locale.ROOT));
        }
        Collections.sort(syms);
        return String.join("_", syms);
    }

    private String base(UUID uuid, String pKey) {
        return "players." + uuid + ".powers." + pKey;
    }

    public void ensureInitialized(UUID uuid, String pKey) {
        String p = base(uuid, pKey);
        if (!cfg.contains(p + ".selectedForm")) {
            cfg.set(p + ".selectedForm", 1);
            cfg.set(p + ".unlockedMax", 0);
            cfg.set(p + ".form1.startMillis", System.currentTimeMillis());
            cfg.set(p + ".form1.reps", 0);
            save();
        }
    }

    public int getSelectedForm(UUID uuid, String pKey) {
        ensureInitialized(uuid, pKey);
        return Math.max(1, Math.min(MAX_FORMS, cfg.getInt(base(uuid, pKey) + ".selectedForm", 1)));
    }

    public void setSelectedForm(UUID uuid, String pKey, int form) {
        ensureInitialized(uuid, pKey);
        int clamped = Math.max(1, Math.min(MAX_FORMS, form));
        cfg.set(base(uuid, pKey) + ".selectedForm", clamped);
        String fp = base(uuid, pKey) + ".form" + clamped;
        if (!cfg.contains(fp + ".startMillis")) {
            cfg.set(fp + ".startMillis", System.currentTimeMillis());
        }
        save();
    }

    public int getUnlockedMax(UUID uuid, String pKey) {
        ensureInitialized(uuid, pKey);
        return Math.max(0, Math.min(MAX_FORMS, cfg.getInt(base(uuid, pKey) + ".unlockedMax", 0)));
    }

    public int getEvolutionStage(UUID uuid, String pKey) {
        int max = getUnlockedMax(uuid, pKey);
        if (max <= 0) return 0;
        return Math.min(6, (max + 1) / 2);
    }

    public String getEvolutionStageName(int stage) {
        return EVOLUTION_STAGE_NAMES[Math.max(0, Math.min(6, stage))];
    }

    public boolean isFormMastered(UUID uuid, String pKey, int form) {
        return form >= 1 && form <= getUnlockedMax(uuid, pKey);
    }

    public int getReps(UUID uuid, String pKey, int form) {
        ensureInitialized(uuid, pKey);
        return cfg.getInt(base(uuid, pKey) + ".form" + form + ".reps", 0);
    }

    public int getRequiredReps(int form) {
        int idx = Math.max(0, Math.min(MAX_FORMS - 1, form - 1));
        return plugin.getConfig().getInt("forms.practice-reps." + form, DEFAULT_REPS[idx]);
    }

    public long getRequiredMillis(int form) {
        int idx = Math.max(0, Math.min(MAX_FORMS - 1, form - 1));
        double days = plugin.getConfig().getDouble("forms.irl-days." + form, DEFAULT_IRL_DAYS[idx]);
        return (long) (days * 86_400_000L);
    }

    public long getElapsedMillis(UUID uuid, String pKey, int form) {
        ensureInitialized(uuid, pKey);
        String key = base(uuid, pKey) + ".form" + form + ".startMillis";
        long start = cfg.getLong(key, 0L);
        if (start <= 0L) {
            start = System.currentTimeMillis();
            cfg.set(key, start);
            save();
        }
        return Math.max(0L, System.currentTimeMillis() - start);
    }

    public long getRemainingMillis(UUID uuid, String pKey, int form) {
        return Math.max(0L, getRequiredMillis(form) - getElapsedMillis(uuid, pKey, form));
    }

    public String formatDuration(long millis) {
        if (millis <= 0L) return "Ready";
        long sec = millis / 1000L;
        long days = sec / 86400L;
        long hrs = (sec % 86400L) / 3600L;
        long mins = (sec % 3600L) / 60L;
        if (days > 0) return days + "d " + hrs + "h " + mins + "m";
        if (hrs > 0) return hrs + "h " + mins + "m";
        return Math.max(1L, mins) + "m";
    }

    public String getFormDisplayTitle(int form, FormArchitectMinion.PowerBlueprint blueprint) {
        int idx = Math.max(0, Math.min(MAX_FORMS - 1, form - 1));
        return ORDINAL_NAMES[idx] + ": " + blueprint.form(form).customTitle();
    }

    public boolean needsMeditation(List<ElementRegistry.ElementData> elements) {
        if (elements == null || elements.isEmpty()) return false;
        return switch (elements.get(0).trait()) {
            case CRYO_FREEZE, LIFE_OXYGEN, BUOYANT_FLOAT, NEON_BLIND_LASER,
                 DIAMOND_HARDEN, BONE_MINERAL_SHIELD, MAGNETIC_PULL, UNSTABLE_SUPERHEAVY -> true;
            default -> false;
        };
    }

    public String getTrainingMethodLabel(List<ElementRegistry.ElementData> elements) {
        return needsMeditation(elements) ? "Meditation (Meditation Station)" : "Form Practice (Drills & Combat)";
    }

    public long getCooldownMillis(int form) {
        int idx = Math.max(0, Math.min(MAX_FORMS - 1, form - 1));
        double sec = plugin.getConfig().getDouble("forms.cooldown-seconds." + form, DEFAULT_COOLDOWNS[idx]);
        return (long) (Math.max(0.5, sec) * 1000L);
    }

    public int getFormUses(UUID uuid, String pKey, int form) {
        ensureInitialized(uuid, pKey);
        return cfg.getInt(base(uuid, pKey) + ".form" + form + ".uses", 0);
    }

    public void recordFormUse(UUID uuid, String pKey, int form) {
        if (form < 1 || form > MAX_FORMS) return;
        ensureInitialized(uuid, pKey);
        String key = base(uuid, pKey) + ".form" + form + ".uses";
        cfg.set(key, cfg.getInt(key, 0) + 1);
        save();
    }

    public boolean canTriggerApexAwakening(Player player, String pKey) {
        if (player.getHealth() > 3.0) return false;
        UUID uuid = player.getUniqueId();
        if (getUnlockedMax(uuid, pKey) < MAX_FORMS) return false;
        for (int f = 1; f <= MAX_FORMS; f++) {
            if (getFormUses(uuid, pKey, f) < 100) return false;
        }
        return true;
    }

    public int recordIntensePractice(Player player, ImaginationEngine.BoundPower power) {
        UUID uuid = player.getUniqueId();
        List<ElementRegistry.ElementData> elements = power.elements();
        String pKey = powerKey(elements);
        ensureInitialized(uuid, pKey);

        int unlockedMax = getUnlockedMax(uuid, pKey);
        if (unlockedMax >= MAX_FORMS) return 0;

        int targetForm = Math.min(MAX_FORMS, unlockedMax + 1);
        String fp = base(uuid, pKey) + ".form" + targetForm;
        if (!cfg.contains(fp + ".startMillis")) {
            cfg.set(fp + ".startMillis", System.currentTimeMillis());
        }

        int oldReps = cfg.getInt(fp + ".reps", 0);
        int curReps = oldReps + 1;
        int reqReps = getRequiredReps(targetForm);
        cfg.set(fp + ".reps", curReps);

        int prevPct = (int) ((oldReps * 100.0) / Math.max(1, reqReps));
        int newPct = (int) ((curReps * 100.0) / Math.max(1, reqReps));
        int nextPreviewStage = Math.min(6, Math.max(1, (targetForm + 1) / 2));
        String styleDesc = VfxEngine.describeMergedVisualStyle(elements);

        if ((prevPct < 25 && newPct >= 25) || (prevPct < 50 && newPct >= 50) || (prevPct < 75 && newPct >= 75)) {
            int milestone = newPct >= 75 ? 75 : (newPct >= 50 ? 50 : 25);
            VfxEngine.playTrainingGlimpse(plugin, player, elements, nextPreviewStage);
            if (milestone == 25) {
                player.sendMessage(ChatColor.LIGHT_PURPLE + "✦ [Training Glimpse 25%] " + ChatColor.AQUA
                    + "Faint " + styleDesc + " wisps flickered behind you and faded... Keep training to crack the seal!");
            } else if (milestone == 50) {
                player.sendMessage(ChatColor.LIGHT_PURPLE + "✦ [Training Glimpse 50%] " + ChatColor.AQUA
                    + "Partial " + styleDesc + " manifestations surged before dissolving! The seal is weakening!");
            } else {
                player.sendMessage(ChatColor.LIGHT_PURPLE + "✦ [Training Glimpse 75%] " + ChatColor.GOLD
                    + "Your " + styleDesc + " manifestation nearly solidified! Finish your reps & IRL conditioning!");
            }
        }

        long remMillis = getRemainingMillis(uuid, pKey, targetForm);
        FormArchitectMinion.PowerBlueprint bp = plugin.getAiMinion().getOrSynthesize(
            pKey, power.powerName(), power.imaginationPrompt(), elements);
        String title = getFormDisplayTitle(targetForm, bp);

        if (curReps >= reqReps && remMillis <= 0L && unlockedMax < targetForm) {
            int oldStage = getEvolutionStage(uuid, pKey);
            cfg.set(base(uuid, pKey) + ".unlockedMax", targetForm);
            cfg.set(base(uuid, pKey) + ".selectedForm", targetForm);
            if (targetForm < MAX_FORMS) {
                cfg.set(base(uuid, pKey) + ".form" + (targetForm + 1) + ".startMillis", System.currentTimeMillis());
            }
            save();
            player.sendMessage(ChatColor.GOLD + "✦ [FORM UNSEALED - " + power.powerName() + "] " + ChatColor.AQUA + title + ChatColor.GREEN + " UNLOCKED!");
            player.sendTitle(ChatColor.GOLD + "✦ FORM UNSEALED ✦", ChatColor.AQUA + title, 6, 42, 12);
            int newStage = getEvolutionStage(uuid, pKey);
            if (newStage > oldStage) {
                player.sendMessage(ChatColor.LIGHT_PURPLE + "★ [TRAINING EVOLUTION] Unlocked " + ChatColor.GOLD
                    + getEvolutionStageName(newStage) + ChatColor.AQUA + " (" + styleDesc + ")!");
                VfxEngine.playTrainingGlimpse(plugin, player, elements, newStage);
            }
            return targetForm;
        }

        save();
        String timeNote = remMillis > 0L
            ? ChatColor.YELLOW + " | IRL Time Left: " + ChatColor.WHITE + formatDuration(remMillis)
            : ChatColor.GREEN + " | IRL Time Ready!";
        plugin.sendActionBar(player,
            ChatColor.AQUA + "Unsealing " + ORDINAL_NAMES[targetForm - 1] + ": "
            + ChatColor.WHITE + Math.min(curReps, reqReps) + "/" + reqReps + " Reps" + timeNote);
        return 0;
    }
}
