package com.autosorter.router.strategy;

import com.autosorter.model.SmartChest;
import com.autosorter.router.ChestRouterSystem;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


public class BalancedRoundRobinStrategy implements RoutingStrategy{

    /**
     * Per-system instance keeps its own state; map per material -> next index
     */
    private final Map<Material, Integer> nextIndex = new HashMap<>();

    @Override
    public String getId(){return "balanced";}

    @Override
    public SmartChest pickReceiver(ChestRouterSystem system, ItemStack item){
        Material mat = item.getType();
        Set<SmartChest> base = system.getRouteMap().get(mat);
        if(base == null || base.isEmpty()) return null;

        // snapshot + filter only viable candidates *now*
        List<SmartChest> candidates = base.stream()
                                          .filter(c -> c.canReceiveItem(item))
                                          .sorted(RoutingStrategy.ChestComparators.BY_WORLD_YXZ) // deterministic
                                          // order when list changes
                                          .toList();

        int n = candidates.size();
        if(n == 0) return null;

        // clamp current pointer
        int idx = nextIndex.getOrDefault(mat, 0) % n;

        // try each candidate once, starting at pointer
        for(int offset = 0; offset < n; offset++){
            SmartChest choice = candidates.get((idx + offset) % n);
            // Don't advance here; we only advance after a *successful* insert (see onSuccessfulInsert)
            return choice; // return first viable; manager will attempt insert
        }
        return null;
    }

    @Override
    public void onSuccessfulInsert(ChestRouterSystem system, Material mat, SmartChest chosen){
        // After success, advance the pointer by 1 among *currently viable* receivers.
        Set<SmartChest> base = system.getRouteMap().get(mat);
        if(base == null || base.isEmpty()){
            nextIndex.remove(mat);
            return;
        }

        List<SmartChest> ordered = base.stream()
                                       .sorted(RoutingStrategy.ChestComparators.BY_WORLD_YXZ)
                                       .toList();
        int n = ordered.size();
        if(n == 0){
            nextIndex.remove(mat);
            return;
        }

        // Move index to (pos(chosen)+1)
        int pos = ordered.indexOf(chosen);
        if(pos < 0){
            nextIndex.put(mat, 0);
            return;
        } // topology changed
        nextIndex.put(mat, (pos + 1) % n);
    }

    @Override
    public void onTopologyChanged(ChestRouterSystem system, Material affected){
        // Keep fair after add/remove/filter change: clamp pointer into new range
        Set<SmartChest> base = system.getRouteMap().get(affected);
        if(base == null || base.isEmpty()){
            nextIndex.remove(affected);
            return;
        }
        int n = base.size();
        int idx = nextIndex.getOrDefault(affected, 0) % n;
        nextIndex.put(affected, idx);
    }
}
