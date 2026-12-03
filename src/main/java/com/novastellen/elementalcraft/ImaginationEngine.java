package com.novastellen.elementalcraft;

import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

public class ImaginationEngine {

    public record BoundPower(
        String powerName,
        List<ElementRegistry.ElementData> elements,
        String imaginationPrompt,
        String mergedLineage,
        int masteryForm
    ) {}

    private final ElementalCraft plugin;
    private final ElementRegistry registry;

    public ImaginationEngine(ElementalCraft plugin, ElementRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
    }

    public String generateOrbName(List<ElementRegistry.ElementData> elements) {
        if (elements.isEmpty()) return "Primordial Elemental Orb";
        if (elements.size() == 1) return elements.get(0).name() + " Essence Orb";
        if (elements.size() == 2) {
            return elements.get(0).name() + "-" + elements.get(1).name() + " Fusion Orb";
        }
        return elements.get(0).symbol() + "•" + elements.get(1).symbol() + "•" + elements.get(2).symbol() + " Trinity Orb";
    }

    public String pickOrbModel(List<ElementRegistry.ElementData> elements) {
        if (elements.isEmpty()) return "orb_elemental";
        if (elements.size() >= 3) return "orb_custom";
        return elements.get(0).trait().orbModel();
    }

    public String generatePowerName(List<ElementRegistry.ElementData> elements, String imagination) {
        if (imagination != null && !imagination.isBlank()) {
            String clean = imagination.trim();
            return Character.toUpperCase(clean.charAt(0)) + clean.substring(1);
        }
        if (elements.isEmpty()) return "Primordial Forms";
        if (elements.size() == 1) return elements.get(0).name() + " Forms";
        if (elements.size() == 2) return elements.get(0).name() + " & " + elements.get(1).name() + " Forms";
        return elements.get(0).symbol() + "-" + elements.get(1).symbol() + "-" + elements.get(2).symbol() + " Sovereign Forms";
    }

