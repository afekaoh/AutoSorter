package com.autosorter.listeners;

import com.autosorter.AutoSorter;
import com.autosorter.model.SmartChest;
import com.autosorter.router.ChestRouterManager;
import com.autosorter.router.ChestRouterSystem;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class ChestPlacementListener implements Listener{
    private final ChestRouterManager chestRouterManager;
    private final AutoSorter plugin;


    public ChestPlacementListener(ChestRouterManager chestRouterManager, AutoSorter plugin){
        this.chestRouterManager = chestRouterManager;
        this.plugin = plugin;
    }

    @EventHandler
    public void onChestPlace(BlockPlaceEvent event){
        Block block = event.getBlock();
        if(!(block.getState() instanceof Chest chestBlock)){
            return; // Not a chest
        }
        var eastBlock = block.getRelative(1, 0, 0);
        var westBlock = block.getRelative(-1, 0, 0);
        var southBlock = block.getRelative(0, 0, 1);
        var northBlock = block.getRelative(0, 0, -1);
        var adjacentBlocks = List.of(eastBlock, westBlock, southBlock, northBlock);
        var adjacentChests = adjacentBlocks.stream()
                                           .map(SmartChest::from)
                                           .map(op -> op.orElse(null))
                                           .filter(Objects::nonNull)
                                           .collect(Collectors.toSet());
        if(adjacentChests.isEmpty()){
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if(!(chestBlock.getInventory().getHolder() instanceof DoubleChest doubleChest)){
                return; // Not a double chest
            }

            Chest rightSide = (Chest) doubleChest.getRightSide();
            Chest leftSide = (Chest) doubleChest.getLeftSide();

            // there won't be any null sides in a double chest, but just in case
            if(rightSide == null || leftSide == null){
                return;
            }
            var otherBlock = rightSide.getLocation().equals(block.getLocation()) ?
                             leftSide.getLocation().getBlock() :
                             rightSide.getLocation().getBlock();


            var chest = adjacentChests.stream()
                                      .filter(c -> c.getLocation().toVector().toBlockVector().equals(otherBlock.getLocation().toVector().toBlockVector()))
                                      .findFirst().orElse(null);

            if(chest == null){
                return; // Not a valid chest
            }


            // Check if the other chest is managed by the plugin


            //order of operations is first get the system,
            //then check if it's managed by the plugin because all chest are part of the default system by default
            ChestRouterSystem chestRouterSystem = chestRouterManager.getSystemManagingChest(chest);

            if(chestRouterSystem.isNotSorterChest(chest)){
                return; // Not managed by the plugin
            }

            // Remove the chest from the system as it's now part of a double chest
            chestRouterSystem.transferChestToDoubleChest(chest);

        }, 2L);

    }
}
