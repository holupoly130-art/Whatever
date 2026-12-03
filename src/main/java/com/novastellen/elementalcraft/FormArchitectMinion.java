package com.novastellen.elementalcraft;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Server-Side AI Minion that dynamically architects a unique 12-Form moveset
 * (custom titles, combat styles, flavor lore, and elemental synergy reactions)
 * tailored to the exact elements & imagination prompt forged by a player.
 * Persists blueprints in plugins/ElementalCraft/custom_forms.yml.
 */
public class FormArchitectMinion {

    public enum CombatStyle {
        SCISSOR_CLEAVE("Twin Scissor Cleave", "Dash + criss-cross crescent slash + delayed echo cleave"),
        SAW_WHEEL_LUNGE("Rotational Saw-Wheel", "Acrobatic 360° vertical saw-wheel vault + landing blast"),
        SERPENT_CONVERGENCE("Coiling Serpent Blitz", "Multi-strand 3D serpents pulling foes into a convergence blast"),
        TIDAL_TRIPLE_WAVE("Triple Surge Tsunami", "Three towering elemental waves crashing & launching foes"),
        CELESTIAL_RAIN_BARRAGE("Celestial Canopy Barrage", "Overhead rune canopy raining multi-element strikes"),
        CYCLONE_SINGULARITY("Whirlpool Singularity", "Towering vortex pulling enemies upward then slamming down"),
        PIERCING_RAIL_LANCE("Hyper-Velocity Rail Lance", "24m piercing beam + 4 expanding sonic shock-rings"),
        SKYFALL_METEOR_BASIN("Skyfall Meteor Slam", "Skyward leap + overhead sigil + catastrophic basin shockwave"),
        PHANTOM_BLITZ_CHAIN("Phantom Zigzag Blitz", "Rapid 6-pivot elemental dashes slicing across the battlefield"),
        ETERNAL_DRAGON_FLUX("Eternal Elemental Dragon", "Colossal 22-segment coiling 3D dragon roaring in 3 surging waves"),
        ZERO_POINT_DOMAIN("Zero-Point Rune Domain", "11m mirror rune circle suppressing foes while empowering you"),
        ZENITH_SUPERNOVA("Orbital Zenith Supernova", "3 tilted orbital rings + 6 pillars + sonic booms + supernova");

        private final String display;
        private final String summary;

        CombatStyle(String display, String summary) {
            this.display = display;
            this.summary = summary;
        }

        public String display() { return display; }
        public String summary() { return summary; }
    }

    public enum SynergyReaction {
        NONE("Pure Elemental Resonance", "Amplifies core elemental intensity on every Form strike."),
        THERMAL_SHATTER("Thermal Shatter (Heat × Cryo)", "Superheated cryo-fracture triggers an explosive true-damage shockwave!"),
        SUPERCONDUCT_CHAIN("Superconduct Chain (Arc × Cryo/Fluid)", "Arcs chaining lightning bolts to nearby enemies within 7 blocks!"),
        VOLATILE_MELTDOWN("Volatile Meltdown (Acid/Isotope × Flame)", "Ignites corrosive plasma clouds that inflict Wither & Melting Burns!"),
        SINGULARITY_CRUSH("Singularity Crush (Gravity/Metal × Crystal)", "Implodes targets inward before shattering them with titanic knockback!"),
        PRISMATIC_OVERDRIVE("Prismatic Overdrive (Photon × Gale/Arc)", "Blinding neon flash surges your Speed & Haste while exposing foes!"),
        TRINITY_CATACLYSM("Trinity Resonance (3+ Merged Traits)", "Triggers layered multi-element resonance bursts on every cast!");

        private final String title;
        private final String desc;

        SynergyReaction(String title, String desc) {
            this.title = title;
            this.desc = desc;
        }

        public String title() { return title; }
        public String desc() { return desc; }
    }

    public record CustomFormSpec(
        int formNumber,
        String customTitle,
        String flavorText,
        CombatStyle style
    ) {}

    public record PowerBlueprint(
        String blueprintKey,
        String powerName,
        String synergyTitle,
        String synergyDesc,
        SynergyReaction synergy,
        boolean generatedByExternalLlm,
        List<CustomFormSpec> forms
    ) {
        public CustomFormSpec form(int formNumber) {
            int idx = Math.max(0, Math.min(forms.size() - 1, formNumber - 1));
            return forms.get(idx);
        }
    }

