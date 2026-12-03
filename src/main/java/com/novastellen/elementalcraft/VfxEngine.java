package com.novastellen.elementalcraft;

import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;

public class VfxEngine {

    // =========================================================================
    // MERGED-ELEMENT PALETTE & MULTI-TRAIT INSPECTOR
    // Every animation dynamically reads ALL elements/orbs merged by the player!
    // =========================================================================

    public static Color traitColor(ElementRegistry.RealTrait trait) {
        return switch (trait) {
            case FLAMMABLE_GAS -> Color.fromRGB(255, 110, 35);
            case BUOYANT_FLOAT -> Color.fromRGB(165, 245, 255);
            case CRYO_FREEZE -> Color.fromRGB(80, 210, 255);
            case LIFE_OXYGEN -> Color.fromRGB(95, 245, 175);
            case NEON_BLIND_LASER -> Color.fromRGB(255, 65, 195);
            case ALKALI_BLAST -> Color.fromRGB(255, 185, 45);
            case CORROSIVE_ACID -> Color.fromRGB(135, 255, 55);
            case DIAMOND_HARDEN -> Color.fromRGB(115, 245, 235);
            case CONDUCTIVE_LIGHTNING -> Color.fromRGB(255, 235, 75);
            case HEAVY_ARMOR_IMPACT -> Color.fromRGB(210, 145, 85);
            case MAGNETIC_PULL -> Color.fromRGB(225, 55, 95);
            case LIQUID_METAL_TOXIN -> Color.fromRGB(185, 95, 255);
            case BONE_MINERAL_SHIELD -> Color.fromRGB(245, 225, 165);
            case RADIOACTIVE_DECAY -> Color.fromRGB(75, 255, 75);
            case UNSTABLE_SUPERHEAVY -> Color.fromRGB(155, 75, 255);
        };
    }

    public static Particle traitParticle(ElementRegistry.RealTrait trait) {
        return switch (trait) {
            case FLAMMABLE_GAS -> Particle.FLAME;
            case ALKALI_BLAST -> Particle.SOUL_FIRE_FLAME;
            case CRYO_FREEZE -> Particle.SNOWFLAKE;
            case CONDUCTIVE_LIGHTNING -> Particle.ELECTRIC_SPARK;
            case BUOYANT_FLOAT -> Particle.CLOUD;
            case LIFE_OXYGEN -> Particle.HAPPY_VILLAGER;
            case CORROSIVE_ACID, LIQUID_METAL_TOXIN, RADIOACTIVE_DECAY -> Particle.WITCH;
            case NEON_BLIND_LASER, DIAMOND_HARDEN -> Particle.END_ROD;
            case MAGNETIC_PULL -> Particle.PORTAL;
            case UNSTABLE_SUPERHEAVY -> Particle.REVERSE_PORTAL;
            default -> Particle.ENCHANTED_HIT;
        };
    }

    /**
     * Collects all distinct merged colors from every element in the Orb or Merged Power.
     */
    public static List<Color> mergedColors(List<ElementRegistry.ElementData> elements) {
        List<Color> colors = new ArrayList<>();
        if (elements != null) {
            for (ElementRegistry.ElementData e : elements) {
                Color c = traitColor(e.trait());
                if (!colors.contains(c)) colors.add(c);
            }
        }
        if (colors.isEmpty()) colors.add(Color.fromRGB(90, 220, 255));
        return colors;
    }

    /**
     * Collects all distinct merged accent particles from every element in the Orb or Merged Power.
     */
    public static List<Particle> mergedParticles(List<ElementRegistry.ElementData> elements) {
        List<Particle> out = new ArrayList<>();
        if (elements != null) {
            for (ElementRegistry.ElementData e : elements) {
                Particle pt = traitParticle(e.trait());
                if (!out.contains(pt)) out.add(pt);
            }
        }
        if (out.isEmpty()) out.add(Particle.END_ROD);
        return out;
    }

    public static List<ElementRegistry.RealTrait> mergedTraits(List<ElementRegistry.ElementData> elements) {
        List<ElementRegistry.RealTrait> out = new ArrayList<>();
        if (elements != null) {
            for (ElementRegistry.ElementData e : elements) {
                if (!out.contains(e.trait())) out.add(e.trait());
            }
        }
        return out;
    }

    public static Color colorAt(List<Color> palette, int idx) {
        return palette.get(Math.floorMod(idx, palette.size()));
    }

    public static Particle particleAt(List<Particle> parts, int idx) {
        return parts.get(Math.floorMod(idx, parts.size()));
    }

    public static Color blendColor(List<ElementRegistry.ElementData> elements) {
        if (elements == null || elements.isEmpty()) return Color.fromRGB(90, 220, 255);
        int r = 0, g = 0, b = 0;
        for (ElementRegistry.ElementData e : elements) {
            Color c = traitColor(e.trait());
            r += c.getRed();
            g += c.getGreen();
            b += c.getBlue();
        }
        int n = elements.size();
        return Color.fromRGB(r / n, g / n, b / n);
    }

    public static String describeMergedVisualStyle(List<ElementRegistry.ElementData> elements) {
        List<ElementRegistry.RealTrait> traits = mergedTraits(elements);
        if (traits.isEmpty()) return "Primordial Energy";
        if (traits.size() == 1) return traits.get(0).visualArchetype();
        if (traits.size() == 2) return traits.get(0).visualArchetype() + " × " + traits.get(1).visualArchetype();
        return traits.get(0).visualArchetype() + " × " + traits.get(1).visualArchetype() + " +" + (traits.size() - 2) + " Merged";
    }

