package com.novastellen.elementalcraft;

import org.bukkit.Material;
import org.bukkit.World;
import java.util.*;

public class ElementRegistry {

    public enum RealTrait {
        FLAMMABLE_GAS("Flammable Plasma", "orb_flammable", "Phoenix Flame"),
        BUOYANT_FLOAT("Zero-G Buoyancy", "orb_buoyant", "Gale Cloud"),
        CRYO_FREEZE("Absolute Cryo", "orb_cryo", "Frost Shard"),
        LIFE_OXYGEN("Vital Restoration", "orb_oxygen", "Verdant Blossom"),
        NEON_BLIND_LASER("Photon Laser", "orb_neon", "Prismatic Light"),
        ALKALI_BLAST("Alkali Detonation", "orb_alkali", "Solar Burst"),
        CORROSIVE_ACID("Corrosive Dissolution", "orb_acid", "Acidic Mist"),
        DIAMOND_HARDEN("Crystalline Aegis", "orb_crystal", "Crystal Armor"),
        CONDUCTIVE_LIGHTNING("Arc Lightning", "orb_lightning", "Thunder Arc"),
        HEAVY_ARMOR_IMPACT("Titanic Impact", "orb_metal", "Titan Plate"),
        MAGNETIC_PULL("Ferromagnetic Singularity", "orb_magnet", "Gravity Orbit"),
        LIQUID_METAL_TOXIN("Quicksilver Venom", "orb_mercury", "Venom Veil"),
        BONE_MINERAL_SHIELD("Mineral Bastion", "orb_mineral", "Bastion Wing"),
        RADIOACTIVE_DECAY("Isotope Decay", "orb_radioactive", "Isotope Halo"),
        UNSTABLE_SUPERHEAVY("Singularity Collapse", "orb_superheavy", "Void Singularity");

        private final String label;
        private final String orbModel;
        private final String visualArchetype;

        RealTrait(String label, String orbModel, String visualArchetype) {
            this.label = label;
            this.orbModel = orbModel;
            this.visualArchetype = visualArchetype;
        }

        public String label() { return label; }
        public String orbModel() { return orbModel; }
        public String visualArchetype() { return visualArchetype; }
    }

    public record ElementData(int atomicNumber, String symbol, String name, String category, String dimension, RealTrait trait) {}

    private final Map<String, ElementData> bySymbol = new LinkedHashMap<>();
    private final List<ElementData> all = new ArrayList<>();
    private final List<ElementData> overworldPool = new ArrayList<>();
    private final List<ElementData> netherPool = new ArrayList<>();
    private final List<ElementData> endPool = new ArrayList<>();