    private final ElementalCraft plugin;
    private final File file;
    private YamlConfiguration cfg;
    private final Map<String, PowerBlueprint> cache = new ConcurrentHashMap<>();
    private final HttpClient httpClient;

    public FormArchitectMinion(ElementalCraft plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "custom_forms.yml");
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
        reload();
    }

    public void reload() {
        if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
        this.cfg = YamlConfiguration.loadConfiguration(file);
        cache.clear();
    }

    public synchronized void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("AI Minion could not save custom_forms.yml: " + e.getMessage());
        }
    }

    public String blueprintKey(String powerKey, String powerName, String imaginationPrompt) {
        String raw = (powerKey == null ? "default" : powerKey)
            + "|" + (powerName == null ? "" : powerName.trim().toLowerCase(Locale.ROOT))
            + "|" + (imaginationPrompt == null ? "" : imaginationPrompt.trim().toLowerCase(Locale.ROOT));
        return powerKey + "_" + Integer.toHexString(raw.hashCode());
    }

    public PowerBlueprint getOrSynthesize(String powerKey, String powerName, String prompt,
                                          List<ElementRegistry.ElementData> elements) {
        String bpKey = blueprintKey(powerKey, powerName, prompt);
        PowerBlueprint cached = cache.get(bpKey);
        if (cached != null) return cached;

        PowerBlueprint fromDisk = loadFromDisk(bpKey);
        if (fromDisk != null) {
            cache.put(bpKey, fromDisk);
            return fromDisk;
        }

        PowerBlueprint built = synthesizeProcedural(bpKey, powerName, prompt, elements);
        cache.put(bpKey, built);
        saveToDisk(built);
        return built;
    }

    public void deployMinionAsync(Player player, String powerKey, String powerName, String prompt,
                                  List<ElementRegistry.ElementData> elements, boolean forceRegen) {
        String bpKey = blueprintKey(powerKey, powerName, prompt);
        if (forceRegen) {
            cache.remove(bpKey);
            cfg.set("blueprints." + bpKey, null);
        }

        PowerBlueprint local = getOrSynthesize(powerKey, powerName, prompt, elements);
        if (player != null && player.isOnline()) {
            player.sendMessage(ChatColor.LIGHT_PURPLE + "⚙ [AI Minion] " + ChatColor.AQUA
                + "Forged 12 custom Forms for " + ChatColor.GOLD + powerName
                + ChatColor.GRAY + " • Synergy: " + ChatColor.YELLOW + local.synergyTitle());
        }

        boolean llmEnabled = plugin.getConfig().getBoolean("ai-minion.enabled", true)
            && plugin.getConfig().getBoolean("ai-minion.use-external-llm", false);
        String apiKey = plugin.getConfig().getString("ai-minion.api-key", "");
        if (!llmEnabled || apiKey == null || apiKey.isBlank()) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            PowerBlueprint upgraded = tryExternalLlmSynthesis(bpKey, powerName, prompt, elements, local);
            if (upgraded != null) {
                cache.put(bpKey, upgraded);
                saveToDisk(upgraded);
                if (player != null) {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (player.isOnline()) {
                            player.sendMessage(ChatColor.LIGHT_PURPLE + "✦ [AI Minion] " + ChatColor.GREEN
                                + "Upgraded your 12 custom Forms for " + ChatColor.GOLD + powerName
                                + ChatColor.GREEN + "! Open /forms to inspect them.");
                        }
                    });
                }
            }
        });
    }

    public SynergyReaction detectSynergy(List<ElementRegistry.ElementData> elements) {
        if (elements == null || elements.isEmpty()) return SynergyReaction.NONE;
        Set<ElementRegistry.RealTrait> traits = new LinkedHashSet<>();
        for (ElementRegistry.ElementData e : elements) traits.add(e.trait());

        boolean hasHeat = traits.contains(ElementRegistry.RealTrait.FLAMMABLE_GAS)
            || traits.contains(ElementRegistry.RealTrait.ALKALI_BLAST);
        boolean hasCryo = traits.contains(ElementRegistry.RealTrait.CRYO_FREEZE);
        boolean hasLightning = traits.contains(ElementRegistry.RealTrait.CONDUCTIVE_LIGHTNING);
        boolean hasAcid = traits.contains(ElementRegistry.RealTrait.CORROSIVE_ACID)
            || traits.contains(ElementRegistry.RealTrait.LIQUID_METAL_TOXIN)
            || traits.contains(ElementRegistry.RealTrait.RADIOACTIVE_DECAY);
        boolean hasHeavy = traits.contains(ElementRegistry.RealTrait.MAGNETIC_PULL)
            || traits.contains(ElementRegistry.RealTrait.HEAVY_ARMOR_IMPACT)
            || traits.contains(ElementRegistry.RealTrait.UNSTABLE_SUPERHEAVY);
        boolean hasCrystal = traits.contains(ElementRegistry.RealTrait.DIAMOND_HARDEN)
            || traits.contains(ElementRegistry.RealTrait.BONE_MINERAL_SHIELD);
        boolean hasLight = traits.contains(ElementRegistry.RealTrait.NEON_BLIND_LASER);
        boolean hasAirLife = traits.contains(ElementRegistry.RealTrait.BUOYANT_FLOAT)
            || traits.contains(ElementRegistry.RealTrait.LIFE_OXYGEN);

        if (hasHeat && hasCryo) return SynergyReaction.THERMAL_SHATTER;
        if (hasLightning && (hasCryo || hasAirLife || hasAcid)) return SynergyReaction.SUPERCONDUCT_CHAIN;
        if (hasAcid && hasHeat) return SynergyReaction.VOLATILE_MELTDOWN;
        if (hasHeavy && hasCrystal) return SynergyReaction.SINGULARITY_CRUSH;
        if (hasLight && (hasAirLife || hasLightning)) return SynergyReaction.PRISMATIC_OVERDRIVE;
        if (traits.size() >= 3) return SynergyReaction.TRINITY_CATACLYSM;
        return SynergyReaction.NONE;
    }

    private PowerBlueprint synthesizeProcedural(String bpKey, String powerName, String prompt,
                                                List<ElementRegistry.ElementData> elements) {
        long seed = bpKey.hashCode() * 31L + 7919L;
        Random rng = new Random(seed);
        SynergyReaction synergy = detectSynergy(elements);

        List<ElementRegistry.ElementData> safeElems = (elements == null) ? List.of() : elements;
        String primaryName = safeElems.isEmpty() ? "Elemental" : safeElems.get(0).name();
        String secondaryName = safeElems.size() >= 2 ? safeElems.get(1).name() : primaryName;
        String tertiaryName = safeElems.size() >= 3 ? safeElems.get(2).name() : secondaryName;

        String combinedText = ((powerName == null ? "" : powerName) + " " + (prompt == null ? "" : prompt)).toLowerCase(Locale.ROOT);
        List<String> adjectives = buildAdjectivePool(safeElems, combinedText);
        List<String> nouns = buildNounPool(safeElems, combinedText);
        List<CombatStyle> styleOrder = buildStyleProgression(safeElems, combinedText, rng);

        List<CustomFormSpec> specs = new ArrayList<>();
        Set<String> usedTitles = new HashSet<>();

        for (int f = 1; f <= FormMasteryManager.MAX_FORMS; f++) {
            CombatStyle style = styleOrder.get(f - 1);
            String elemTag = switch ((f - 1) % 3) {
                case 0 -> primaryName;
                case 1 -> secondaryName;
                default -> tertiaryName;
            };
            String adj = adjectives.get((f - 1 + rng.nextInt(adjectives.size())) % adjectives.size());
            String noun = nouns.get((f * 2 + rng.nextInt(nouns.size())) % nouns.size());

            String title;
            if (f <= 3) {
                title = adj + " " + elemTag + " " + noun;
            } else if (f <= 6) {
                title = elemTag + " " + adj + " " + styleShortNoun(style, rng);
            } else if (f <= 9) {
                title = adj + " " + noun + ": " + elemTag + " " + styleShortNoun(style, rng);
            } else if (f == 10) {
                title = "Constant Flux: " + adj + " " + elemTag + " Dragon";
            } else if (f == 11) {
                title = "Dead Calm: " + adj + " " + elemTag + " Domain";
            } else {
                String apexWord = extractApexKeyword(combinedText, primaryName);
                title = apexWord + " Zenith: " + adj + " " + elemTag + " Finale";
            }

            if (!usedTitles.add(title)) {
                title = adj + " " + elemTag + " " + style.display();
            }

            String flavor = buildFlavor(f, style, elemTag, synergy);
            specs.add(new CustomFormSpec(f, title, flavor, style));
        }

        return new PowerBlueprint(bpKey, powerName, synergy.title(), synergy.desc(), synergy, false, specs);
    }

    private List<String> buildAdjectivePool(List<ElementRegistry.ElementData> elems, String promptText) {
        List<String> pool = new ArrayList<>();
        for (ElementRegistry.ElementData ed : elems) {
            switch (ed.trait()) {
                case FLAMMABLE_GAS -> pool.addAll(List.of("Blazing", "Cinder", "Infernal", "Phoenix", "Scorching"));
                case ALKALI_BLAST -> pool.addAll(List.of("Solar", "Volatile", "Bursting", "Radiant", "Detonating"));
                case CRYO_FREEZE -> pool.addAll(List.of("Glacial", "Absolute", "Rime", "Shattered", "Zero-Kelvin"));
                case LIFE_OXYGEN -> pool.addAll(List.of("Verdant", "Blooming", "Sacred", "Vital", "Tempest"));
                case BUOYANT_FLOAT -> pool.addAll(List.of("Zephyr", "Gale", "Skyward", "Cyclone", "Featherlight"));
                case NEON_BLIND_LASER -> pool.addAll(List.of("Prismatic", "Neon", "Hyper-Light", "Refracted", "Astral"));
                case CORROSIVE_ACID -> pool.addAll(List.of("Caustic", "Dissolving", "Blight", "Venomous", "Corrosive"));
                case DIAMOND_HARDEN -> pool.addAll(List.of("Crystalline", "Faceted", "Aegis", "Obsidian", "Diamond"));
                case CONDUCTIVE_LIGHTNING -> pool.addAll(List.of("Thunderclap", "Volt", "Tempest", "Arcing", "Stormforged"));
                case HEAVY_ARMOR_IMPACT -> pool.addAll(List.of("Titanic", "Colossal", "Ironclad", "Quaking", "Crushing"));
                case MAGNETIC_PULL -> pool.addAll(List.of("Magnetic", "Graviton", "Polar", "Orbital", "Event-Horizon"));
                case LIQUID_METAL_TOXIN -> pool.addAll(List.of("Quicksilver", "Mirage", "Mercury", "Phantom", "Toxic"));
                case BONE_MINERAL_SHIELD -> pool.addAll(List.of("Bastion", "Monolith", "Ivory", "Sovereign", "Tectonic"));
                case RADIOACTIVE_DECAY -> pool.addAll(List.of("Isotope", "Fission", "Cherenkov", "Decay", "Nuclear"));
                case UNSTABLE_SUPERHEAVY -> pool.addAll(List.of("Void", "Singularity", "Abyssal", "Eclipse", "Cataclysm"));
            }
        }
        if (promptText.contains("sun") || promptText.contains("solar")) pool.addAll(List.of("Sunlit", "Helios", "Dawnbreaker"));
        if (promptText.contains("moon") || promptText.contains("lunar") || promptText.contains("shadow") || promptText.contains("void")) {
            pool.addAll(List.of("Crescent", "Umbral", "Eclipse"));
        }
        if (promptText.contains("blood") || promptText.contains("crimson")) pool.addAll(List.of("Crimson", "Scarlet", "Sanguine"));
        if (promptText.contains("god") || promptText.contains("king") || promptText.contains("sovereign")) pool.addAll(List.of("Imperial", "Divine", "Sovereign"));
        if (pool.isEmpty()) pool.addAll(List.of("Primordial", "Aether", "Astral", "Radiant", "Eternal"));
        return pool;
    }

    private List<String> buildNounPool(List<ElementRegistry.ElementData> elems, String promptText) {
        List<String> pool = new ArrayList<>();
        if (promptText.contains("sword") || promptText.contains("blade") || promptText.contains("katana") || promptText.contains("slash")) {
            pool.addAll(List.of("Katana", "Horizon Slash", "Fang Cleave", "Severance", "Crescent Edge", "Flash Cut"));
        } else if (promptText.contains("spear") || promptText.contains("lance") || promptText.contains("pierce")) {
            pool.addAll(List.of("Lance", "Thrust", "Impale", "Skypiercer", "Javelin", "Spiral Needle"));
        } else if (promptText.contains("dragon") || promptText.contains("beast") || promptText.contains("fang")) {
            pool.addAll(List.of("Fang", "Claw Rend", "Roar", "Coil", "Wingbeat", "Breath"));
        } else if (promptText.contains("star") || promptText.contains("nova") || promptText.contains("cosmos")) {
            pool.addAll(List.of("Pulsar", "Orbit", "Meteor", "Comet", "Nebula", "Supernova"));
        } else {
            pool.addAll(List.of("Slash", "Vortex", "Tempest", "Cascade", "Surge", "Rupture", "Lance", "Basin", "Spiral", "Breaker"));
        }
        return pool;
    }

    private String styleShortNoun(CombatStyle style, Random rng) {
        return switch (style) {
            case SCISSOR_CLEAVE -> rng.nextBoolean() ? "Horizon Cleave" : "Twin Severance";
            case SAW_WHEEL_LUNGE -> rng.nextBoolean() ? "Wheel" : "Buzzsaw Vault";
            case SERPENT_CONVERGENCE -> rng.nextBoolean() ? "Serpent Dance" : "Twin Coil";
            case TIDAL_TRIPLE_WAVE -> rng.nextBoolean() ? "Tidal Surge" : "Triple Crash";
            case CELESTIAL_RAIN_BARRAGE -> rng.nextBoolean() ? "Mercy Rain" : "Sky Barrage";
            case CYCLONE_SINGULARITY -> rng.nextBoolean() ? "Whirlpool" : "Cyclone";
            case PIERCING_RAIL_LANCE -> rng.nextBoolean() ? "Ripple Thrust" : "Rail Lance";
            case SKYFALL_METEOR_BASIN -> rng.nextBoolean() ? "Waterfall Basin" : "Skyfall Slam";
            case PHANTOM_BLITZ_CHAIN -> rng.nextBoolean() ? "Chaos Blitz" : "Flash Step";
            case ETERNAL_DRAGON_FLUX -> "Eternal Dragon";
            case ZERO_POINT_DOMAIN -> "Zero-Point Domain";
            case ZENITH_SUPERNOVA -> "Zenith Supernova";
        };
    }

    private String extractApexKeyword(String promptText, String fallback) {
        if (promptText.contains("void") || promptText.contains("abyss")) return "Abyssal";
        if (promptText.contains("sun") || promptText.contains("solar")) return "Sun-Core";
        if (promptText.contains("moon") || promptText.contains("lunar")) return "Moonlit";
        if (promptText.contains("storm") || promptText.contains("thunder")) return "Storm-God";
        if (promptText.contains("frost") || promptText.contains("ice")) return "Absolute-Zero";
        if (promptText.contains("dragon")) return "Dragon-King";
        return fallback;
    }

    private List<CombatStyle> buildStyleProgression(List<ElementRegistry.ElementData> elems, String promptText, Random rng) {
        List<CombatStyle> t1 = new ArrayList<>(List.of(
            CombatStyle.SCISSOR_CLEAVE, CombatStyle.SAW_WHEEL_LUNGE, CombatStyle.SERPENT_CONVERGENCE));
        List<CombatStyle> t2 = new ArrayList<>(List.of(
            CombatStyle.TIDAL_TRIPLE_WAVE, CombatStyle.CELESTIAL_RAIN_BARRAGE, CombatStyle.CYCLONE_SINGULARITY));
        List<CombatStyle> t3 = new ArrayList<>(List.of(
            CombatStyle.PIERCING_RAIL_LANCE, CombatStyle.SKYFALL_METEOR_BASIN, CombatStyle.PHANTOM_BLITZ_CHAIN));
        List<CombatStyle> t4 = new ArrayList<>(List.of(
            CombatStyle.ETERNAL_DRAGON_FLUX, CombatStyle.ZERO_POINT_DOMAIN, CombatStyle.ZENITH_SUPERNOVA));

        Collections.shuffle(t1, rng);
        Collections.shuffle(t2, rng);
        Collections.shuffle(t3, rng);

        List<CombatStyle> all = new ArrayList<>(12);
        all.addAll(t1);
        all.addAll(t2);
        all.addAll(t3);
        all.addAll(t4);
        return all;
    }

    private String buildFlavor(int form, CombatStyle style, String elemTag, SynergyReaction synergy) {
        String tierNote = form >= 10 ? "Ultimate " : (form >= 7 ? "Master " : (form >= 4 ? "Surging " : "Agile "));
        String synNote = (synergy != SynergyReaction.NONE && form >= 4) ? " + " + synergy.title() : "";
        return tierNote + elemTag + " technique: " + style.summary() + synNote;
    }

    private PowerBlueprint tryExternalLlmSynthesis(String bpKey, String powerName, String prompt,
                                                   List<ElementRegistry.ElementData> elements, PowerBlueprint fallback) {
        try {
            String endpoint = plugin.getConfig().getString("ai-minion.endpoint", "https://api.openai.com/v1/chat/completions");
            String model = plugin.getConfig().getString("ai-minion.model", "gpt-4o-mini");
            String apiKey = plugin.getConfig().getString("ai-minion.api-key", "");
            String elemCsv = String.join(", ", elements.stream().map(e -> e.name() + "(" + e.symbol() + ":" + e.trait().label() + ")").toList());

            String systemMsg = "You are a Minecraft anime combat designer. Reply ONLY with a JSON array of exactly 12 strings: "
                + "cool, concise, dramatic technique names (3-6 words each) for Forms 1 to 12 scaling from agile opener to godlike zenith. "
                + "Do NOT include First Form prefixes or markdown fences.";
            String userMsg = "Power Name: " + powerName + ". Player Idea: " + (prompt == null ? "" : prompt)
                + ". Merged Elements: " + elemCsv + ". Synergy: " + fallback.synergyTitle() + ".";

            String body = "{"
                + "\"model\":\"" + escapeJson(model) + "\","
                + "\"temperature\":0.85,"
                + "\"messages\":["
                + "{\"role\":\"system\",\"content\":\"" + escapeJson(systemMsg) + "\"},"
                + "{\"role\":\"user\",\"content\":\"" + escapeJson(userMsg) + "\"}"
                + "]}";

            HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) return null;

            String raw = resp.body();
            int contentIdx = raw.indexOf("\"content\"");
            if (contentIdx < 0) return null;
            String sub = raw.substring(contentIdx);
            int arrStart = sub.indexOf("[");
            int arrEnd = sub.indexOf("]", Math.max(0, arrStart));
            if (arrStart < 0 || arrEnd < 0) return null;
            String arrText = sub.substring(arrStart + 1, arrEnd).replace("\\\"", "\"");

            List<String> names = new ArrayList<>();
            Matcher m = Pattern.compile("\"([^\"]{3,64})\"").matcher(arrText);
            while (m.find() && names.size() < 12) {
                String clean = m.group(1).replace("\\n", " ").trim();
                if (!clean.isEmpty()) names.add(clean);
            }
            if (names.size() < 12) return null;

            List<CustomFormSpec> upgradedSpecs = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                CustomFormSpec old = fallback.forms().get(i);
                upgradedSpecs.add(new CustomFormSpec(i + 1, names.get(i), old.flavorText(), old.style()));
            }
            return new PowerBlueprint(bpKey, powerName, fallback.synergyTitle(), fallback.synergyDesc(),
                fallback.synergy(), true, upgradedSpecs);
        } catch (Exception ex) {
            plugin.getLogger().warning("AI Minion external LLM call skipped (using server-side procedural minion): " + ex.getMessage());
            return null;
        }
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
    }

    private PowerBlueprint loadFromDisk(String bpKey) {
        String base = "blueprints." + bpKey;
        if (!cfg.contains(base + ".forms.1.title")) return null;
        String pName = cfg.getString(base + ".powerName", "Elemental Power");
        String synEnum = cfg.getString(base + ".synergy", "NONE");
        SynergyReaction syn;
        try { syn = SynergyReaction.valueOf(synEnum); } catch (Exception e) { syn = SynergyReaction.NONE; }
        boolean ext = cfg.getBoolean(base + ".externalLlm", false);
        List<CustomFormSpec> specs = new ArrayList<>();
        for (int f = 1; f <= FormMasteryManager.MAX_FORMS; f++) {
            String fb = base + ".forms." + f;
            String title = cfg.getString(fb + ".title", "Elemental Technique " + f);
            String flavor = cfg.getString(fb + ".flavor", "Custom synthesized technique.");
            String stName = cfg.getString(fb + ".style", CombatStyle.values()[f - 1].name());
            CombatStyle style;
            try { style = CombatStyle.valueOf(stName); } catch (Exception e) { style = CombatStyle.values()[f - 1]; }
            specs.add(new CustomFormSpec(f, title, flavor, style));
        }
        return new PowerBlueprint(bpKey, pName, syn.title(), syn.desc(), syn, ext, specs);
    }

    private synchronized void saveToDisk(PowerBlueprint bp) {
        String base = "blueprints." + bp.blueprintKey();
        cfg.set(base + ".powerName", bp.powerName());
        cfg.set(base + ".synergy", bp.synergy().name());
        cfg.set(base + ".externalLlm", bp.generatedByExternalLlm());
        for (CustomFormSpec spec : bp.forms()) {
            String fb = base + ".forms." + spec.formNumber();
            cfg.set(fb + ".title", spec.customTitle());
            cfg.set(fb + ".flavor", spec.flavorText());
            cfg.set(fb + ".style", spec.style().name());
        }
        save();
    }
}
