package com.novastellen.elementalcraft;

import org.bukkit.entity.Player;
import java.util.*;

public class PlayerQolManager {
    private final Set<UUID> wingsDisabled = new HashSet<>();
    private final Set<UUID> movementDisabled = new HashSet<>();
    private final Set<UUID> passiveBuffsDisabled = new HashSet<>();

    public PlayerQolManager(ElementalCraft plugin) {}

    public boolean isWingsVfxEnabled(UUID id) { return !wingsDisabled.contains(id); }
    public boolean isMovementVfxEnabled(UUID id) { return !movementDisabled.contains(id); }
    public boolean isPassiveBuffsEnabled(UUID id) { return !passiveBuffsDisabled.contains(id); }

    public boolean toggleWingsVfx(Player p) {
        if (wingsDisabled.contains(p.getUniqueId())) { wingsDisabled.remove(p.getUniqueId()); return true; }
        wingsDisabled.add(p.getUniqueId()); return false;
    }

    public boolean toggleMovementVfx(Player p) {
        if (movementDisabled.contains(p.getUniqueId())) { movementDisabled.remove(p.getUniqueId()); return true; }
        movementDisabled.add(p.getUniqueId()); return false;
    }

    public boolean togglePassiveBuffs(Player p) {
        if (passiveBuffsDisabled.contains(p.getUniqueId())) { passiveBuffsDisabled.remove(p.getUniqueId()); return true; }
        passiveBuffsDisabled.add(p.getUniqueId()); return false;
    }
}