    public ElementRegistry() {
        Object[][] raw = {
            {1,"H","Hydrogen","Nonmetal","Overworld",RealTrait.FLAMMABLE_GAS},
            {2,"He","Helium","Noble Gas","End",RealTrait.BUOYANT_FLOAT},
            {3,"Li","Lithium","Alkali Metal","Overworld",RealTrait.ALKALI_BLAST},
            {4,"Be","Beryllium","Alkaline Earth","Overworld",RealTrait.DIAMOND_HARDEN},
            {5,"B","Boron","Metalloid","Overworld",RealTrait.DIAMOND_HARDEN},
            {6,"C","Carbon","Nonmetal","Overworld",RealTrait.DIAMOND_HARDEN},
            {7,"N","Nitrogen","Nonmetal","Overworld",RealTrait.CRYO_FREEZE},
            {8,"O","Oxygen","Nonmetal","Overworld",RealTrait.LIFE_OXYGEN},
            {9,"F","Fluorine","Halogen","Nether",RealTrait.CORROSIVE_ACID},
            {10,"Ne","Neon","Noble Gas","End",RealTrait.NEON_BLIND_LASER},
            {11,"Na","Sodium","Alkali Metal","Overworld",RealTrait.ALKALI_BLAST},
            {12,"Mg","Magnesium","Alkaline Earth","Overworld",RealTrait.FLAMMABLE_GAS},
            {13,"Al","Aluminum","Post-Transition","Overworld",RealTrait.HEAVY_ARMOR_IMPACT},
            {14,"Si","Silicon","Metalloid","Overworld",RealTrait.DIAMOND_HARDEN},
            {15,"P","Phosphorus","Nonmetal","Nether",RealTrait.FLAMMABLE_GAS},
            {16,"S","Sulfur","Nonmetal","Nether",RealTrait.CORROSIVE_ACID},
            {17,"Cl","Chlorine","Halogen","Overworld",RealTrait.CORROSIVE_ACID},
            {18,"Ar","Argon","Noble Gas","Overworld",RealTrait.CRYO_FREEZE},
            {19,"K","Potassium","Alkali Metal","Overworld",RealTrait.ALKALI_BLAST},
            {20,"Ca","Calcium","Alkaline Earth","Overworld",RealTrait.BONE_MINERAL_SHIELD},
            {21,"Sc","Scandium","Transition Metal","Overworld",RealTrait.HEAVY_ARMOR_IMPACT},
            {22,"Ti","Titanium","Transition Metal","Overworld",RealTrait.DIAMOND_HARDEN},
            {23,"V","Vanadium","Transition Metal","Overworld",RealTrait.HEAVY_ARMOR_IMPACT},
            {24,"Cr","Chromium","Transition Metal","Overworld",RealTrait.DIAMOND_HARDEN},
            {25,"Mn","Manganese","Transition Metal","Overworld",RealTrait.MAGNETIC_PULL},
            {26,"Fe","Iron","Transition Metal","Overworld",RealTrait.MAGNETIC_PULL},
            {27,"Co","Cobalt","Transition Metal","Nether",RealTrait.MAGNETIC_PULL},
            {28,"Ni","Nickel","Transition Metal","Overworld",RealTrait.MAGNETIC_PULL},
            {29,"Cu","Copper","Transition Metal","Overworld",RealTrait.CONDUCTIVE_LIGHTNING},
            {30,"Zn","Zinc","Transition Metal","Overworld",RealTrait.CONDUCTIVE_LIGHTNING},
            {31,"Ga","Gallium","Post-Transition","Overworld",RealTrait.LIQUID_METAL_TOXIN},
            {32,"Ge","Germanium","Metalloid","Overworld",RealTrait.CONDUCTIVE_LIGHTNING},
            {33,"As","Arsenic","Metalloid","Nether",RealTrait.LIQUID_METAL_TOXIN},
            {34,"Se","Selenium","Nonmetal","Overworld",RealTrait.NEON_BLIND_LASER},
            {35,"Br","Bromine","Halogen","Nether",RealTrait.CORROSIVE_ACID},
            {36,"Kr","Krypton","Noble Gas","End",RealTrait.NEON_BLIND_LASER},
            {37,"Rb","Rubidium","Alkali Metal","Nether",RealTrait.ALKALI_BLAST},
            {38,"Sr","Strontium","Alkaline Earth","Overworld",RealTrait.BONE_MINERAL_SHIELD},
            {39,"Y","Yttrium","Transition Metal","End",RealTrait.NEON_BLIND_LASER},
            {40,"Zr","Zirconium","Transition Metal","Overworld",RealTrait.DIAMOND_HARDEN},
            {41,"Nb","Niobium","Transition Metal","End",RealTrait.CONDUCTIVE_LIGHTNING},
            {42,"Mo","Molybdenum","Transition Metal","Overworld",RealTrait.HEAVY_ARMOR_IMPACT},
            {43,"Tc","Technetium","Transition Metal","End",RealTrait.RADIOACTIVE_DECAY},
            {44,"Ru","Ruthenium","Transition Metal","End",RealTrait.CONDUCTIVE_LIGHTNING},
            {45,"Rh","Rhodium","Transition Metal","End",RealTrait.DIAMOND_HARDEN},
            {46,"Pd","Palladium","Transition Metal","End",RealTrait.LIFE_OXYGEN},
            {47,"Ag","Silver","Transition Metal","Overworld",RealTrait.CONDUCTIVE_LIGHTNING},
            {48,"Cd","Cadmium","Transition Metal","Nether",RealTrait.LIQUID_METAL_TOXIN},
            {49,"In","Indium","Post-Transition","Overworld",RealTrait.CONDUCTIVE_LIGHTNING},
            {50,"Sn","Tin","Post-Transition","Overworld",RealTrait.HEAVY_ARMOR_IMPACT},
            {51,"Sb","Antimony","Metalloid","Nether",RealTrait.LIQUID_METAL_TOXIN},
            {52,"Te","Tellurium","Metalloid","End",RealTrait.CONDUCTIVE_LIGHTNING},
            {53,"I","Iodine","Halogen","Overworld",RealTrait.CORROSIVE_ACID},
            {54,"Xe","Xenon","Noble Gas","End",RealTrait.NEON_BLIND_LASER},
            {55,"Cs","Cesium","Alkali Metal","Nether",RealTrait.ALKALI_BLAST},
            {56,"Ba","Barium","Alkaline Earth","Overworld",RealTrait.BONE_MINERAL_SHIELD},
            {57,"La","Lanthanum","Lanthanide","End",RealTrait.NEON_BLIND_LASER},
            {58,"Ce","Cerium","Lanthanide","Nether",RealTrait.FLAMMABLE_GAS},
            {59,"Pr","Praseodymium","Lanthanide","End",RealTrait.MAGNETIC_PULL},
            {60,"Nd","Neodymium","Lanthanide","End",RealTrait.MAGNETIC_PULL},
            {61,"Pm","Promethium","Lanthanide","End",RealTrait.RADIOACTIVE_DECAY},
            {62,"Sm","Samarium","Lanthanide","End",RealTrait.MAGNETIC_PULL},
            {63,"Eu","Europium","Lanthanide","End",RealTrait.NEON_BLIND_LASER},
            {64,"Gd","Gadolinium","Lanthanide","End",RealTrait.MAGNETIC_PULL},
            {65,"Tb","Terbium","Lanthanide","End",RealTrait.NEON_BLIND_LASER},
            {66,"Dy","Dysprosium","Lanthanide","End",RealTrait.MAGNETIC_PULL},
            {67,"Ho","Holmium","Lanthanide","End",RealTrait.MAGNETIC_PULL},
            {68,"Er","Erbium","Lanthanide","End",RealTrait.NEON_BLIND_LASER},
            {69,"Tm","Thulium","Lanthanide","End",RealTrait.NEON_BLIND_LASER},
            {70,"Yb","Ytterbium","Lanthanide","End",RealTrait.CONDUCTIVE_LIGHTNING},
            {71,"Lu","Lutetium","Lanthanide","End",RealTrait.HEAVY_ARMOR_IMPACT},
            {72,"Hf","Hafnium","Transition Metal","End",RealTrait.HEAVY_ARMOR_IMPACT},
            {73,"Ta","Tantalum","Transition Metal","End",RealTrait.DIAMOND_HARDEN},
            {74,"W","Tungsten","Transition Metal","Nether",RealTrait.HEAVY_ARMOR_IMPACT},
            {75,"Re","Rhenium","Transition Metal","End",RealTrait.HEAVY_ARMOR_IMPACT},
            {76,"Os","Osmium","Transition Metal","End",RealTrait.HEAVY_ARMOR_IMPACT},
            {77,"Ir","Iridium","Transition Metal","End",RealTrait.DIAMOND_HARDEN},
            {78,"Pt","Platinum","Transition Metal","End",RealTrait.CONDUCTIVE_LIGHTNING},
            {79,"Au","Gold","Transition Metal","Nether",RealTrait.CONDUCTIVE_LIGHTNING},
            {80,"Hg","Mercury","Transition Metal","Nether",RealTrait.LIQUID_METAL_TOXIN},
            {81,"Tl","Thallium","Post-Transition","Nether",RealTrait.LIQUID_METAL_TOXIN},
            {82,"Pb","Lead","Post-Transition","Overworld",RealTrait.HEAVY_ARMOR_IMPACT},
            {83,"Bi","Bismuth","Post-Transition","Overworld",RealTrait.DIAMOND_HARDEN},
            {84,"Po","Polonium","Metalloid","Nether",RealTrait.RADIOACTIVE_DECAY},
            {85,"At","Astatine","Halogen","End",RealTrait.RADIOACTIVE_DECAY},
            {86,"Rn","Radon","Noble Gas","Nether",RealTrait.RADIOACTIVE_DECAY},
            {87,"Fr","Francium","Alkali Metal","Nether",RealTrait.ALKALI_BLAST},
            {88,"Ra","Radium","Alkaline Earth","Nether",RealTrait.RADIOACTIVE_DECAY},
            {89,"Ac","Actinium","Actinide","End",RealTrait.RADIOACTIVE_DECAY},
            {90,"Th","Thorium","Actinide","Nether",RealTrait.RADIOACTIVE_DECAY},
            {91,"Pa","Protactinium","Actinide","End",RealTrait.RADIOACTIVE_DECAY},
            {92,"U","Uranium","Actinide","Nether",RealTrait.RADIOACTIVE_DECAY},
            {93,"Np","Neptunium","Actinide","End",RealTrait.RADIOACTIVE_DECAY},
            {94,"Pu","Plutonium","Actinide","End",RealTrait.RADIOACTIVE_DECAY},
            {95,"Am","Americium","Actinide","End",RealTrait.RADIOACTIVE_DECAY},
            {96,"Cm","Curium","Actinide","End",RealTrait.RADIOACTIVE_DECAY},
            {97,"Bk","Berkelium","Actinide","End",RealTrait.RADIOACTIVE_DECAY},
            {98,"Cf","Californium","Actinide","End",RealTrait.RADIOACTIVE_DECAY},
            {99,"Es","Einsteinium","Actinide","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {100,"Fm","Fermium","Actinide","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {101,"Md","Mendelevium","Actinide","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {102,"No","Nobelium","Actinide","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {103,"Lr","Lawrencium","Actinide","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {104,"Rf","Rutherfordium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {105,"Db","Dubnium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {106,"Sg","Seaborgium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {107,"Bh","Bohrium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {108,"Hs","Hassium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {109,"Mt","Meitnerium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {110,"Ds","Darmstadtium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {111,"Rg","Roentgenium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {112,"Cn","Copernicium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {113,"Nh","Nihonium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {114,"Fl","Flerovium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {115,"Mc","Moscovium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {116,"Lv","Livermorium","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {117,"Ts","Tennessine","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY},
            {118,"Og","Oganesson","Superheavy","End",RealTrait.UNSTABLE_SUPERHEAVY}
        };
        for (Object[] r : raw) {
            ElementData ed = new ElementData((int) r[0], (String) r[1], (String) r[2], (String) r[3], (String) r[4], (RealTrait) r[5]);
            bySymbol.put(ed.symbol().toLowerCase(Locale.ROOT), ed);
            all.add(ed);
            switch (ed.dimension()) {
                case "Nether" -> netherPool.add(ed);
                case "End" -> endPool.add(ed);
                default -> overworldPool.add(ed);
            }
        }
    }

    public ElementData get(String symbol) {
        if (symbol == null) return null;
        return bySymbol.get(symbol.trim().toLowerCase(Locale.ROOT));
    }

    public Collection<ElementData> all() { return Collections.unmodifiableList(all); }
    public Set<String> symbols() { return Collections.unmodifiableSet(bySymbol.keySet()); }

    public List<ElementData> parseCsv(String csv) {
        List<ElementData> out = new ArrayList<>();
        if (csv == null || csv.isBlank()) return out;
        for (String part : csv.split(",")) {
            ElementData d = get(part);
            if (d != null) out.add(d);
        }
        return out;
    }

    public ElementData matchBlock(Material mat, World.Environment env) {
        if (mat == null || mat.isAir()) return randomFromDimension(env);
        String n = mat.name();
        if (n.contains("WATER") || n.contains("ICE") || n.contains("SNOW")) return get(Math.random() < 0.65 ? "H" : "O");
        if (n.contains("LAVA") || n.contains("MAGMA") || n.contains("FIRE")) return get(Math.random() < 0.5 ? "S" : "P");
        if (n.contains("IRON")) return get("Fe");
        if (n.contains("COPPER")) return get("Cu");
        if (n.contains("GOLD")) return get("Au");
        if (n.contains("DIAMOND") || n.contains("COAL")) return get("C");
        if (n.contains("EMERALD")) return get("Be");
        if (n.contains("REDSTONE")) return get("Hg");
        if (n.contains("LAPIS") || n.contains("AMETHYST") || n.contains("QUARTZ")) return get("Si");
        if (n.contains("NETHERITE") || n.contains("ANCIENT_DEBRIS")) return get("W");
        if (n.contains("END_STONE") || n.contains("PURPUR")) return get(Math.random() < 0.5 ? "Xe" : "U");
        if (n.contains("SAND") || n.contains("CLAY") || n.contains("TERRACOTTA")) return get(Math.random() < 0.5 ? "Si" : "Al");
        if (n.contains("CALCITE") || n.contains("BONE") || n.contains("DRIPSTONE")) return get("Ca");
        if (n.contains("GLOWSTONE") || n.contains("SHROOMLIGHT")) return get("Ne");
        return randomFromDimension(env);
    }

    public ElementData randomFromDimension(World.Environment env) {
        List<ElementData> pool = switch (env) {
            case NETHER -> netherPool;
            case THE_END -> endPool;
            default -> overworldPool;
        };
        return pool.get(new Random().nextInt(pool.size()));
    }
}
