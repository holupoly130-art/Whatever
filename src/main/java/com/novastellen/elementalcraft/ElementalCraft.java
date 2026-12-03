package com.novastellen.elementalcraft;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class ElementalCraft extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private NamespacedKey keyId;
    private NamespacedKey keyType;
    private NamespacedKey keyElements;
    private NamespacedKey keyPowerName;
    private NamespacedKey keyImagination;
    private NamespacedKey keyMergedLineage;

    private ElementRegistry registry;
    private FormArchitectMinion aiMinion;
    private FormMasteryManager formMastery;
    private ImaginationEngine imaginationEngine;
    private PlayerQolManager qolManager;

    private ElementalTableGUI tableGUI;
    private FormMasteryGUI formMasteryGUI;
    private PeriodicGuideGUI guideGUI;
    private QolMenuGUI qolGUI;

    private final Set<String> placedTables = new HashSet<>();
    private final Set<String> placedMeditationStations = new HashSet<>();
    private final Map<String, Long> formCooldowns = new HashMap<>();
    private final Map<UUID, Long> apexCooldowns = new HashMap<>();
    private final Map<UUID, Integer> stepCounters = new HashMap<>();
    private final Map<UUID, Boolean> wasOnGround = new HashMap<>();
    private final Map<UUID, Long> lastStepVfxMs = new HashMap<>();
    private final Map<UUID, Long> orbCooldownMs = new HashMap<>();
    private final Map<UUID, Long> lastSneakMs = new HashMap<>();
    private final Map<UUID, Long> drillCooldownMs = new HashMap<>();
    private File tablesFile;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        keyId = new NamespacedKey(this, "chem_id");
        keyType = new NamespacedKey(this, "chem_type");
        keyElements = new NamespacedKey(this, "chem_elements");
        keyPowerName = new NamespacedKey(this, "chem_power_name");
        keyImagination = new NamespacedKey(this, "chem_imagination");
        keyMergedLineage = new NamespacedKey(this, "chem_merged_lineage");

        registry = new ElementRegistry();
        aiMinion = new FormArchitectMinion(this);
        formMastery = new FormMasteryManager(this);
        imaginationEngine = new ImaginationEngine(this, registry);
        qolManager = new PlayerQolManager(this);

        tableGUI = new ElementalTableGUI(this, imaginationEngine);
        formMasteryGUI = new FormMasteryGUI(this, formMastery);
        guideGUI = new PeriodicGuideGUI(this);
        qolGUI = new QolMenuGUI(this);

        loadPlacedTables();
        registerRecipes();

        PluginCommand cmd = getCommand("chem");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        PluginCommand formsCmd = getCommand("forms");
        if (formsCmd != null) {
            formsCmd.setExecutor(this);
        }

        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getPluginManager().registerEvents(tableGUI, this);
        Bukkit.getPluginManager().registerEvents(formMasteryGUI, this);
        Bukkit.getPluginManager().registerEvents(guideGUI, this);
        Bukkit.getPluginManager().registerEvents(qolGUI, this);

        startManifestationAndPassiveTask();
        getLogger().info("ElementalCraft 3.0 (118 Elements + Server-Side AI Minion + 12 Locked Custom Forms + Paper 1.21.11) enabled!");
    }

    @Override
    public void onDisable() {
        savePlacedTables();
        if (formMastery != null) formMastery.save();
        if (aiMinion != null) aiMinion.save();
    }

    private void startManifestationAndPassiveTask() {
        new BukkitRunnable() {
            double phase = 0.0;
            int tickCount = 0;

            @Override
            public void run() {
                phase += 0.28;
                tickCount++;
                for (Player p : Bukkit.getOnlinePlayers()) {
                    ItemStack main = p.getInventory().getItemInMainHand();
                    ItemStack off = p.getInventory().getItemInOffHand();

                    ImaginationEngine.BoundPower bp = readPower(main);
                    if (bp == null) bp = readPower(off);

                    if (bp != null) {
                        String pKey = formMastery.powerKey(bp.elements());
                        int unlocked = formMastery.getUnlockedMax(p.getUniqueId(), pKey);
                        int stage = formMastery.getEvolutionStage(p.getUniqueId(), pKey);

                        if (qolManager.isWingsVfxEnabled(p.getUniqueId())) {
                            VfxEngine.renderMasteryManifestation(p, bp.elements(), stage, phase);
                        }
                        if (tickCount % 6 == 0 && qolManager.isPassiveBuffsEnabled(p.getUniqueId())) {
                            imaginationEngine.applyPassiveElementEffects(p, bp.elements(), true, unlocked);
                        }
                        continue;
                    }

                    ItemStack orbItem = "orb".equals(getChemType(main)) ? main : ("orb".equals(getChemType(off)) ? off : null);
                    if (orbItem != null) {
                        List<ElementRegistry.ElementData> orbElems = getItemElements(orbItem);
                        if (!orbElems.isEmpty()) {
                            if (qolManager.isWingsVfxEnabled(p.getUniqueId())) {
                                VfxEngine.renderHeldOrbAura(p, orbElems, phase);
                            }
                            if (tickCount % 6 == 0 && qolManager.isPassiveBuffsEnabled(p.getUniqueId())) {
                                imaginationEngine.applyPassiveElementEffects(p, orbElems, false, 0);
                            }
                        }
                    }
                }
            }
        }.runTaskTimer(this, 10L, 4L);
    }

    private void registerRecipes() {
        // Custom 5-glass-block U-shaped recipe -> 3 Empty Test Tubes
        ShapedRecipe tubeRecipe = new ShapedRecipe(new NamespacedKey(this, "craft_tube"), createEmptyTube(3));
        tubeRecipe.shape("G G", "G G", " G ");
        tubeRecipe.setIngredient('G', Material.GLASS);
        Bukkit.addRecipe(tubeRecipe);

        // 9 Iron Ingots -> 3D Elemental Table
        Bukkit.removeRecipe(NamespacedKey.minecraft("iron_block"));
        ShapedRecipe tableRecipe = new ShapedRecipe(new NamespacedKey(this, "craft_elemental_table"), createElementalTable(1));
        tableRecipe.shape("III", "III", "III");
        tableRecipe.setIngredient('I', Material.IRON_INGOT);
        Bukkit.addRecipe(tableRecipe);

        // Meditation Station: Row 1 [ ][Cobblestone][ ], Row 2 [Planks], Row 3 [Planks]
        ShapedRecipe medRecipe = new ShapedRecipe(new NamespacedKey(this, "craft_meditation_station"), createMeditationStation(1));
        medRecipe.shape(" C ", "PPP", "PPP");
        medRecipe.setIngredient('C', Material.COBBLESTONE);
        medRecipe.setIngredient('P', new RecipeChoice.MaterialChoice(Tag.PLANKS));
        Bukkit.addRecipe(medRecipe);
    }

    public ItemStack buildItem(Material mat, int amount, String modelId, String id, String type, String name, List<String> lore) {
        ItemStack stack = new ItemStack(mat, amount);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null) meta.setLore(lore);
            meta.setItemModel(new NamespacedKey("elementalcraft", modelId));
            meta.getPersistentDataContainer().set(keyId, PersistentDataType.STRING, id);
            meta.getPersistentDataContainer().set(keyType, PersistentDataType.STRING, type);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createEmptyTube(int amount) {
        return buildItem(Material.GLASS_BOTTLE, amount, "empty_tube", "empty_tube", "empty_tube",
            ChatColor.AQUA + "Test Tube " + ChatColor.GRAY + "(Empty)",
            List.of(ChatColor.GRAY + "Right-click any block, water, or air to collect an element."));
    }

    public ItemStack createElementalTable(int amount) {
        return buildItem(Material.IRON_BLOCK, amount, "elemental_table", "elemental_table", "elemental_table",
            ChatColor.GOLD + "" + ChatColor.BOLD + "Elemental Table",
            List.of(
                ChatColor.GRAY + "Place and Right-Click to merge 2 or 3 Tubes into Orbs,",
                ChatColor.GRAY + "or merge 2 or 3 Orbs into a 12-Form Superpower!"
            ));
    }

    public ItemStack createMeditationStation(int amount) {
        return buildItem(Material.OAK_PLANKS, amount, "meditation_station", "meditation_station", "meditation_station",
            ChatColor.AQUA + "" + ChatColor.BOLD + "Meditation Station",
            List.of(
                ChatColor.GRAY + "Place and Right-Click while holding your Power Core",
                ChatColor.GRAY + "to meditate and unseal Meditation-type Forms!"
            ));
    }

    public ItemStack createCollectedElementTube(ElementRegistry.ElementData el, int amount) {
        ItemStack stack = buildItem(Material.GLASS_BOTTLE, amount, "el_" + el.symbol().toLowerCase(Locale.ROOT),
            el.symbol(), "element_tube",
            ChatColor.AQUA + el.name() + " (" + el.symbol() + ") Tube",
            List.of(
                ChatColor.GRAY + "Atomic #" + el.atomicNumber() + " • " + el.category(),
                ChatColor.YELLOW + "Trait: " + el.trait().label(),
                ChatColor.DARK_AQUA + "Merge 2 or 3 Tubes in an Elemental Table!"
            ));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(keyElements, PersistentDataType.STRING, el.symbol());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createElementalOrb(List<ElementRegistry.ElementData> elements) {
        String name = imaginationEngine.generateOrbName(elements);
        String model = imaginationEngine.pickOrbModel(elements);
        String csv = String.join(",", elements.stream().map(ElementRegistry.ElementData::symbol).toList());
        String visualStyle = VfxEngine.describeMergedVisualStyle(elements);
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.LIGHT_PURPLE + "Merged Elements: " + ChatColor.WHITE + csv);
        lore.add(ChatColor.AQUA + "Orb Animation Style: " + ChatColor.WHITE + visualStyle);
        for (ElementRegistry.ElementData ed : elements) {
            lore.add(ChatColor.GRAY + " • " + ed.name() + ": " + ChatColor.YELLOW + ed.trait().label());
        }
        lore.add(ChatColor.GREEN + "Right-Click: " + ChatColor.WHITE + "Unleash Merged Orb Surge");
        lore.add(ChatColor.GOLD + "Elemental Table: " + ChatColor.WHITE + "Merge 2-3 Orbs -> Custom 12-Form Power!");

        ItemStack stack = buildItem(Material.ENDER_PEARL, 1, model, "orb", "orb", ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + name, lore);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(keyElements, PersistentDataType.STRING, csv);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createCustomPowerItem(ImaginationEngine.BoundPower power, int activeForm) {
        int form = Math.max(1, Math.min(FormMasteryManager.MAX_FORMS, activeForm));
        String csv = String.join(",", power.elements().stream().map(ElementRegistry.ElementData::symbol).toList());
        String pKey = formMastery.powerKey(power.elements());
        FormArchitectMinion.PowerBlueprint bp = aiMinion.getOrSynthesize(
            pKey, power.powerName(), power.imaginationPrompt(), power.elements());
        String formTitle = formMastery.getFormDisplayTitle(form, bp);
        String visualStyle = VfxEngine.describeMergedVisualStyle(power.elements());

        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GOLD + "★ 12-Form Custom Elemental Core");
        lore.add(ChatColor.AQUA + "Selected Form (" + form + "/12): " + ChatColor.WHITE + formTitle);
        lore.add(ChatColor.LIGHT_PURPLE + "Synergy: " + ChatColor.YELLOW + bp.synergyTitle());
        lore.add(ChatColor.GRAY + "Animation Style: " + ChatColor.WHITE + visualStyle);
        lore.add(ChatColor.GRAY + "Merged Elements: " + ChatColor.WHITE + csv);
        if (power.mergedLineage() != null && !power.mergedLineage().isBlank()) {
            lore.add(ChatColor.DARK_AQUA + "Merged From: " + ChatColor.GRAY + power.mergedLineage());
        }
        lore.add(ChatColor.GREEN + "Left/Right-Click: " + ChatColor.WHITE + "Cast Unsealed Form (or Train)");
        lore.add(ChatColor.AQUA + "Shift + Left-Click: " + ChatColor.WHITE + "Open 12 Forms Menu");
        lore.add(ChatColor.YELLOW + "Shift + Right-Click: " + ChatColor.WHITE + "Switch Unsealed Form");

        ItemStack stack = buildItem(Material.NETHER_STAR, 1, "power_form_" + form, "custom_power", "custom_power",
            ChatColor.GOLD + "" + ChatColor.BOLD + power.powerName(), lore);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(keyElements, PersistentDataType.STRING, csv);
            meta.getPersistentDataContainer().set(keyPowerName, PersistentDataType.STRING, power.powerName());
            meta.getPersistentDataContainer().set(keyImagination, PersistentDataType.STRING, power.imaginationPrompt());
            meta.getPersistentDataContainer().set(keyMergedLineage, PersistentDataType.STRING, power.mergedLineage() == null ? "" : power.mergedLineage());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ImaginationEngine.BoundPower readPower(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        ItemMeta meta = stack.getItemMeta();
        String type = meta.getPersistentDataContainer().get(keyType, PersistentDataType.STRING);
        if (!"custom_power".equals(type)) return null;
        String pname = meta.getPersistentDataContainer().getOrDefault(keyPowerName, PersistentDataType.STRING, "Elemental Power");
        String csv = meta.getPersistentDataContainer().getOrDefault(keyElements, PersistentDataType.STRING, "H,O");
        String prompt = meta.getPersistentDataContainer().getOrDefault(keyImagination, PersistentDataType.STRING, "");
        String lineage = meta.getPersistentDataContainer().getOrDefault(keyMergedLineage, PersistentDataType.STRING, "");
        return new ImaginationEngine.BoundPower(pname, registry.parseCsv(csv), prompt, lineage, 1);
    }

    public String getChemType(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return "";
        return stack.getItemMeta().getPersistentDataContainer().getOrDefault(keyType, PersistentDataType.STRING, "");
    }

    public List<ElementRegistry.ElementData> getItemElements(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return List.of();
        String csv = stack.getItemMeta().getPersistentDataContainer().getOrDefault(keyElements, PersistentDataType.STRING, "");
        return registry.parseCsv(csv);
    }

    private void spawnMeditationVisual(Block block) {
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().spawn(center, ItemDisplay.class, disp -> {
            disp.setItemStack(createMeditationStation(1));
            disp.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f),
                new AxisAngle4f(0f, 0f, 1f, 0f),
                new Vector3f(1.004f, 1.004f, 1.004f),
                new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
            disp.setPersistent(true);
            disp.addScoreboardTag("elemental_table_visual");
        });
    }

    public boolean isNearMeditationStation(Location loc, double radius) {
        if (loc == null || loc.getWorld() == null) return false;
        String wName = loc.getWorld().getName();
        double rSq = radius * radius;
        for (String key : placedMeditationStations) {
            String[] parts = key.split(":");
            if (parts.length != 4 || !parts[0].equals(wName)) continue;
            double dx = Integer.parseInt(parts[1]) + 0.5 - loc.getX();
            double dy = Integer.parseInt(parts[2]) + 0.5 - loc.getY();
            double dz = Integer.parseInt(parts[3]) + 0.5 - loc.getZ();
            if (dx * dx + dy * dy + dz * dz <= rSq) return true;
        }
        return false;
    }

    public void performMeditation(Player player, ImaginationEngine.BoundPower power) {
        int mastered = formMastery.recordIntensePractice(player, power);
        VfxEngine.playMeditationVfx(this, player, power.elements());
        VfxEngine.playChestToSkyOrbRelease(this, player, createElementalOrb(power.elements()), power.elements());
        if (mastered > 0) {
            player.getInventory().setItemInMainHand(createCustomPowerItem(power, mastered));
        }
    }

    private void spawnTableVisual(Block block) {
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        block.getWorld().spawn(center, ItemDisplay.class, disp -> {
            disp.setItemStack(createElementalTable(1));
            disp.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f),
                new AxisAngle4f(0f, 0f, 1f, 0f),
                new Vector3f(1.004f, 1.004f, 1.004f),
                new AxisAngle4f(0f, 0f, 1f, 0f)
            ));
            disp.setPersistent(true);
            disp.addScoreboardTag("elemental_table_visual");
        });
    }

    private void removeTableVisual(Block block) {
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        for (Entity e : block.getWorld().getNearbyEntities(center, 0.6, 0.6, 0.6)) {
            if (e instanceof ItemDisplay && e.getScoreboardTags().contains("elemental_table_visual")) {
                e.remove();
            }
        }
    }

    private String locKey(Location loc) {
        return loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }

    private void loadPlacedTables() {
        tablesFile = new File(getDataFolder(), "tables.yml");
        if (!tablesFile.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(tablesFile);
        placedTables.addAll(yml.getStringList("tables"));
        placedMeditationStations.addAll(yml.getStringList("meditation_stations"));
    }

    private void savePlacedTables() {
        if (tablesFile == null) tablesFile = new File(getDataFolder(), "tables.yml");
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("tables", new ArrayList<>(placedTables));
        yml.set("meditation_stations", new ArrayList<>(placedMeditationStations));
        try { yml.save(tablesFile); } catch (IOException ignored) {}
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        stepCounters.remove(id);
        wasOnGround.remove(id);
        lastStepVfxMs.remove(id);
        orbCooldownMs.remove(id);
        lastSneakMs.remove(id);
        drillCooldownMs.remove(id);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        if (!qolManager.isMovementVfxEnabled(player.getUniqueId())) return;

        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null) return;

        double dx = to.getX() - from.getX();
        double dy = to.getY() - from.getY();
        double dz = to.getZ() - from.getZ();
        double horizSq = dx * dx + dz * dz;
        if (horizSq < 0.002 && Math.abs(dy) < 0.05) return;

        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        ImaginationEngine.BoundPower bp = readPower(main);
        if (bp == null) bp = readPower(off);

        boolean isFullPower = (bp != null);
        List<ElementRegistry.ElementData> elems = List.of();
        if (bp != null) {
            elems = bp.elements();
        } else {
            ItemStack orbItem = "orb".equals(getChemType(main)) ? main : ("orb".equals(getChemType(off)) ? off : null);
            if (orbItem != null) elems = getItemElements(orbItem);
        }

        boolean hasAnyEffect = !player.getActivePotionEffects().isEmpty();
        if (elems.isEmpty() && !hasAnyEffect) return;

        UUID id = player.getUniqueId();
        boolean onGroundNow = player.isOnGround();
        boolean prevGround = wasOnGround.getOrDefault(id, true);
        wasOnGround.put(id, onGroundNow);

        if (prevGround && !onGroundNow && dy > 0.08) {
            VfxEngine.playJumpOrLandRing(player, elems, true);
        } else if (!prevGround && onGroundNow) {
            VfxEngine.playJumpOrLandRing(player, elems, false);
        }

        long now = System.currentTimeMillis();
        long interval = player.isSprinting() ? 75L : 130L;
        if (now - lastStepVfxMs.getOrDefault(id, 0L) >= interval) {
            lastStepVfxMs.put(id, now);
            int step = stepCounters.getOrDefault(id, 0) + 1;
            stepCounters.put(id, step);
            VfxEngine.playMovementAndEffectVfx(player, elems, isFullPower, player.isSprinting(), Math.sqrt(horizSq), step);
        }
    }

    private boolean isElementalTableItem(ItemStack item) {
        String t = getChemType(item);
        return "elemental_table".equals(t) || "table".equals(t);
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent e) {
        if (isElementalTableItem(e.getItemInHand())) {
            placedTables.add(locKey(e.getBlockPlaced().getLocation()));
            savePlacedTables();
            spawnTableVisual(e.getBlockPlaced());
            e.getPlayer().sendMessage(ChatColor.GOLD + "Placed 3D Elemental Table! Right-click to open.");
        } else if ("meditation_station".equals(getChemType(e.getItemInHand()))) {
            placedMeditationStations.add(locKey(e.getBlockPlaced().getLocation()));
            savePlacedTables();
            spawnMeditationVisual(e.getBlockPlaced());
            e.getPlayer().sendMessage(ChatColor.AQUA + "Placed Meditation Station! Right-click with your Power Core to meditate.");
        }
    }

    @EventHandler
    public void onSwapHandForFormsMenu(PlayerSwapHandItemsEvent e) {
        Player player = e.getPlayer();
        if (readPower(e.getOffHandItem()) != null || readPower(e.getMainHandItem()) != null) {
            e.setCancelled(true);
            formMasteryGUI.open(player);
        }
    }

    @EventHandler
    public void onDoubleSneakForFormsMenu(PlayerToggleSneakEvent e) {
        if (!e.isSneaking()) return;
        Player player = e.getPlayer();
        if (readPower(player.getInventory().getItemInMainHand()) == null
            && readPower(player.getInventory().getItemInOffHand()) == null) {
            return;
        }
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        long prev = lastSneakMs.getOrDefault(id, 0L);
        if (now - prev <= 380L) {
            lastSneakMs.remove(id);
            formMasteryGUI.open(player);
        } else {
            lastSneakMs.put(id, now);
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent e) {
        String k = locKey(e.getBlock().getLocation());
        if (placedTables.remove(k)) {
            savePlacedTables();
            removeTableVisual(e.getBlock());
            e.setDropItems(false);
            e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation(), createElementalTable(1));
        } else if (placedMeditationStations.remove(k)) {
            savePlacedTables();
            removeTableVisual(e.getBlock());
            e.setDropItems(false);
            e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation(), createMeditationStation(1));
        }
    }

    @EventHandler
    public void onCombatPractice(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player player)) return;
        if (!(e.getEntity() instanceof LivingEntity)) return;
        ItemStack hand = player.getInventory().getItemInMainHand();
        ImaginationEngine.BoundPower power = readPower(hand);
        if (power != null && !formMastery.needsMeditation(power.elements())) {
            int mastered = formMastery.recordIntensePractice(player, power);
            if (mastered > 0) {
                player.getInventory().setItemInMainHand(createCustomPowerItem(power, mastered));
                VfxEngine.playChestToSkyOrbRelease(this, player, createElementalOrb(power.elements()), power.elements());
            }
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player player = e.getPlayer();
        ItemStack item = e.getItem();
        String type = getChemType(item);

        // Open placed Elemental Table or Meditate at placed Meditation Station
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null && !player.isSneaking()) {
            String blockKey = locKey(e.getClickedBlock().getLocation());
            if (placedTables.contains(blockKey)) {
                e.setCancelled(true);
                tableGUI.open(player);
                return;
            }
            if (placedMeditationStations.contains(blockKey)) {
                e.setCancelled(true);
                ImaginationEngine.BoundPower heldP = readPower(item);
                if (heldP == null) {
                    player.sendMessage(ChatColor.AQUA + "Hold your Custom Power Core in your hand and right-click the Meditation Station to meditate!");
                    return;
                }
                if (!formMastery.needsMeditation(heldP.elements())) {
                    player.sendMessage(ChatColor.YELLOW + "This power grows through Form Practice! Train via drills, combat, or casting Forms.");
                    return;
                }
                performMeditation(player, heldP);
                return;
            }
        }

        // Open held Elemental Table directly by right-clicking in mid-air
        if (isElementalTableItem(item) && e.getAction() == Action.RIGHT_CLICK_AIR) {
            e.setCancelled(true);
            tableGUI.open(player);
            return;
        }

        // Collect element with Empty Test Tube
        if ("empty_tube".equals(type) && (e.getAction() == Action.RIGHT_CLICK_BLOCK || e.getAction() == Action.RIGHT_CLICK_AIR)) {
            e.setCancelled(true);
            Material mat = e.getClickedBlock() != null ? e.getClickedBlock().getType() : Material.AIR;
            ElementRegistry.ElementData found = registry.matchBlock(mat, player.getWorld().getEnvironment());
            item.setAmount(item.getAmount() - 1);
            player.getInventory().addItem(createCollectedElementTube(found, 1));
            player.playSound(player.getLocation(), Sound.ITEM_BOTTLE_FILL, 1.0f, 1.2f);
            sendActionBar(player, ChatColor.AQUA + "+1 " + found.name() + " (" + found.symbol() + ") Tube");
            return;
        }

        // Unleash Merged Elemental Orb Surge!
        if ("orb".equals(type) && (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            e.setCancelled(true);
            long now = System.currentTimeMillis();
            long last = orbCooldownMs.getOrDefault(player.getUniqueId(), 0L);
            if (now - last < 1400L) return;
            orbCooldownMs.put(player.getUniqueId(), now);
            List<ElementRegistry.ElementData> orbElems = getItemElements(item);
            String orbName = item.hasItemMeta() && item.getItemMeta().hasDisplayName()
                ? ChatColor.stripColor(item.getItemMeta().getDisplayName())
                : "Elemental Orb";
            imaginationEngine.castOrb(player, orbName, orbElems);
            return;
        }

        // Merged Custom Power 12-Form Controls (All 12 Strictly Locked Until Unsealed)
        ImaginationEngine.BoundPower power = readPower(item);
        if (power != null) {
            e.setCancelled(true);
            UUID uuid = player.getUniqueId();
            String pKey = formMastery.powerKey(power.elements());

            // Shift + Left-Click -> Open 12 Forms Menu
            if (player.isSneaking() && (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK)) {
                formMasteryGUI.open(player);
                return;
            }

            // Shift + Right-Click -> Switch to Next Unsealed Form
            if (player.isSneaking() && (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK)) {
                int maxUnlocked = formMastery.getUnlockedMax(uuid, pKey);
                if (maxUnlocked <= 0) {
                    player.sendMessage(ChatColor.RED + "🔒 All 12 Forms are sealed (0/12)! Train First Form in /forms first.");
                    player.playSound(player.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 0.9f, 0.8f);
                    return;
                }
                int next = (formMastery.getSelectedForm(uuid, pKey) % maxUnlocked) + 1;
                formMastery.setSelectedForm(uuid, pKey, next);
                player.getInventory().setItemInMainHand(createCustomPowerItem(power, next));
                FormArchitectMinion.PowerBlueprint bp = aiMinion.getOrSynthesize(
                    pKey, power.powerName(), power.imaginationPrompt(), power.elements());
                player.sendMessage(ChatColor.AQUA + "Switched Form -> " + ChatColor.GOLD + formMastery.getFormDisplayTitle(next, bp));
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.3f);
                return;
            }

            long now = System.currentTimeMillis();
            if (formMastery.canTriggerApexAwakening(player, pKey)) {
                long lastApex = apexCooldowns.getOrDefault(uuid, 0L);
                if (now - lastApex >= 60_000L) {
                    apexCooldowns.put(uuid, now);
                    imaginationEngine.castApexAwakening(player, power);
                    return;
                }
            }

            int activeForm = formMastery.getSelectedForm(uuid, pKey);
            if (!formMastery.isFormMastered(uuid, pKey, activeForm)) {
                if (formMastery.needsMeditation(power.elements())) {
                    player.sendMessage(ChatColor.RED + "🔒 " + FormMasteryManager.ORDINAL_NAMES[activeForm - 1]
                        + " is LOCKED! Meditate at a Meditation Station to break the seal.");
                    player.playSound(player.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 0.9f, 0.8f);
                    return;
                }
                long lastDrill = drillCooldownMs.getOrDefault(uuid, 0L);
                if (now - lastDrill < 950L) return;
                drillCooldownMs.put(uuid, now);
                int mastered = formMastery.recordIntensePractice(player, power);
                VfxEngine.playChestToSkyOrbRelease(this, player, createElementalOrb(power.elements()), power.elements());
                if (mastered > 0) {
                    player.getInventory().setItemInMainHand(createCustomPowerItem(power, mastered));
                }
                return;
            }

            String cdKey = uuid + ":" + pKey + ":" + activeForm;
            long cdMs = formMastery.getCooldownMillis(activeForm);
            long lastCast = formCooldowns.getOrDefault(cdKey, 0L);
            if (now - lastCast < cdMs) {
                double left = (cdMs - (now - lastCast)) / 1000.0;
                sendActionBar(player, ChatColor.RED + "⏳ " + FormMasteryManager.ORDINAL_NAMES[activeForm - 1]
                    + " cooldown: " + ChatColor.WHITE + String.format(Locale.US, "%.1fs", left));
                return;
            }
            formCooldowns.put(cdKey, now);

            imaginationEngine.castForm(player, power, activeForm);
            formMastery.recordFormUse(uuid, pKey, activeForm);

            if (!formMastery.needsMeditation(power.elements())) {
                int mastered = formMastery.recordIntensePractice(player, power);
                if (mastered > 0) {
                    player.getInventory().setItemInMainHand(createCustomPowerItem(power, mastered));
                    VfxEngine.playChestToSkyOrbRelease(this, player, createElementalOrb(power.elements()), power.elements());
                }
            }
        }
    }

    public void sendActionBar(Player p, String msg) {
        p.sendActionBar(net.kyori.adventure.text.Component.text(msg));
    }

    public ElementRegistry getRegistry() { return registry; }
    public FormArchitectMinion getAiMinion() { return aiMinion; }
    public FormMasteryManager getFormMastery() { return formMastery; }
    public PlayerQolManager getQol() { return qolManager; }
    public void openFormsMenu(Player player) { formMasteryGUI.open(player); }
    public void openTableMenu(Player player) { tableGUI.open(player); }
    public void openQolMenu(Player player) { qolGUI.open(player); }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;
        if ("forms".equalsIgnoreCase(command.getName())) {
            formMasteryGUI.open(player);
            return true;
        }
        if (args.length == 0) {
            player.sendMessage(ChatColor.GOLD + "Usage: /chem <table|book|recipes|forms|practice|form <1-12>|vfx|qol|power|list|obtain|give>");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "table" -> tableGUI.open(player);
            case "book", "recipes" -> guideGUI.open(player, 0);
            case "forms" -> formMasteryGUI.open(player);
            case "qol" -> qolGUI.open(player);
            case "vfx" -> {
                boolean on = qolManager.toggleWingsVfx(player);
                player.sendMessage(ChatColor.AQUA + "Elemental Wings & Orb Aura VFX: " + (on ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
            }
            case "list" -> {
                player.sendMessage(ChatColor.GOLD + "=== 118 Real Elements ===");
                StringBuilder sb = new StringBuilder();
                for (ElementRegistry.ElementData ed : registry.all()) {
                    sb.append(ChatColor.AQUA).append(ed.symbol()).append(ChatColor.GRAY).append(" ");
                }
                player.sendMessage(sb.toString());
            }
            case "practice" -> {
                ImaginationEngine.BoundPower p = readPower(player.getInventory().getItemInMainHand());
                if (p == null) {
                    player.sendMessage(ChatColor.RED + "Hold your Custom Power Core in your main hand to practice!");
                    return true;
                }
                if (formMastery.needsMeditation(p.elements()) && !isNearMeditationStation(player.getLocation(), 5.0)) {
                    player.sendMessage(ChatColor.AQUA + "This power requires Meditation near a Meditation Station!");
                    return true;
                }
                int m = formMastery.recordIntensePractice(player, p);
                VfxEngine.playChestToSkyOrbRelease(this, player, createElementalOrb(p.elements()), p.elements());
                if (m > 0) player.getInventory().setItemInMainHand(createCustomPowerItem(p, m));
            }
            case "form" -> {
                if (args.length < 2) {
                    formMasteryGUI.open(player);
                    return true;
                }
                ImaginationEngine.BoundPower p = readPower(player.getInventory().getItemInMainHand());
                String pKey = formMastery.powerKey(p != null ? p.elements() : List.of());
                int f;
                try {
                    f = Math.max(1, Math.min(FormMasteryManager.MAX_FORMS, Integer.parseInt(args[1])));
                } catch (NumberFormatException ex) {
                    player.sendMessage(ChatColor.RED + "Enter a Form number from 1 to 12.");
                    return true;
                }
                if (!formMastery.isFormMastered(player.getUniqueId(), pKey, f)) {
                    player.sendMessage(ChatColor.RED + "🔒 Form #" + f + " is LOCKED! Train & unseal it first in /forms.");
                    player.playSound(player.getLocation(), Sound.BLOCK_IRON_DOOR_CLOSE, 0.9f, 0.8f);
                    return true;
                }
                formMastery.setSelectedForm(player.getUniqueId(), pKey, f);
                if (p != null) player.getInventory().setItemInMainHand(createCustomPowerItem(p, f));
                player.sendMessage(ChatColor.GREEN + "Selected Form #" + f + "!");
            }
            case "obtain" -> {
                if (args.length < 2) return true;
                ElementRegistry.ElementData el = registry.get(args[1]);
                if (el != null) player.getInventory().addItem(createCollectedElementTube(el, 1));
            }
            case "give" -> {
                if (args.length < 2) return true;
                String target = args[1].toLowerCase(Locale.ROOT);
                if ("tube".equals(target)) player.getInventory().addItem(createEmptyTube(16));
                else if ("elemental_table".equals(target)) player.getInventory().addItem(createElementalTable(1));
                else if ("meditation_station".equals(target)) player.getInventory().addItem(createMeditationStation(1));
                else {
                    ElementRegistry.ElementData el = registry.get(target);
                    if (el != null) player.getInventory().addItem(createCollectedElementTube(el, 4));
                }
            }
            case "power" -> {
                if (args.length >= 2 && "regen".equalsIgnoreCase(args[1])) {
                    ImaginationEngine.BoundPower cur = readPower(player.getInventory().getItemInMainHand());
                    if (cur != null) {
                        String pKey = formMastery.powerKey(cur.elements());
                        aiMinion.deployMinionAsync(player, pKey, cur.powerName(), cur.imaginationPrompt(), cur.elements(), true);
                        player.getInventory().setItemInMainHand(createCustomPowerItem(cur, formMastery.getSelectedForm(player.getUniqueId(), pKey)));
                    }
                    return true;
                }
                if (args.length >= 3 && ("imagine".equalsIgnoreCase(args[1]) || "rename".equalsIgnoreCase(args[1]))) {
                    String idea = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                    ImaginationEngine.BoundPower cur = readPower(player.getInventory().getItemInMainHand());
                    if (cur != null) {
                        String pKey = formMastery.powerKey(cur.elements());
                        ImaginationEngine.BoundPower updated = new ImaginationEngine.BoundPower(idea, cur.elements(), idea, cur.mergedLineage(), cur.masteryForm());
                        aiMinion.deployMinionAsync(player, pKey, idea, idea, cur.elements(), true);
                        player.getInventory().setItemInMainHand(createCustomPowerItem(updated, formMastery.getSelectedForm(player.getUniqueId(), pKey)));
                        player.sendMessage(ChatColor.GOLD + "★ Power reshaped to: " + ChatColor.AQUA + idea);
                    }
                }
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("table", "book", "recipes", "forms", "practice", "form", "vfx", "qol", "power", "list", "obtain", "give");
        }
        if (args.length == 2 && "form".equalsIgnoreCase(args[0])) {
            return List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12");
        }
        if (args.length == 2 && "give".equalsIgnoreCase(args[0])) {
            return List.of("tube", "elemental_table", "meditation_station");
        }
        if (args.length == 2 && "power".equalsIgnoreCase(args[0])) {
            return List.of("imagine", "rename", "regen");
        }
        return List.of();
    }
}
