package com.autosorter.router.strategy;

import com.autosorter.model.SmartChest;
import com.autosorter.router.ChestRouterSystem;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public interface RoutingStrategy{


    /**
     * A stable ID for config/GUI: e.g. "priority", "balanced".
     */
    String getId();

    /**
     * Pick a receiver for this item (or null). Do not mutate inventories here.
     */
    SmartChest pickReceiver(ChestRouterSystem system, ItemStack item);

    /**
     * Pick an overflow chest for this item (or null). Optional specialization.
     */
    default SmartChest pickOverflow(ChestRouterSystem system, ItemStack item){
        return system.getOverflowChests().stream()
                     .filter(c -> c.canReceiveItem(item))
                     .min(ChestComparators.BY_WORLD_YXZ) // same order you used
                     .orElse(null);
    }

    /**
     * Called after a successful insert into `chosen` for strict RR advance, etc.
     */
    void onSuccessfulInsert(ChestRouterSystem system, Material mat, SmartChest chosen);

    /**
     * Called when filters/roles/topology affecting routing changed.
     */
    void onTopologyChanged(ChestRouterSystem system, Material affected);

    /**
     * Small helpers reused by strategies
     */
    final class ChestComparators{
        public static final java.util.Comparator<SmartChest> BY_WORLD_YXZ =
                java.util.Comparator
                        .comparing((SmartChest c) -> c.getLocation().getWorld().getName())
                        .thenComparing(c -> c.getLocation().getBlockY())
                        .thenComparing(c -> c.getLocation().getBlockX())
                        .thenComparing(c -> c.getLocation().getBlockZ());
    }
}
