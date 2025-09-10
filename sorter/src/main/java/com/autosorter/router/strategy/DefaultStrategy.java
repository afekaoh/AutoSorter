package com.autosorter.router.strategy;

import com.autosorter.model.SmartChest;
import com.autosorter.router.ChestRouterSystem;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;

public class DefaultStrategy implements RoutingStrategy{

    @Override
    public String getId(){
        return "Default";
    }

    @Override
    public SmartChest pickReceiver(ChestRouterSystem system, ItemStack item){
        var chests = system.getRouteMap().get(item.getType());
        if(chests == null || chests.isEmpty()){
            return null; // No chests available for this material
        }
        return chests.stream()
                     .filter(c -> c.canReceiveItem(item))
                     .min(ChestComparators.BY_WORLD_YXZ)
                     .orElse(null);

    }

    @Override
    public void onSuccessfulInsert(ChestRouterSystem system, Material mat, SmartChest chosen){
        // No-op for Priority strategy
    }

    @Override
    public void onTopologyChanged(ChestRouterSystem system, Material affected){
        // No-op for Priority strategy
    }
}