    public void applyPassiveElementEffects(Player player, List<ElementRegistry.ElementData> elements, boolean isFullPower, int unlockedForms) {
        int tier = (isFullPower && unlockedForms >= 6) ? 1 : 0;
        int dur = isFullPower ? 60 : 40;
        for (ElementRegistry.ElementData ed : elements) {
            switch (ed.trait()) {
                case BUOYANT_FLOAT -> {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, dur, tier, true, false));
                    if (isFullPower) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, dur, tier, true, false));
                        if (player.isSneaking() && !player.isOnGround()) {
                            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 30, 0, true, false));
                        }
                    }
                }
                case CONDUCTIVE_LIGHTNING -> {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, dur, tier, true, false));
                    if (isFullPower) player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, dur, tier, true, false));
                }
                case NEON_BLIND_LASER -> {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, dur, tier, true, false));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 240, 0, true, false));
                }
                case FLAMMABLE_GAS, ALKALI_BLAST -> {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, dur, 0, true, false));
                    if (isFullPower && player.isSprinting()) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 35, 0, true, false));
                    }
                }
                case CRYO_FREEZE -> {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, dur, 0, true, false));
                }
                case LIFE_OXYGEN -> {
                    if (isFullPower) player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, dur, 0, true, false));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, dur, 0, true, false));
                }
                case DIAMOND_HARDEN, BONE_MINERAL_SHIELD -> {
                    if (isFullPower) player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, dur, 0, true, false));
                }
                case HEAVY_ARMOR_IMPACT, MAGNETIC_PULL, UNSTABLE_SUPERHEAVY -> {
                    if (isFullPower) player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, dur, 0, true, false));
                }
                case CORROSIVE_ACID, LIQUID_METAL_TOXIN, RADIOACTIVE_DECAY -> {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 240, 0, true, false));
                }
            }
        }
    }

    public void castOrb(Player player, String orbName, List<ElementRegistry.ElementData> elems) {
        World world = player.getWorld();
        world.playSound(player.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.0f, 1.25f);
        VfxEngine.playOrbCastAnimation(plugin, player, elems);

        Vector dir = player.getEyeLocation().getDirection().normalize();
        double dmg = 4.5 + elems.size() * 1.6;
        for (LivingEntity target : world.getLivingEntities()) {
            if (target.equals(player)) continue;
            if (target.getLocation().distance(player.getLocation()) > 15.0) continue;
            Vector toTarget = target.getEyeLocation().toVector().subtract(player.getEyeLocation().toVector()).normalize();
            if (dir.dot(toTarget) > 0.78) {
                target.damage(dmg, player);
                applyElementTraits(player, target, elems, 2, FormArchitectMinion.SynergyReaction.NONE);
            }
        }
        plugin.sendActionBar(player, ChatColor.LIGHT_PURPLE + "✦ Unleashed " + orbName + "!");
    }

    /**
     * Executes one of the 12 AI-Minion-synthesized Elemental Forms with crazy multi-phase combat & VFX!
     */
    public void castForm(Player player, BoundPower power, int formNumber) {
        int form = Math.max(1, Math.min(FormMasteryManager.MAX_FORMS, formNumber));
        List<ElementRegistry.ElementData> elems = power.elements();
        String pKey = plugin.getFormMastery().powerKey(elems);
        FormArchitectMinion.PowerBlueprint blueprint = plugin.getAiMinion().getOrSynthesize(
            pKey, power.powerName(), power.imaginationPrompt(), elems);
        FormArchitectMinion.CustomFormSpec spec = blueprint.form(form);
        FormArchitectMinion.SynergyReaction syn = blueprint.synergy();

        String fullCallout = FormMasteryManager.ORDINAL_NAMES[form - 1] + ": " + spec.customTitle() + "!";
        player.sendMessage(ChatColor.GOLD + "⚔ " + ChatColor.AQUA + "[" + power.powerName() + "] "
            + ChatColor.WHITE + ChatColor.BOLD + fullCallout);
        player.sendTitle(ChatColor.GOLD + FormMasteryManager.ORDINAL_NAMES[form - 1], ChatColor.AQUA + spec.customTitle(), 4, 30, 10);

        World world = player.getWorld();
        Location origin = player.getLocation().clone();
        Vector dir = player.getEyeLocation().getDirection().normalize();
        double baseDamage = 6.5 + (form * 2.8) + (elems.size() * 1.8);
        double reach = 7.5 + (form * 1.45);

        // Signature layered audio per combat style
        world.playSound(origin, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.35f, 0.78f + (form * 0.06f));
        playStyleAudio(world, origin, spec.style(), form);

        // Launch the custom multi-element 3D particle choreography for the assigned CombatStyle!
        VfxEngine.playStyleParticles(plugin, player, spec.style(), elems, form);

        switch (spec.style()) {
            case SCISSOR_CLEAVE -> {
                player.setVelocity(dir.clone().multiply(1.02 + form * 0.03).setY(0.24));
                hitCone(player, origin, dir, reach, 0.58, baseDamage, elems, form, syn, 0.65);
                new BukkitRunnable() {
                    @Override public void run() {
                        if (!player.isOnline()) return;
                        world.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.3f, 1.2f);
                        hitCone(player, player.getLocation(), dir, reach + 1.5, 0.52, baseDamage * 0.45, elems, form, syn, 0.85);
                    }
                }.runTaskLater(plugin, 6L);
            }
            case SAW_WHEEL_LUNGE -> {
                player.setVelocity(dir.clone().multiply(1.18 + form * 0.03).setY(0.42));
                hitCone(player, origin, dir, reach, 0.55, baseDamage * 0.85, elems, form, syn, 0.9);
                new BukkitRunnable() {
                    @Override public void run() {
                        if (!player.isOnline()) return;
                        Location end = player.getLocation();
                        world.playSound(end, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.25f);
                        hitRadial(player, end, 6.0 + form * 0.25, baseDamage * 0.65, elems, form, syn, 1.05, 0.55);
                    }
                }.runTaskLater(plugin, 10L);
            }
            case SERPENT_CONVERGENCE -> {
                player.setVelocity(dir.clone().multiply(1.22).setY(0.25));
                Location converge = origin.clone().add(dir.clone().multiply(Math.min(13.0, reach * 0.75)));
                for (LivingEntity target : world.getLivingEntities()) {
                    if (target.equals(player) || target.getLocation().distance(origin) > reach) continue;
                    Vector toTarget = target.getEyeLocation().toVector().subtract(player.getEyeLocation().toVector()).normalize();
                    if (dir.dot(toTarget) > 0.52) {
                        target.damage(baseDamage * 0.75, player);
                        applyElementTraits(player, target, elems, form, syn);
                        Vector pull = converge.toVector().subtract(target.getLocation().toVector()).normalize().multiply(0.9).setY(0.32);
                        target.setVelocity(pull);
                    }
                }
                new BukkitRunnable() {
                    @Override public void run() {
                        if (!player.isOnline()) return;
                        world.playSound(converge, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.1f, 1.3f);
                        hitRadial(player, converge, 6.5, baseDamage * 0.65, elems, form, syn, 1.15, 0.55);
                    }
                }.runTaskLater(plugin, 10L);
            }
            case TIDAL_TRIPLE_WAVE -> {
                player.setVelocity(dir.clone().multiply(0.95).setY(0.26));
                new BukkitRunnable() {
                    int wv = 0;
                    @Override public void run() {
                        wv++;
                        if (wv > 3) { cancel(); return; }
                        Location waveSpot = origin.clone().add(dir.clone().multiply(wv * 4.2));
                        world.playSound(waveSpot, Sound.ENTITY_PLAYER_SPLASH, 1.25f, 0.85f + wv * 0.1f);
                        hitRadial(player, waveSpot, 5.2, baseDamage * 0.50, elems, form, syn, 0.95, 0.48);
                    }
                }.runTaskTimer(plugin, 2L, 4L);
            }
            case CELESTIAL_RAIN_BARRAGE -> {
                Location targetZone = origin.clone().add(dir.clone().multiply(6.5));
                new BukkitRunnable() {
                    int pulse = 0;
                    @Override public void run() {
                        pulse++;
                        if (pulse > 4) { cancel(); return; }
                        world.playSound(targetZone, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.1f, 1.1f + pulse * 0.12f);
                        hitRadial(player, targetZone, 6.2, baseDamage * 0.38, elems, form, syn, 0.35, 0.20);
                    }
                }.runTaskTimer(plugin, 4L, 5L);
            }
            case CYCLONE_SINGULARITY -> {
                Location center = origin.clone();
                new BukkitRunnable() {
                    int step = 0;
                    @Override public void run() {
                        step++;
                        if (step > 4) { cancel(); return; }
                        if (step < 4) {
                            for (LivingEntity target : world.getLivingEntities()) {
                                if (target.equals(player) || target.getLocation().distance(center) > 8.5) continue;
                                Vector in = center.clone().add(0, 2.2, 0).toVector().subtract(target.getLocation().toVector()).normalize().multiply(0.75);
                                target.setVelocity(in);
                                target.damage(baseDamage * 0.32, player);
                                applyElementTraits(player, target, elems, form, syn);
                            }
                        } else {
                            world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.3f, 0.9f);
                            hitRadial(player, center, 9.0, baseDamage * 0.80, elems, form, syn, 1.5, -0.4);
                        }
                    }
                }.runTaskTimer(plugin, 2L, 5L);
            }
            case PIERCING_RAIL_LANCE -> {
                Location eye = player.getEyeLocation();
                for (LivingEntity target : world.getLivingEntities()) {
                    if (target.equals(player)) continue;
                    double dist = target.getLocation().distance(eye);
                    if (dist > 24.0) continue;
                    Vector toTarget = target.getEyeLocation().toVector().subtract(eye.toVector()).normalize();
                    if (dir.dot(toTarget) > 0.90) {
                        target.damage(baseDamage * 1.25, player);
                        applyElementTraits(player, target, elems, form, syn);
                        target.setVelocity(dir.clone().multiply(1.4).setY(0.35));
                    }
                }
            }
            case SKYFALL_METEOR_BASIN -> {
                player.setVelocity(new Vector(dir.getX() * 0.55, 0.92, dir.getZ() * 0.55));
                player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 40, 2, true, false));
                new BukkitRunnable() {
                    @Override public void run() {
                        if (!player.isOnline()) return;
                        Location impact = player.getLocation();
                        world.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.45f, 0.72f);
                        world.playSound(impact, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 1.15f);
                        hitRadial(player, impact, 10.5, baseDamage * 1.22, elems, form, syn, 1.5, 0.8);
                    }
                }.runTaskLater(plugin, 9L);
            }
            case PHANTOM_BLITZ_CHAIN -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 50, 2, true, false));
                new BukkitRunnable() {
                    int hop = 0;
                    @Override public void run() {
                        hop++;
                        if (hop > 4 || !player.isOnline()) { cancel(); return; }
                        Location spot = origin.clone().add(dir.clone().multiply(hop * 3.8));
                        world.playSound(spot, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 1.2f + hop * 0.1f);
                        hitRadial(player, spot, 5.2, baseDamage * 0.42, elems, form, syn, 0.6, 0.25);
                    }
                }.runTaskTimer(plugin, 1L, 4L);
            }
            case ETERNAL_DRAGON_FLUX -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 70, 1, true, false));
                player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 90, 1, true, false));
                player.setVelocity(dir.clone().multiply(0.95).setY(0.30));
                new BukkitRunnable() {
                    int pulse = 0;
                    @Override public void run() {
                        pulse++;
                        if (pulse > 3) { cancel(); return; }
                        Location head = origin.clone().add(dir.clone().multiply(pulse * 7.0));
                        world.playSound(head, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.25f, 0.9f + pulse * 0.12f);
                        double mult = (pulse == 3) ? 0.90 : 0.52;
                        hitRadial(player, head, 6.2 + pulse * 0.9, baseDamage * mult, elems, form, syn, 1.35, 0.6);
                        if (pulse == 3) world.playSound(head, Sound.ENTITY_GENERIC_EXPLODE, 1.4f, 0.82f);
                    }
                }.runTaskTimer(plugin, 4L, 6L);
            }
            case ZERO_POINT_DOMAIN -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 100, 1, true, false));
                player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1, true, false));
                Location domainCenter = origin.clone();
                new BukkitRunnable() {
                    int wave = 0;
                    @Override public void run() {
                        wave++;
                        if (wave > 3) { cancel(); return; }
                        world.playSound(domainCenter, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1.15f, 1.1f + wave * 0.15f);
                        for (LivingEntity target : world.getLivingEntities()) {
                            if (target.equals(player) || target.getLocation().distance(domainCenter) > 11.5) continue;
                            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 55, 2));
                            target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 55, 1));
                            target.damage(baseDamage * 0.48, player);
                            applyElementTraits(player, target, elems, form, syn);
                        }
                    }
                }.runTaskTimer(plugin, 8L, 10L);
            }
            case ZENITH_SUPERNOVA -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 110, 2, true, false));
                player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 110, 1, true, false));
                player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 140, 2, true, false));
                Location zenithCenter = origin.clone();
                new BukkitRunnable() {
                    int phase = 0;
                    @Override public void run() {
                        phase++;
                        if (phase > 3) { cancel(); return; }
                        if (phase < 3) {
                            world.playSound(zenithCenter, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.1f, 1.15f + phase * 0.12f);
                            hitRadial(player, zenithCenter, 12.0, baseDamage * 0.45, elems, form, syn, 0.5, 0.35);
                        } else {
                            world.playSound(zenithCenter, Sound.ENTITY_WITHER_SPAWN, 1.15f, 1.15f);
                            world.playSound(zenithCenter, Sound.ENTITY_GENERIC_EXPLODE, 1.55f, 0.68f);
                            hitRadial(player, zenithCenter, 14.0, baseDamage * 1.15, elems, form, syn, 2.0, 0.85);
                        }
                    }
                }.runTaskTimer(plugin, 11L, 11L);
            }
        }
    }

    private void playStyleAudio(World world, Location origin, FormArchitectMinion.CombatStyle style, int form) {
        switch (style) {
            case SCISSOR_CLEAVE -> world.playSound(origin, Sound.ITEM_TRIDENT_THROW, 1.2f, 1.25f);
            case SAW_WHEEL_LUNGE -> world.playSound(origin, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.25f, 1.05f);
            case SERPENT_CONVERGENCE -> world.playSound(origin, Sound.ENTITY_PHANTOM_SWOOP, 1.3f, 0.85f);
            case TIDAL_TRIPLE_WAVE -> world.playSound(origin, Sound.ENTITY_PLAYER_SPLASH, 1.3f, 0.9f);
            case CELESTIAL_RAIN_BARRAGE -> world.playSound(origin, Sound.BLOCK_BEACON_ACTIVATE, 1.1f, 1.35f);
            case CYCLONE_SINGULARITY -> world.playSound(origin, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.2f, 1.15f);
            case PIERCING_RAIL_LANCE -> world.playSound(origin, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 1.45f);
            case SKYFALL_METEOR_BASIN -> world.playSound(origin, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.3f, 1.1f);
            case PHANTOM_BLITZ_CHAIN -> world.playSound(origin, Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.2f, 1.3f);
            case ETERNAL_DRAGON_FLUX -> {
                world.playSound(origin, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.3f, 1.05f);
                world.playSound(origin, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 1.25f);
            }
            case ZERO_POINT_DOMAIN -> world.playSound(origin, Sound.BLOCK_BEACON_AMBIENT, 1.3f, 0.9f);
            case ZENITH_SUPERNOVA -> {
                world.playSound(origin, Sound.BLOCK_END_PORTAL_SPAWN, 1.2f, 0.9f);
                world.playSound(origin, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.3f, 1.1f);
            }
        }
    }

    private void hitCone(Player caster, Location origin, Vector dir, double reach, double minDot, double dmg,
                         List<ElementRegistry.ElementData> elems, int form, FormArchitectMinion.SynergyReaction syn, double knockStrength) {
        for (LivingEntity target : origin.getWorld().getLivingEntities()) {
            if (target.equals(caster) || target.getLocation().distance(origin) > reach) continue;
            Vector toTarget = target.getEyeLocation().toVector().subtract(origin.clone().add(0, 1.0, 0).toVector()).normalize();
            if (dir.dot(toTarget) > minDot) {
                target.damage(dmg, caster);
                applyElementTraits(caster, target, elems, form, syn);
                Vector kb = target.getLocation().toVector().subtract(origin.toVector()).normalize().multiply(knockStrength).setY(0.32);
                target.setVelocity(kb);
            }
        }
    }

    private void hitRadial(Player caster, Location center, double radius, double dmg,
                           List<ElementRegistry.ElementData> elems, int form, FormArchitectMinion.SynergyReaction syn,
                           double knockStrength, double liftY) {
        for (LivingEntity target : center.getWorld().getLivingEntities()) {
            if (target.equals(caster) || target.getLocation().distance(center) > radius) continue;
            target.damage(dmg, caster);
            applyElementTraits(caster, target, elems, form, syn);
            Vector diff = target.getLocation().toVector().subtract(center.toVector());
            if (diff.lengthSquared() < 0.01) diff = new Vector(0.1, 0, 0.1);
            target.setVelocity(diff.normalize().multiply(knockStrength).setY(liftY));
        }
    }

    private void applyElementTraits(Player caster, LivingEntity target, List<ElementRegistry.ElementData> elems,
                                    int form, FormArchitectMinion.SynergyReaction syn) {
        int dur = 70 + form * 22;
        for (ElementRegistry.ElementData ed : elems) {
            switch (ed.trait()) {
                case FLAMMABLE_GAS, ALKALI_BLAST -> {
                    target.setFireTicks(dur + 40);
                    if (form >= 6) target.getWorld().spawnParticle(Particle.EXPLOSION, target.getLocation().add(0, 1, 0), 2, 0.35, 0.35, 0.35, 0);
                }
                case CRYO_FREEZE -> {
                    target.setFreezeTicks(dur + 110);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, dur, Math.min(4, form / 3)));
                }
                case CONDUCTIVE_LIGHTNING -> {
                    if (form >= 4) target.getWorld().strikeLightningEffect(target.getLocation());
                }
                case CORROSIVE_ACID, LIQUID_METAL_TOXIN, RADIOACTIVE_DECAY -> {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, dur, Math.min(3, form / 4)));
                    target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, dur / 2, 1));
                }
                case BUOYANT_FLOAT -> target.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 30 + form * 4, 1));
                case NEON_BLIND_LASER -> {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, dur, 0));
                    target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, dur, 0));
                }
                case MAGNETIC_PULL -> {
                    Vector pull = caster.getLocation().toVector().subtract(target.getLocation().toVector()).normalize().multiply(0.95);
                    target.setVelocity(pull);
                }
                case LIFE_OXYGEN, BONE_MINERAL_SHIELD, DIAMOND_HARDEN -> {
                    caster.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 70, 1));
                    caster.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 90, Math.min(2, form / 5)));
                }
                case HEAVY_ARMOR_IMPACT, UNSTABLE_SUPERHEAVY -> {
                    Vector knock = target.getLocation().toVector().subtract(caster.getLocation().toVector()).normalize().multiply(1.3 + form * 0.1).setY(0.48);
                    target.setVelocity(knock);
                }
            }
        }

        // Trigger AI-Minion Elemental Synergy Reactions on Forms 3+!
        if (syn != FormArchitectMinion.SynergyReaction.NONE && form >= 3) {
            triggerSynergyReaction(caster, target, elems, form, syn);
        }
    }

    private void triggerSynergyReaction(Player caster, LivingEntity target, List<ElementRegistry.ElementData> elems,
                                        int form, FormArchitectMinion.SynergyReaction syn) {
        Location tLoc = target.getLocation().add(0, 1.0, 0);
        World w = target.getWorld();
        switch (syn) {
            case THERMAL_SHATTER -> {
                VfxEngine.playSynergyBurst(tLoc, elems);
                w.playSound(tLoc, Sound.BLOCK_GLASS_BREAK, 1.2f, 0.7f);
                target.damage(3.0 + form * 0.5, caster);
            }
            case SUPERCONDUCT_CHAIN -> {
                w.strikeLightningEffect(target.getLocation());
                for (LivingEntity near : w.getLivingEntities()) {
                    if (near.equals(caster) || near.equals(target)) continue;
                    if (near.getLocation().distance(target.getLocation()) <= 7.0) {
                        near.damage(2.5 + form * 0.4, caster);
                        VfxEngine.playLightningArc(tLoc, near.getLocation().add(0, 1.0, 0), elems);
                    }
                }
            }
            case VOLATILE_MELTDOWN -> {
                target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 80, 1));
                VfxEngine.playSynergyBurst(tLoc, elems);
            }
            case SINGULARITY_CRUSH -> {
                for (LivingEntity near : w.getLivingEntities()) {
                    if (near.equals(caster) || near.equals(target)) continue;
                    if (near.getLocation().distance(target.getLocation()) <= 6.5) {
                        Vector pull = tLoc.toVector().subtract(near.getLocation().toVector()).normalize().multiply(0.9);
                        near.setVelocity(pull);
                    }
                }
                VfxEngine.playSynergyBurst(tLoc, elems);
            }
            case PRISMATIC_OVERDRIVE -> {
                caster.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1, true, false));
                caster.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 60, 1, true, false));
                target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0));
            }
            case TRINITY_CATACLYSM -> {
                VfxEngine.playSynergyBurst(tLoc, elems);
                target.damage(2.5 + form * 0.45, caster);
            }
            case NONE -> {}
        }
    }

    public void castApexAwakening(Player player, BoundPower power) {
        List<ElementRegistry.ElementData> elems = power.elements();
        String title = ChatColor.GOLD + "" + ChatColor.BOLD + "✦ ECLIPSE ZENITH: " + power.powerName().toUpperCase(Locale.ROOT) + " ✦";
        player.sendMessage(title);
        player.sendTitle(ChatColor.GOLD + "✦ ECLIPSE ZENITH ✦", ChatColor.AQUA + power.powerName(), 8, 46, 14);

        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 110, 3));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 180, 3));
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 120, 2));

        VfxEngine.playApexAwakeningVfx(plugin, player, elems);

        Location center = player.getLocation().clone();
        double cataclysmDamage = 44.0 + (elems.size() * 5.0);
        hitRadial(player, center, 17.0, cataclysmDamage * 0.55, elems, 12, FormArchitectMinion.SynergyReaction.TRINITY_CATACLYSM, 1.6, 0.85);
        new BukkitRunnable() {
            @Override public void run() {
                if (!player.isOnline()) return;
                Location fin = player.getLocation();
                fin.getWorld().playSound(fin, Sound.ENTITY_GENERIC_EXPLODE, 1.6f, 0.65f);
                hitRadial(player, fin, 19.0, cataclysmDamage * 0.70, elems, 12, FormArchitectMinion.SynergyReaction.TRINITY_CATACLYSM, 2.5, 0.95);
            }
        }.runTaskLater(plugin, 28L);
    }
}