    // =========================================================================
    // 1. SYNTHESIS / MERGE ANIMATION (When crafting Orbs or Merging a Power)
    // =========================================================================
    public static void playMergeSynthesisBurst(ElementalCraft plugin, Player player, List<ElementRegistry.ElementData> mergedElements, boolean isPowerForge) {
        World w = player.getWorld();
        Location base = player.getLocation().clone().add(0, 1.1, 0);
        List<Color> colors = mergedColors(mergedElements);
        List<Particle> accents = mergedParticles(mergedElements);

        new BukkitRunnable() {
            int t = 0;
            final int max = isPowerForge ? 24 : 14;
            @Override public void run() {
                if (t >= max || !player.isOnline()) { cancel(); return; }
                Location c = player.getLocation().clone().add(0, 1.15, 0);
                double progress = t / (double) max;
                double radius = isPowerForge ? (3.2 * (1.0 - progress) + 0.35) : (2.0 * (1.0 - progress) + 0.25);

                for (int i = 0; i < colors.size(); i++) {
                    double a = (2 * Math.PI * i / colors.size()) + t * 0.48;
                    Location pt = c.clone().add(Math.cos(a) * radius, Math.sin(progress * Math.PI) * 1.1, Math.sin(a) * radius);
                    w.spawnParticle(Particle.DUST, pt, 5, 0.08, 0.08, 0.08, 0, new Particle.DustOptions(colors.get(i), 1.6f));
                    w.spawnParticle(particleAt(accents, i), pt, 2, 0.08, 0.08, 0.08, 0.02);
                }

                if (t == max - 1) {
                    for (int i = 0; i < colors.size(); i++) {
                        w.spawnParticle(Particle.DUST, c, 16, 0.8, 0.8, 0.8, 0.03, new Particle.DustOptions(colors.get(i), 1.8f));
                        w.spawnParticle(particleAt(accents, i), c, 10, 0.7, 0.7, 0.7, 0.08);
                    }
                    if (isPowerForge) {
                        w.spawnParticle(Particle.END_ROD, c, 35, 1.0, 1.0, 1.0, 0.15);
                    }
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // =========================================================================
    // 2. HELD ELEMENTAL ORB RESONANCE & ORB SURGE CAST (Depends on Merged Tubes)
    // =========================================================================
    /**
     * Renders an orbiting elemental ring around a player holding a merged Elemental Orb.
     * Shows 1 orbiting wisp per merged element in that Orb (2-element twin orbit, 3-element trinity orbit).
     */
    public static void renderHeldOrbAura(Player player, List<ElementRegistry.ElementData> orbElements, double phase) {
        World w = player.getWorld();
        Location loc = player.getLocation();
        List<Color> colors = mergedColors(orbElements);
        List<Particle> accents = mergedParticles(orbElements);
        int orbs = Math.max(1, Math.min(4, colors.size()));

        for (int i = 0; i < orbs; i++) {
            double a = phase * 1.45 + (2 * Math.PI * i / orbs);
            double r = 0.88;
            Location pt = loc.clone().add(Math.cos(a) * r, 1.15 + Math.sin(phase * 2.0 + i) * 0.22, Math.sin(a) * r);
            w.spawnParticle(Particle.DUST, pt, 2, 0.03, 0.03, 0.03, 0, new Particle.DustOptions(colors.get(i), 1.15f));
            if (((int) (phase * 10)) % 3 == 0) {
                w.spawnParticle(particleAt(accents, i), pt, 1, 0.02, 0.02, 0.02, 0.01);
            }
        }
    }

    /**
     * Unleashes a multi-element Orb Surge bolt when right-clicking a merged Elemental Orb.
     */
    public static void playOrbCastAnimation(ElementalCraft plugin, Player player, List<ElementRegistry.ElementData> orbElements) {
        World w = player.getWorld();
        Location origin = player.getEyeLocation().clone();
        Vector dir = origin.getDirection().normalize();
        Vector right = rightVec(dir);
        Vector up = right.clone().crossProduct(dir).normalize();
        List<Color> colors = mergedColors(orbElements);
        List<Particle> accents = mergedParticles(orbElements);

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 14) { cancel(); return; }
                double dist = 1.2 + t * 1.05;
                Location center = origin.clone().add(dir.clone().multiply(dist));
                for (int i = 0; i < colors.size(); i++) {
                    double a = t * 0.7 + (2 * Math.PI * i / colors.size());
                    Location pt = center.clone()
                        .add(right.clone().multiply(Math.cos(a) * 0.45))
                        .add(up.clone().multiply(Math.sin(a) * 0.45));
                    w.spawnParticle(Particle.DUST, pt, 3, 0.05, 0.05, 0.05, 0, new Particle.DustOptions(colors.get(i), 1.5f));
                    w.spawnParticle(particleAt(accents, i), pt, 1, 0.05, 0.05, 0.05, 0.02);
                }
                if (t == 13) {
                    for (int i = 0; i < colors.size(); i++) {
                        w.spawnParticle(Particle.DUST, center, 14, 0.7, 0.7, 0.7, 0.03, new Particle.DustOptions(colors.get(i), 1.7f));
                        w.spawnParticle(particleAt(accents, i), center, 8, 0.6, 0.6, 0.6, 0.06);
                    }
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // =========================================================================
    // 3. CHEST-TO-SKY POWER ORB ASCENSION (Carries All Merged Element Streams!)
    // =========================================================================
    public static void playChestToSkyOrbRelease(ElementalCraft plugin, Player player, ItemStack orbDisplayItem, List<ElementRegistry.ElementData> elements) {
        World world = player.getWorld();
        Location chestLoc = player.getLocation().clone().add(0, 1.15, 0);
        List<Color> colors = mergedColors(elements);
        List<Particle> accents = mergedParticles(elements);

        ItemDisplay orbEntity = world.spawn(chestLoc, ItemDisplay.class, disp -> {
            disp.setItemStack(orbDisplayItem);
            disp.setBillboard(Display.Billboard.CENTER);
            disp.setBrightness(new Display.Brightness(15, 15));
            disp.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f),
                new AxisAngle4f(0f, 0f, 1f, 0f),
                new Vector3f(0.75f, 0.75f, 0.75f),
                new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
        });

        world.playSound(chestLoc, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.45f);
        world.playSound(chestLoc, Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.1f, 1.3f);

        new BukkitRunnable() {
            int tick = 0;
            final int maxTicks = 65;

            @Override
            public void run() {
                if (!orbEntity.isValid() || tick >= maxTicks) {
                    if (orbEntity.isValid()) {
                        Location endLoc = orbEntity.getLocation();
                        world.spawnParticle(Particle.EXPLOSION_EMITTER, endLoc, 1);
                        world.spawnParticle(Particle.END_ROD, endLoc, 50, 1.4, 1.4, 1.4, 0.18);
                        for (int i = 0; i < colors.size(); i++) {
                            world.spawnParticle(Particle.DUST, endLoc, 28, 1.6, 1.6, 1.6, 0.05, new Particle.DustOptions(colors.get(i), 1.9f));
                            world.spawnParticle(particleAt(accents, i), endLoc, 18, 1.5, 1.5, 1.5, 0.12);
                        }
                        world.playSound(endLoc, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 1.4f, 1.2f);
                        orbEntity.remove();
                    }
                    cancel();
                    return;
                }

                double progress = tick / (double) maxTicks;
                double yOffset = 1.15 + progress * 26.0;
                double angle = tick * 0.35;
                double spiralRadius = Math.sin(progress * Math.PI) * 0.85;

                Location base = player.isOnline() ? player.getLocation() : chestLoc;
                Location target = base.clone().add(
                    Math.cos(angle) * spiralRadius,
                    yOffset,
                    Math.sin(angle) * spiralRadius
                );

                orbEntity.teleport(target);
                float scale = (float) (0.75 + Math.sin(progress * Math.PI) * 0.55);
                orbEntity.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0f),
                    new AxisAngle4f((float) angle, 0f, 1f, 0f),
                    new Vector3f(scale, scale, scale),
                    new AxisAngle4f(0f, 0f, 1f, 0f)
                ));

                // Satellite ribbons around the ascending orb for EVERY merged element!
                int streams = Math.min(4, colors.size());
                for (int s = 0; s < streams; s++) {
                    double sa = angle * 1.7 + (2 * Math.PI * s / streams);
                    Location sat = target.clone().add(Math.cos(sa) * 0.55, 0, Math.sin(sa) * 0.55);
                    world.spawnParticle(Particle.DUST, sat, 4, 0.1, 0.1, 0.1, 0.01, new Particle.DustOptions(colors.get(s), 1.55f));
                    if (tick % 2 == 0) {
                        world.spawnParticle(particleAt(accents, s), sat, 2, 0.12, 0.12, 0.12, 0.02);
                    }
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // =========================================================================
    // 4. MERGED-POWER TRAINING MANIFESTATIONS (WINGS / HALOS / RINGS BY TRAIT!)
    // Shape, motion, colors & particles depend directly on what the player merged!
    // =========================================================================
    public static void renderMasteryManifestation(Player player, List<ElementRegistry.ElementData> elements, int stage, double phase) {
        World world = player.getWorld();
        Location loc = player.getLocation();
        double yawRad = Math.toRadians(loc.getYaw());
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        double rightX = Math.cos(yawRad);
        double rightZ = Math.sin(yawRad);

        List<Color> colors = mergedColors(elements);
        List<Particle> accents = mergedParticles(elements);
        List<ElementRegistry.RealTrait> traits = mergedTraits(elements);
        ElementRegistry.RealTrait primaryTrait = traits.isEmpty() ? ElementRegistry.RealTrait.DIAMOND_HARDEN : traits.get(0);

        // Stage 0: Raw unstable sparks cycling across ALL merged elements (signals more training needed)
        if (stage <= 0) {
            for (int side = 0; side < 2; side++) {
                int sign = (side == 0) ? -1 : 1;
                double jx = (Math.random() - 0.5) * 0.28;
                double jy = (Math.random() - 0.5) * 0.28;
                Location pt = loc.clone().add(
                    rightX * (sign * 0.48) - fwdX * 0.25 + jx,
                    1.15 + jy,
                    rightZ * (sign * 0.48) - fwdZ * 0.25
                );
                world.spawnParticle(Particle.DUST, pt, 1, 0, 0, 0, 0, new Particle.DustOptions(colorAt(colors, side), 1.05f));
                if (Math.random() < 0.35) {
                    world.spawnParticle(particleAt(accents, side), pt, 1, 0.02, 0.02, 0.02, 0.01);
                }
            }
            return;
        }

        double flap = Math.sin(phase * 1.4) * 0.16;
        int wingPairs = (stage >= 6) ? 3 : (stage >= 5 ? 2 : 1);
        double maxSpan = switch (stage) {
            case 1 -> 0.78;
            case 2 -> 1.28;
            case 3 -> 1.68;
            case 4 -> 2.08;
            case 5 -> 2.30;
            default -> 2.60;
        };
        int pointsPerWing = (stage == 1) ? 5 : (stage == 2 ? 8 : 11);

        // Wing silhouette varies by the player's merged primary archetype!
        boolean jaggedLightning = (primaryTrait == ElementRegistry.RealTrait.CONDUCTIVE_LIGHTNING);
        boolean crystallineAngular = (primaryTrait == ElementRegistry.RealTrait.CRYO_FREEZE
            || primaryTrait == ElementRegistry.RealTrait.DIAMOND_HARDEN
            || primaryTrait == ElementRegistry.RealTrait.HEAVY_ARMOR_IMPACT
            || primaryTrait == ElementRegistry.RealTrait.BONE_MINERAL_SHIELD);
        boolean soaringFlame = (primaryTrait == ElementRegistry.RealTrait.FLAMMABLE_GAS
            || primaryTrait == ElementRegistry.RealTrait.ALKALI_BLAST
            || primaryTrait == ElementRegistry.RealTrait.NEON_BLIND_LASER);
        boolean voidSingularity = (primaryTrait == ElementRegistry.RealTrait.MAGNETIC_PULL
            || primaryTrait == ElementRegistry.RealTrait.UNSTABLE_SUPERHEAVY);

        for (int pair = 0; pair < wingPairs; pair++) {
            double pairYOffset = (pair == 0) ? 1.28 : (pair == 1 ? 0.90 : 1.64);
            double pairScale = (pair == 0) ? 1.0 : (pair == 1 ? 0.72 : 0.78);
            double pairBack = 0.32 + pair * 0.12;

            for (int sideIdx = 0; sideIdx < 2; sideIdx++) {
                int side = (sideIdx == 0) ? -1 : 1;
                // Dual-element powers tint Left/Right or Pair 1/Pair 2 with different merged colors!
                Color wingMainCol = colorAt(colors, pair + sideIdx);
                Color wingTipCol = colorAt(colors, pair + sideIdx + 1);
                Particle wingAccent = particleAt(accents, pair + sideIdx);
                Particle.DustOptions dustMain = new Particle.DustOptions(wingMainCol, 1.08f);
                Particle.DustOptions dustTip = new Particle.DustOptions(wingTipCol, 0.98f);

                for (int i = 1; i <= pointsPerWing; i++) {
                    double t = i / (double) pointsPerWing;
                    double span = t * maxSpan * pairScale;
                    double archY;
                    if (jaggedLightning) {
                        // Sharp zigzagging thunder wings
                        archY = ((i % 2 == 0) ? 0.22 : -0.14) + Math.sin(t * Math.PI * 0.8) * (0.58 * pairScale);
                    } else if (crystallineAngular) {
                        // Swept angular crystal/metal blade feathers
                        archY = (t < 0.45 ? t * 1.45 : (0.65 - (t - 0.45) * 0.85)) * pairScale;
                    } else if (soaringFlame) {
                        // High upward-curling phoenix / light-blade wings
                        archY = Math.sin(t * Math.PI * 0.72) * (0.95 * pairScale) + (t * 0.25 * pairScale);
                    } else if (voidSingularity) {
                        // Sweeping inverted crescent void arcs
                        archY = Math.cos(t * Math.PI * 0.85) * (0.65 * pairScale) + 0.15;
                    } else {
                        // Graceful feathered wind / life / toxin wings
                        archY = Math.sin(t * Math.PI * 0.85) * (0.72 * pairScale) - (t * t * 0.35 * pairScale);
                    }

                    double wingSweepBack = pairBack + (t * 0.55) + flap * t;
                    Location upperPt = loc.clone().add(
                        rightX * (side * span) - fwdX * wingSweepBack,
                        pairYOffset + archY,
                        rightZ * (side * span) - fwdZ * wingSweepBack
                    );
                    world.spawnParticle(Particle.DUST, upperPt, 1, 0, 0, 0, 0, (t > 0.68 ? dustTip : dustMain));

                    // Spawn merged element's signature accent particle at wingtips!
                    if (i == pointsPerWing && Math.random() < 0.55) {
                        world.spawnParticle(wingAccent, upperPt, 1, 0.04, 0.04, 0.04, 0.01);
                    }

                    // Lower feather layer for Stage 2+
                    if (stage >= 2 && i >= 2 && i % 2 == 0) {
                        Location featherPt = upperPt.clone().add(0, -0.26 * pairScale * (1.0 - t * 0.35), 0);
                        world.spawnParticle(Particle.DUST, featherPt, 1, 0, 0, 0, 0, dustMain);
                    }
                }
            }
        }

        // Stage 3+: Rotating Merged Sigil Ring behind back (cycles all merged colors!)
        if (stage >= 3) {
            int ringPts = (stage >= 6) ? 16 : 10;
            double ringR = (stage >= 6) ? 0.94 : 0.66;
            for (int i = 0; i < ringPts; i++) {
                double a = phase + (2 * Math.PI * i / ringPts);
                Location rp = loc.clone().add(
                    rightX * (Math.cos(a) * ringR) - fwdX * 0.45,
                    1.28 + Math.sin(a) * ringR,
                    rightZ * (Math.cos(a) * ringR) - fwdZ * 0.45
                );
                world.spawnParticle(Particle.DUST, rp, 1, 0, 0, 0, 0, new Particle.DustOptions(colorAt(colors, i), 0.95f));
            }
        }

        // Stage 4+: Orbiting Elemental Orbs — one per merged element (up to 4) orbiting around you!
        if (stage >= 4) {
            int orbCount = Math.max(2, Math.min(4, colors.size()));
            for (int orb = 0; orb < orbCount; orb++) {
                double a = phase * 1.6 + (2 * Math.PI * orb / orbCount);
                Location op = loc.clone().add(Math.cos(a) * 1.18, 1.35 + Math.sin(phase * 2 + orb) * 0.22, Math.sin(a) * 1.18);
                world.spawnParticle(Particle.DUST, op, 2, 0.05, 0.05, 0.05, 0, new Particle.DustOptions(colorAt(colors, orb), 1.15f));
                world.spawnParticle(particleAt(accents, orb), op, 1, 0, 0, 0, 0);
            }
        }

        // Stage 5+: Luminous Floating Crown Halo tinted by all merged elements
        if (stage >= 5) {
            for (int i = 0; i < 12; i++) {
                double a = -phase + (2 * Math.PI * i / 12.0);
                Location hp = loc.clone().add(Math.cos(a) * 0.46, 2.26, Math.sin(a) * 0.46);
                world.spawnParticle(Particle.DUST, hp, 1, 0, 0, 0, 0, new Particle.DustOptions(colorAt(colors, i), 0.95f));
            }
        }
    }

    public static void playTrainingGlimpse(ElementalCraft plugin, Player player, List<ElementRegistry.ElementData> elements, int previewStage) {
        World world = player.getWorld();
        world.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 1.35f);
        world.playSound(player.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 0.8f, 1.5f);
        List<Particle> accents = mergedParticles(elements);

        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (!player.isOnline() || tick >= 56) {
                    if (player.isOnline()) {
                        Location c = player.getLocation().add(0, 1.3, 0);
                        world.spawnParticle(Particle.END_ROD, c, 16, 0.9, 0.5, 0.9, 0.06);
                        for (Particle p : accents) {
                            world.spawnParticle(p, c, 8, 0.8, 0.5, 0.8, 0.05);
                        }
                    }
                    cancel();
                    return;
                }
                if (tick < 36 || tick % 4 == 0) {
                    renderMasteryManifestation(player, elements, previewStage, tick * 0.25);
                }
                tick += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    // =========================================================================
    // 5. MERGED-ELEMENT WALKING, SPRINTING, JUMPING & EFFECT ANIMATIONS
    // =========================================================================
    public static void playMovementAndEffectVfx(Player player, List<ElementRegistry.ElementData> elements, boolean isFullPower, boolean sprinting, double speedDelta, int stepCount) {
        World world = player.getWorld();
        Location loc = player.getLocation();
        List<Color> colors = mergedColors(elements);
        List<Particle> accents = mergedParticles(elements);
        List<ElementRegistry.RealTrait> traits = mergedTraits(elements);

        // Cycle through ALL merged element colors & accent particles with every stride!
        Color strideColor = colorAt(colors, stepCount);
        Color secondColor = colorAt(colors, stepCount + 1);
        Particle strideAccent = particleAt(accents, stepCount);
        float dustScale = isFullPower ? (sprinting ? 1.28f : 0.98f) : 0.82f;
        Particle.DustOptions dust = new Particle.DustOptions(strideColor, dustScale);
        Particle.DustOptions dust2 = new Particle.DustOptions(secondColor, dustScale * 0.9f);

        double yawRad = Math.toRadians(loc.getYaw());
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        double rightX = Math.cos(yawRad);
        double rightZ = Math.sin(yawRad);

        // A. Alternating elemental footsteps reflecting the player's merged elements
        double footSide = (stepCount % 2 == 0) ? 0.22 : -0.22;
        Location footLoc = loc.clone().add(rightX * footSide - fwdX * 0.2, 0.08, rightZ * footSide - fwdZ * 0.2);
        world.spawnParticle(Particle.DUST, footLoc, sprinting ? 4 : 2, 0.08, 0.02, 0.08, 0.01, dust);
        if (sprinting || stepCount % 2 == 0) {
            world.spawnParticle(strideAccent, footLoc, 1, 0.06, 0.04, 0.06, 0.01);
        }

        // B. Trait-specific walking signatures for every merged trait!
        if (isFullPower) {
            for (ElementRegistry.RealTrait tr : traits) {
                switch (tr) {
                    case FLAMMABLE_GAS, ALKALI_BLAST -> {
                        if (stepCount % 2 == 0) world.spawnParticle(Particle.FLAME, footLoc.clone().add(0, 0.05, 0), 1, 0.06, 0.02, 0.06, 0.01);
                    }
                    case CRYO_FREEZE -> {
                        if (stepCount % 2 == 0) world.spawnParticle(Particle.SNOWFLAKE, footLoc.clone().add(0, 0.12, 0), 2, 0.12, 0.04, 0.12, 0.01);
                    }
                    case CONDUCTIVE_LIGHTNING -> {
                        if (sprinting || stepCount % 2 == 0) world.spawnParticle(Particle.ELECTRIC_SPARK, loc.clone().add(rightX * footSide, 0.75, rightZ * footSide), 2, 0.15, 0.2, 0.15, 0.03);
                    }
                    case LIFE_OXYGEN -> {
                        if (stepCount % 3 == 0) world.spawnParticle(Particle.CHERRY_LEAVES, loc.clone().add(0, 0.7, 0), 1, 0.35, 0.25, 0.35, 0.01);
                    }
                    case MAGNETIC_PULL, UNSTABLE_SUPERHEAVY -> {
                        if (stepCount % 2 == 0) world.spawnParticle(Particle.PORTAL, loc.clone().add(0, 0.85, 0), 2, 0.25, 0.25, 0.25, 0.05);
                    }
                    case CORROSIVE_ACID, LIQUID_METAL_TOXIN, RADIOACTIVE_DECAY -> {
                        if (stepCount % 2 == 0) world.spawnParticle(Particle.WITCH, footLoc.clone().add(0, 0.18, 0), 1, 0.1, 0.05, 0.1, 0.01);
                    }
                    default -> {}
                }
            }
        }

        // C. Speed Effect / Sprinting Wind-Slipstream Ribbons tinted by left/right merged elements!
        boolean hasSpeed = player.hasPotionEffect(PotionEffectType.SPEED);
        if (hasSpeed || sprinting) {
            for (int sIdx = 0; sIdx < 2; sIdx++) {
                int side = (sIdx == 0) ? -1 : 1;
                Location shoulderTrail = loc.clone().add(
                    rightX * (side * 0.55) - fwdX * 0.55,
                    0.95 + (Math.random() * 0.35),
                    rightZ * (side * 0.55) - fwdZ * 0.55
                );
                world.spawnParticle(Particle.DUST, shoulderTrail, 2, 0.05, 0.05, 0.05, 0.0, sIdx == 0 ? dust : dust2);
                if (hasSpeed && (sprinting || speedDelta > 0.18)) {
                    world.spawnParticle(Particle.CLOUD, loc.clone().add(rightX * (side * 0.35) - fwdX * 0.45, 0.2, rightZ * (side * 0.35) - fwdZ * 0.45), 1, 0.02, 0.02, 0.02, 0.01);
                    if (stepCount % 2 == 0) {
                        world.spawnParticle(particleAt(accents, sIdx), shoulderTrail, 1, 0.03, 0.03, 0.03, 0.01);
                    }
                }
            }
        }

        // D. Active Potion Effect Animations while walking/moving
        if (player.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE) && stepCount % 2 == 0) {
            world.spawnParticle(Particle.FLAME, loc.clone().add(rightX * footSide, 0.45, rightZ * footSide), 1, 0.12, 0.1, 0.12, 0.01);
        }
        if (player.hasPotionEffect(PotionEffectType.REGENERATION) && stepCount % 3 == 0) {
            world.spawnParticle(Particle.HAPPY_VILLAGER, loc.clone().add(0, 1.0, 0), 1, 0.35, 0.45, 0.35, 0.0);
        }
        if ((player.hasPotionEffect(PotionEffectType.RESISTANCE) || player.hasPotionEffect(PotionEffectType.ABSORPTION)) && stepCount % 3 == 0) {
            double a = stepCount * 0.9;
            world.spawnParticle(Particle.ENCHANTED_HIT, loc.clone().add(Math.cos(a) * 0.65, 1.05, Math.sin(a) * 0.65), 1, 0, 0, 0, 0);
        }
        if (player.hasPotionEffect(PotionEffectType.STRENGTH) && stepCount % 2 == 0) {
            world.spawnParticle(Particle.CRIT, loc.clone().add(rightX * 0.45 + fwdX * 0.25, 1.05, rightZ * 0.45 + fwdZ * 0.25), 1, 0.08, 0.08, 0.08, 0.02);
        }
        if ((player.hasPotionEffect(PotionEffectType.SLOW_FALLING) || player.hasPotionEffect(PotionEffectType.LEVITATION)) && !player.isOnGround()) {
            for (int i = 0; i < 6; i++) {
                double a = (2 * Math.PI * i / 6.0) + stepCount * 0.3;
                world.spawnParticle(Particle.CLOUD, loc.clone().add(Math.cos(a) * 0.5, 0.05, Math.sin(a) * 0.5), 1, 0, 0, 0, 0);
            }
        }
        if (player.hasPotionEffect(PotionEffectType.WATER_BREATHING) && player.isInWater()) {
            world.spawnParticle(Particle.SPLASH, loc.clone().add(0, 1.0, 0), 3, 0.35, 0.35, 0.35, 0.02);
        }
    }

    public static void playJumpOrLandRing(Player player, List<ElementRegistry.ElementData> elements, boolean isJump) {
        World world = player.getWorld();
        Location base = player.getLocation().clone().add(0, 0.12, 0);
        List<Color> colors = mergedColors(elements);
        List<Particle> accents = mergedParticles(elements);
        double r = isJump ? 0.85 : 1.18;
        int count = isJump ? 14 : 18;
        for (int i = 0; i < count; i++) {
            double a = (2 * Math.PI * i) / count;
            Location pt = base.clone().add(Math.cos(a) * r, isJump ? 0.1 : 0.02, Math.sin(a) * r);
            world.spawnParticle(Particle.DUST, pt, 1, 0, 0, 0, 0, new Particle.DustOptions(colorAt(colors, i), isJump ? 1.2f : 1.35f));
            if (i % 3 == 0) {
                world.spawnParticle(particleAt(accents, i / 3), pt, 1, 0.02, 0.02, 0.02, 0.02);
            }
        }
    }


    // =========================================================================
    // 6. ALL 12 SUPERCHARGED ANIMATED COMBAT-STYLE CHOREOGRAPHIES (MULTI-ELEMENT!)
    // =========================================================================
    public static void playStyleParticles(ElementalCraft plugin, Player player, FormArchitectMinion.CombatStyle style,
                                          List<ElementRegistry.ElementData> elements, int formTier) {
        List<Color> colors = mergedColors(elements);
        List<Particle> accents = mergedParticles(elements);

        switch (style) {
            case SCISSOR_CLEAVE -> styleScissorCleave(plugin, player, colors, accents, formTier);
            case SAW_WHEEL_LUNGE -> styleSawWheelLunge(plugin, player, colors, accents, formTier);
            case SERPENT_CONVERGENCE -> styleSerpentConvergence(plugin, player, colors, accents, formTier);
            case TIDAL_TRIPLE_WAVE -> styleTidalTripleWave(plugin, player, colors, accents, formTier);
            case CELESTIAL_RAIN_BARRAGE -> styleCelestialRain(plugin, player, colors, accents, formTier);
            case CYCLONE_SINGULARITY -> styleCycloneSingularity(plugin, player, colors, accents, formTier);
            case PIERCING_RAIL_LANCE -> stylePiercingRailLance(plugin, player, colors, accents, formTier);
            case SKYFALL_METEOR_BASIN -> styleSkyfallMeteorBasin(plugin, player, colors, accents, formTier);
            case PHANTOM_BLITZ_CHAIN -> stylePhantomBlitz(plugin, player, colors, accents, formTier);
            case ETERNAL_DRAGON_FLUX -> styleEternalDragon(plugin, player, colors, accents, formTier);
            case ZERO_POINT_DOMAIN -> styleZeroPointDomain(plugin, player, colors, accents, formTier);
            case ZENITH_SUPERNOVA -> styleZenithSupernova(plugin, player, colors, accents, formTier);
        }
    }

    public static void playSynergyBurst(Location center, List<ElementRegistry.ElementData> elements) {
        World w = center.getWorld();
        if (w == null) return;
        List<Color> colors = mergedColors(elements);
        List<Particle> accents = mergedParticles(elements);
        for (int i = 0; i < 18; i++) {
            double a = (2 * Math.PI * i) / 18.0;
            Location pt = center.clone().add(Math.cos(a) * 1.4, (Math.random() - 0.5) * 0.9, Math.sin(a) * 1.4);
            w.spawnParticle(Particle.DUST, pt, 1, 0.04, 0.04, 0.04, 0, new Particle.DustOptions(colorAt(colors, i), 1.65f));
            if (i % 3 == 0) w.spawnParticle(particleAt(accents, i), pt, 1, 0.06, 0.06, 0.06, 0.03);
        }
        w.spawnParticle(Particle.FIREWORK, center, 10, 0.4, 0.4, 0.4, 0.12);
    }

    public static void playLightningArc(Location from, Location to, List<ElementRegistry.ElementData> elements) {
        World w = from.getWorld();
        if (w == null || !w.equals(to.getWorld())) return;
        List<Color> colors = mergedColors(elements);
        Vector diff = to.toVector().subtract(from.toVector());
        for (int i = 0; i <= 12; i++) {
            double f = i / 12.0;
            Location pt = from.clone().add(diff.clone().multiply(f))
                .add((Math.random() - 0.5) * 0.25, (Math.random() - 0.5) * 0.25, (Math.random() - 0.5) * 0.25);
            w.spawnParticle(Particle.ELECTRIC_SPARK, pt, 2, 0.03, 0.03, 0.03, 0.01);
            w.spawnParticle(Particle.DUST, pt, 1, 0, 0, 0, 0, new Particle.DustOptions(colorAt(colors, i), 1.4f));
        }
    }

    private static Vector rightVec(Vector dir) {
        Vector r = dir.clone().crossProduct(new Vector(0, 1, 0));
        if (r.lengthSquared() < 0.001) return new Vector(1, 0, 0);
        return r.normalize();
    }

    private static Vector flatDir(Location eye) {
        Vector d = eye.getDirection().setY(0);
        if (d.lengthSquared() < 0.001) return new Vector(1, 0, 0);
        return d.normalize();
    }

    // 1. Twin Scissor Horizon Cleave + Shockwave Rings
    private static void styleScissorCleave(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location origin = p.getEyeLocation().clone().add(0, -0.2, 0);
        Vector dir = origin.getDirection().normalize();
        Vector right = rightVec(dir);
        Vector up = right.clone().crossProduct(dir).normalize();

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 12) { cancel(); return; }
                double dist = 1.6 + t * 1.25;
                double arcWidth = 2.4 + t * 0.30;
                for (int slash = -1; slash <= 1; slash += 2) {
                    for (int i = -11; i <= 11; i++) {
                        double frac = i / 11.0;
                        double fwdCurve = Math.cos(frac * Math.PI * 0.5) * 1.6;
                        Location pt = origin.clone()
                            .add(dir.clone().multiply(dist + fwdCurve))
                            .add(right.clone().multiply(frac * arcWidth))
                            .add(up.clone().multiply(slash * frac * (0.9 + t * 0.08)));
                        w.spawnParticle(Particle.DUST, pt, 2, 0.04, 0.04, 0.04, 0, new Particle.DustOptions(colorAt(colors, i + (slash > 0 ? 1 : 0)), 1.85f));
                        if (i % 4 == 0) w.spawnParticle(particleAt(accents, i), pt, 1, 0.04, 0.04, 0.04, 0.02);
                    }
                }
                if (t == 2 || t == 6) {
                    Location sw = origin.clone().add(dir.clone().multiply(dist));
                    w.spawnParticle(Particle.SWEEP_ATTACK, sw, 4, 0.9, 0.25, 0.9, 0);
                    w.spawnParticle(Particle.END_ROD, sw, 10, 0.6, 0.4, 0.6, 0.08);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 2. Crimson Vortex Saw-Wheel + Landing Nova
    private static void styleSawWheelLunge(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location origin = p.getLocation().clone().add(0, 1.3, 0);
        Vector finalDir = flatDir(p.getEyeLocation());
        Vector right = rightVec(finalDir);

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 15) { cancel(); return; }
                Location center = origin.clone().add(finalDir.clone().multiply(1.6 + t * 1.05));
                double radius = 2.1;
                for (int i = 0; i < 28; i++) {
                    double a = (2 * Math.PI * i / 28.0) + t * 0.78;
                    Location pt = center.clone()
                        .add(finalDir.clone().multiply(Math.cos(a) * radius))
                        .add(0, Math.sin(a) * radius, 0);
                    w.spawnParticle(Particle.DUST, pt, 1, 0.03, 0.03, 0.03, 0, new Particle.DustOptions(colorAt(colors, i), 1.8f));
                    if (i % 4 == 0) w.spawnParticle(particleAt(accents, i), pt, 1, 0.05, 0.05, 0.05, 0.03);
                }
                // Twin side corkscrew ribbons
                for (int s = -1; s <= 1; s += 2) {
                    Location rib = center.clone().add(right.clone().multiply(s * 1.35)).add(0, Math.sin(t * 0.8 + s) * 0.9, 0);
                    w.spawnParticle(Particle.END_ROD, rib, 2, 0.05, 0.05, 0.05, 0.02);
                }
                if (t == 11) {
                    w.spawnParticle(Particle.EXPLOSION_EMITTER, center, 1);
                    w.spawnParticle(Particle.FIREWORK, center, 28, 1.4, 0.9, 1.4, 0.16);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 3. Twin/Triple Sovereign Serpent Convergence + Detonation
    private static void styleSerpentConvergence(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location origin = p.getEyeLocation().clone().add(0, -0.2, 0);
        Vector dir = origin.getDirection().normalize();
        Vector right = rightVec(dir);
        Vector up = right.clone().crossProduct(dir).normalize();
        int strands = Math.max(2, Math.min(3, colors.size()));

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 18) { cancel(); return; }
                for (int s = 0; s < 3; s++) {
                    double dist = 0.8 + (t * 3 + s) * 0.38;
                    double ang = dist * 0.85;
                    double amp = Math.max(0.25, 1.75 - (t / 18.0) * 1.1);
                    for (int st = 0; st < strands; st++) {
                        double phaseOff = (2 * Math.PI * st) / strands;
                        Location pt = origin.clone()
                            .add(dir.clone().multiply(dist))
                            .add(right.clone().multiply(Math.sin(ang + phaseOff) * amp))
                            .add(up.clone().multiply(Math.cos(ang + phaseOff) * (amp * 0.55)));
                        w.spawnParticle(Particle.DUST, pt, 2, 0.06, 0.06, 0.06, 0, new Particle.DustOptions(colorAt(colors, st), 1.85f));
                        if (s == 0) w.spawnParticle(particleAt(accents, st), pt, 2, 0.05, 0.05, 0.05, 0.02);
                    }
                }
                if (t == 11) {
                    Location conv = origin.clone().add(dir.clone().multiply(11.0));
                    w.spawnParticle(Particle.SONIC_BOOM, conv, 1);
                    w.spawnParticle(Particle.END_ROD, conv, 35, 1.5, 1.5, 1.5, 0.16);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 4. Striking Triple Tidal Tsunami
    private static void styleTidalTripleWave(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location origin = p.getLocation().clone().add(0, 0.4, 0);
        Vector finalDir = flatDir(p.getEyeLocation());
        Vector right = rightVec(finalDir);

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 16) { cancel(); return; }
                double dist = 1.5 + t * 1.05;
                for (int wave = -1; wave <= 1; wave++) {
                    double wDist = dist - Math.abs(wave) * 1.1;
                    if (wDist < 0.5) continue;
                    Color wc = colorAt(colors, wave + 1);
                    Particle wa = particleAt(accents, wave + 1);
                    for (int h = 0; h <= 7; h++) {
                        double hf = h / 7.0;
                        double crestFwd = Math.sin(hf * Math.PI) * 1.25;
                        Location pt = origin.clone()
                            .add(finalDir.clone().multiply(wDist + crestFwd))
                            .add(right.clone().multiply(wave * 1.65))
                            .add(0, hf * 3.1, 0);
                        w.spawnParticle(Particle.DUST, pt, 2, 0.08, 0.08, 0.08, 0, new Particle.DustOptions(wc, 1.9f));
                        if (h == 7) w.spawnParticle(wa, pt, 3, 0.22, 0.12, 0.22, 0.05);
                    }
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 5. Celestial Canopy Rain Barrage
    private static void styleCelestialRain(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location center = p.getLocation().clone().add(flatDir(p.getEyeLocation()).multiply(6.5));

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 24) { cancel(); return; }
                for (int i = 0; i < 24; i++) {
                    double a = (2 * Math.PI * i / 24.0) + t * 0.16;
                    Location top = center.clone().add(Math.cos(a) * 5.2, 7.2, Math.sin(a) * 5.2);
                    w.spawnParticle(Particle.DUST, top, 1, 0, 0, 0, 0, new Particle.DustOptions(colorAt(colors, i), 1.65f));
                }
                for (int drop = 0; drop < 12; drop++) {
                    double r = Math.random() * 5.2;
                    double a = Math.random() * Math.PI * 2;
                    double y = 7.2 - ((t * 0.65 + drop * 0.7) % 7.2);
                    Location dp = center.clone().add(Math.cos(a) * r, y, Math.sin(a) * r);
                    w.spawnParticle(Particle.DUST, dp, 2, 0.04, 0.22, 0.04, 0, new Particle.DustOptions(colorAt(colors, drop), 1.7f));
                    if (drop % 2 == 0) w.spawnParticle(particleAt(accents, drop), dp, 1, 0, 0, 0, 0.02);
                    if (y < 0.8) w.spawnParticle(Particle.END_ROD, center.clone().add(Math.cos(a) * r, 0.3, Math.sin(a) * r), 2, 0.15, 0.1, 0.15, 0.03);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 6. Towering Whirlpool Cyclone Singularity
    private static void styleCycloneSingularity(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location center = p.getLocation().clone();
        int arms = Math.max(4, Math.min(6, colors.size() + 2));

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 24) { cancel(); return; }
                for (int arm = 0; arm < arms; arm++) {
                    Color ac = colorAt(colors, arm);
                    Particle ap = particleAt(accents, arm);
                    for (int h = 0; h < 16; h++) {
                        double hf = h / 15.0;
                        double r = 1.3 + hf * 5.2;
                        double a = (arm * 2 * Math.PI / arms) + (hf * 8.0) + (t * 0.5);
                        Location pt = center.clone().add(Math.cos(a) * r, hf * 7.8, Math.sin(a) * r);
                        w.spawnParticle(Particle.DUST, pt, 1, 0.05, 0.05, 0.05, 0, new Particle.DustOptions(ac, 1.85f));
                        if (h % 3 == 0) w.spawnParticle(ap, pt, 1, 0.06, 0.06, 0.06, 0.03);
                    }
                }
                if (t == 22) {
                    w.spawnParticle(Particle.EXPLOSION_EMITTER, center.clone().add(0, 1.0, 0), 2, 1.2, 0.6, 1.2, 0);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 7. Hyper-Velocity Piercing Railgun Lance + 4 Expanding Sonic Rings
    private static void stylePiercingRailLance(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location origin = p.getEyeLocation().clone();
        Vector dir = origin.getDirection().normalize();
        Vector right = rightVec(dir);
        Vector up = right.clone().crossProduct(dir).normalize();

        for (int step = 1; step <= 48; step++) {
            Location pt = origin.clone().add(dir.clone().multiply(step * 0.5));
            w.spawnParticle(Particle.END_ROD, pt, 2, 0.03, 0.03, 0.03, 0);
            w.spawnParticle(Particle.DUST, pt, 3, 0.05, 0.05, 0.05, 0, new Particle.DustOptions(colorAt(colors, step), 1.9f));
            if (step % 12 == 0) w.spawnParticle(Particle.SONIC_BOOM, pt, 1);
        }

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 16) { cancel(); return; }
                double radius = 0.5 + t * 0.28;
                for (int ringIdx = 1; ringIdx <= 4; ringIdx++) {
                    Location rc = origin.clone().add(dir.clone().multiply(ringIdx * 5.2));
                    Color rcCol = colorAt(colors, ringIdx - 1);
                    for (int i = 0; i < 22; i++) {
                        double a = 2 * Math.PI * i / 22.0;
                        Location pt = rc.clone()
                            .add(right.clone().multiply(Math.cos(a) * radius))
                            .add(up.clone().multiply(Math.sin(a) * radius));
                        w.spawnParticle(Particle.DUST, pt, 1, 0, 0, 0, 0, new Particle.DustOptions(rcCol, 1.65f));
                    }
                }
                if (t == 3) {
                    Location hit = origin.clone().add(dir.clone().multiply(16));
                    for (Particle ap : accents) w.spawnParticle(ap, hit, 18, 1.0, 1.0, 1.0, 0.12);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 8. Skyfall Meteor Basin — Overhead Sigil + Pillar Slam + Triple Expanding Ground Shockwaves
    private static void styleSkyfallMeteorBasin(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location startCenter = p.getLocation().clone();

        new BukkitRunnable() {
            int t = 0;
            Location impact = startCenter.clone();
            @Override public void run() {
                if (t >= 24) { cancel(); return; }
                if (t < 9) {
                    if (p.isOnline()) impact = p.getLocation().clone();
                    double yTop = (t < 4) ? (t + 1) * 2.5 : (9 - t) * 2.4;
                    for (int i = 0; i < 20; i++) {
                        double a = 2 * Math.PI * i / 20.0 + t * 0.25;
                        Location pt = impact.clone().add(Math.cos(a) * 1.9, yTop, Math.sin(a) * 1.9);
                        w.spawnParticle(Particle.DUST, pt, 2, 0.08, 0.35, 0.08, 0, new Particle.DustOptions(colorAt(colors, i), 2.0f));
                        if (i % 3 == 0) w.spawnParticle(particleAt(accents, i), pt, 2, 0.12, 0.2, 0.12, 0.05);
                    }
                } else {
                    if (t == 9) {
                        if (p.isOnline()) impact = p.getLocation().clone();
                        w.spawnParticle(Particle.EXPLOSION_EMITTER, impact.clone().add(0, 0.6, 0), 3, 1.2, 0.5, 1.2, 0);
                        w.spawnParticle(Particle.SONIC_BOOM, impact.clone().add(0, 1.0, 0), 1);
                    }
                    double rad = (t - 8) * 0.92;
                    for (int ring = 0; ring < 2; ring++) {
                        double r2 = Math.max(0.5, rad - ring * 2.2);
                        for (int i = 0; i < 36; i++) {
                            double a = 2 * Math.PI * i / 36.0;
                            Location pt = impact.clone().add(Math.cos(a) * r2, 0.35 + ring * 0.65, Math.sin(a) * r2);
                            w.spawnParticle(Particle.DUST, pt, 2, 0.06, 0.12, 0.06, 0, new Particle.DustOptions(colorAt(colors, i + ring), 1.9f));
                            if (i % 4 == 0) w.spawnParticle(particleAt(accents, i), pt, 1, 0.1, 0.2, 0.1, 0.04);
                        }
                    }
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 9. Phantom Zigzag Blitz Chain
    private static void stylePhantomBlitz(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location origin = p.getLocation().clone().add(0, 1.0, 0);
        Vector finalDir = flatDir(p.getEyeLocation());
        Vector right = rightVec(finalDir);

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 20) { cancel(); return; }
                int seg = t / 3;
                double sideSign = (seg % 2 == 0) ? 1.0 : -1.0;
                Location node = origin.clone()
                    .add(finalDir.clone().multiply(2.0 + t * 0.95))
                    .add(right.clone().multiply(sideSign * 2.6));
                w.spawnParticle(Particle.DUST, node, 14, 0.4, 0.4, 0.4, 0.02, new Particle.DustOptions(colorAt(colors, seg), 1.95f));
                w.spawnParticle(particleAt(accents, seg), node, 6, 0.28, 0.28, 0.28, 0.05);
                if (t % 3 == 0) {
                    w.spawnParticle(Particle.SWEEP_ATTACK, node, 3, 0.6, 0.2, 0.6, 0);
                    Color ringCol = colorAt(colors, seg + 1);
                    for (int i = 0; i < 18; i++) {
                        double a = 2 * Math.PI * i / 18.0;
                        w.spawnParticle(Particle.DUST, node.clone().add(Math.cos(a) * 1.8, -0.4, Math.sin(a) * 1.8), 1, 0, 0, 0, 0, new Particle.DustOptions(ringCol, 1.65f));
                    }
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 10. Colossal 22-Segment Coiling 3D Eternal Elemental Dragon
    private static void styleEternalDragon(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location origin = p.getEyeLocation().clone();
        Vector dir = origin.getDirection().normalize();
        Vector right = rightVec(dir);
        Vector up = right.clone().crossProduct(dir).normalize();

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 30) { cancel(); return; }
                for (int seg = 0; seg < 16; seg++) {
                    double dist = 1.6 + (t * 0.95) - (seg * 0.65);
                    if (dist < 0.4) continue;
                    double coilAng = dist * 0.62 - t * 0.28;
                    double rad = 1.95;
                    Location center = origin.clone()
                        .add(dir.clone().multiply(dist))
                        .add(right.clone().multiply(Math.cos(coilAng) * rad))
                        .add(up.clone().multiply(Math.sin(coilAng) * rad));

                    if (seg == 0) {
                        // Glowing Dragon Head + Twin Horns
                        w.spawnParticle(Particle.END_ROD, center, 10, 0.35, 0.35, 0.35, 0.04);
                        w.spawnParticle(particleAt(accents, 0), center, 8, 0.28, 0.28, 0.28, 0.05);
                        w.spawnParticle(Particle.DUST, center, 14, 0.35, 0.35, 0.35, 0, new Particle.DustOptions(colorAt(colors, 0), 2.25f));
                        for (int h = -1; h <= 1; h += 2) {
                            Location horn = center.clone().add(right.clone().multiply(h * 0.9)).add(up.clone().multiply(0.85));
                            w.spawnParticle(Particle.DUST, horn, 4, 0.06, 0.06, 0.06, 0, new Particle.DustOptions(Color.fromRGB(255, 240, 140), 1.9f));
                        }
                    } else {
                        w.spawnParticle(Particle.DUST, center, 5, 0.22, 0.22, 0.22, 0, new Particle.DustOptions(colorAt(colors, seg), 2.0f));
                        if (seg % 2 == 0) w.spawnParticle(particleAt(accents, seg), center, 3, 0.16, 0.16, 0.16, 0.03);
                    }
                }
                if (t == 28) {
                    Location fin = origin.clone().add(dir.clone().multiply(22.0));
                    w.spawnParticle(Particle.EXPLOSION_EMITTER, fin, 2, 1.2, 1.2, 1.2, 0);
                    w.spawnParticle(Particle.SONIC_BOOM, fin, 1);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 11. Zero-Point Sacred Rune Domain Expansion
    private static void styleZeroPointDomain(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location center = p.getLocation().clone().add(0, 0.15, 0);

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 34) { cancel(); return; }
                double radius = Math.min(11.0, 2.0 + t * 0.85);
                for (int i = 0; i < 48; i++) {
                    double a = (2 * Math.PI * i / 48.0) + t * 0.045;
                    w.spawnParticle(Particle.DUST, center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), 1, 0, 0, 0, 0,
                        new Particle.DustOptions(colorAt(colors, i), 1.75f));
                    if (i % 2 == 0) {
                        w.spawnParticle(Particle.DUST, center.clone().add(Math.cos(-a) * (radius * 0.58), 0.08, Math.sin(-a) * (radius * 0.58)), 1, 0, 0, 0, 0,
                            new Particle.DustOptions(colorAt(colors, i + 1), 1.45f));
                    }
                }
                // 6 glowing perimeter rune pillars
                for (int pIdx = 0; pIdx < 6; pIdx++) {
                    double pa = (2 * Math.PI * pIdx / 6.0) + t * 0.03;
                    double py = (t % 10) * 0.55;
                    Location pil = center.clone().add(Math.cos(pa) * radius, py, Math.sin(pa) * radius);
                    w.spawnParticle(particleAt(accents, pIdx), pil, 2, 0.08, 0.25, 0.08, 0.01);
                }
                for (int m = 0; m < 8; m++) {
                    double mr = Math.random() * radius;
                    double ma = Math.random() * Math.PI * 2;
                    w.spawnParticle(Particle.END_ROD, center.clone().add(Math.cos(ma) * mr, 0.6 + Math.random() * 3.0, Math.sin(ma) * mr), 1, 0, 0, 0, 0);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 12. Sovereign Orbital Zenith Supernova
    private static void styleZenithSupernova(ElementalCraft plugin, Player p, List<Color> colors, List<Particle> accents, int tier) {
        World w = p.getWorld();
        Location center = p.getLocation().clone().add(0, 1.2, 0);
        Particle.DustOptions d1 = new Particle.DustOptions(colorAt(colors, 0), 2.15f);
        Particle.DustOptions d2 = new Particle.DustOptions(colorAt(colors, 1), 2.0f);
        Particle.DustOptions d3 = new Particle.DustOptions(colors.size() >= 3 ? colorAt(colors, 2) : Color.fromRGB(255, 225, 95), 1.9f);

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 38) { cancel(); return; }
                double rad = 2.2 + Math.min(10.0, t * 0.48);
                for (int i = 0; i < 36; i++) {
                    double a = (2 * Math.PI * i / 36.0) + t * 0.22;
                    w.spawnParticle(Particle.DUST, center.clone().add(Math.cos(a) * rad, 0, Math.sin(a) * rad), 1, 0, 0, 0, 0, d1);
                    w.spawnParticle(Particle.DUST, center.clone().add(Math.cos(a) * (rad * 0.82), Math.sin(a) * (rad * 0.58), Math.sin(a) * (rad * 0.62)), 1, 0, 0, 0, 0, d2);
                    w.spawnParticle(Particle.DUST, center.clone().add(Math.sin(a) * (rad * 0.62), Math.cos(a) * (rad * 0.58), Math.cos(a) * (rad * 0.82)), 1, 0, 0, 0, 0, d3);
                }
                for (int side = 0; side < 4; side++) {
                    double pa = t * 0.30 + (side * Math.PI / 2.0);
                    Location pil = center.clone().add(Math.cos(pa) * 4.5, (t % 12) * 0.85, Math.sin(pa) * 4.5);
                    w.spawnParticle(particleAt(accents, side), pil, 4, 0.2, 0.3, 0.2, 0.03);
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, pil, 2, 0.2, 0.3, 0.2, 0.03);
                }
                if (t == 12 || t == 24) {
                    w.spawnParticle(Particle.SONIC_BOOM, center.clone().add(0, 1.2, 0), 1);
                    w.strikeLightningEffect(center.clone().add(Math.cos(t) * 6.0, 0, Math.sin(t) * 6.0));
                }
                if (t == 37) {
                    w.spawnParticle(Particle.EXPLOSION_EMITTER, center, 4, 2.2, 1.2, 2.2, 0);
                    w.spawnParticle(Particle.END_ROD, center, 95, 3.5, 2.8, 3.5, 0.28);
                    w.spawnParticle(Particle.FIREWORK, center, 60, 3.0, 2.0, 3.0, 0.22);
                    for (Particle ap : accents) {
                        w.spawnParticle(ap, center, 28, 2.8, 2.2, 2.8, 0.16);
                    }
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // =========================================================================
    // 7. MEDITATION STATION LOTUS ANIMATION
    // =========================================================================
    public static void playMeditationVfx(ElementalCraft plugin, Player player, List<ElementRegistry.ElementData> elements) {
        World w = player.getWorld();
        List<Color> colors = mergedColors(elements);
        List<Particle> accents = mergedParticles(elements);
        w.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.1f, 1.2f);
        w.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 0.9f, 1.4f);

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!player.isOnline() || t >= 30) { cancel(); return; }
                Location base = player.getLocation().clone();
                double y = 0.2 + (t / 30.0) * 2.0;
                for (int i = 0; i < 16; i++) {
                    double a = (2 * Math.PI * i / 16.0) + t * 0.14;
                    double r = 1.35 + Math.sin(t * 0.25) * 0.25;
                    Location pt = base.clone().add(Math.cos(a) * r, y, Math.sin(a) * r);
                    w.spawnParticle(Particle.DUST, pt, 1, 0, 0, 0, 0, new Particle.DustOptions(colorAt(colors, i), 1.3f));
                    if (i % 4 == 0) w.spawnParticle(particleAt(accents, i), pt, 1, 0.04, 0.04, 0.04, 0.01);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // =========================================================================
    // 8. APEX AWAKENING CATACLYSM VFX
    // =========================================================================
    public static void playApexAwakeningVfx(ElementalCraft plugin, Player player, List<ElementRegistry.ElementData> elements) {
        World w = player.getWorld();
        Location origin = player.getLocation().clone().add(0, 1.2, 0);
        List<Color> colors = mergedColors(elements);
        List<Particle> accents = mergedParticles(elements);

        w.playSound(origin, Sound.ENTITY_WITHER_SPAWN, 1.3f, 0.85f);
        w.playSound(origin, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.4f, 1.15f);

        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= 44) { cancel(); return; }
                Location center = player.isOnline() ? player.getLocation().clone().add(0, 1.2, 0) : origin;
                double rad = 1.5 + t * 0.34;

                for (int i = 0; i < 42; i++) {
                    double a = (2 * Math.PI * i / 42.0) + t * 0.22;
                    w.spawnParticle(Particle.DUST, center.clone().add(Math.cos(a) * rad, 0, Math.sin(a) * rad), 1, 0, 0, 0, 0,
                        new Particle.DustOptions(colorAt(colors, i), 2.25f));
                    w.spawnParticle(Particle.DUST, center.clone().add(Math.cos(a) * rad, Math.sin(a) * rad * 0.65, Math.sin(a) * rad * 0.4), 1, 0, 0, 0, 0,
                        new Particle.DustOptions(Color.fromRGB(255, 240, 140), 2.05f));
                    if (i % 5 == 0) {
                        w.spawnParticle(particleAt(accents, i), center.clone().add(Math.cos(a) * rad, 0.5, Math.sin(a) * rad), 2, 0.2, 0.2, 0.2, 0.06);
                    }
                }

                if (t % 8 == 0 && t > 0) {
                    double la = t * 0.7;
                    w.strikeLightningEffect(center.clone().add(Math.cos(la) * 6.5, 0, Math.sin(la) * 6.5));
                    w.strikeLightningEffect(center.clone().add(-Math.cos(la) * 6.5, 0, -Math.sin(la) * 6.5));
                    w.spawnParticle(Particle.SONIC_BOOM, center.clone().add(0, 1.5, 0), 1);
                }

                if (t == 43) {
                    w.spawnParticle(Particle.EXPLOSION_EMITTER, center, 4, 2.5, 1.5, 2.5, 0);
                    w.spawnParticle(Particle.END_ROD, center, 130, 4.0, 3.0, 4.0, 0.32);
                    w.spawnParticle(Particle.FIREWORK, center, 80, 3.5, 2.5, 3.5, 0.25);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
