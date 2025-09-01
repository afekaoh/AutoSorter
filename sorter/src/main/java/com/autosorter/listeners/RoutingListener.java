package com.autosorter.listeners;

import com.autosorter.AutoSorter;
import com.autosorter.router.ChestRouterManager;
import com.autosorter.model.SmartChest;
import com.autosorter.model.ChestType;

import com.autosorter.router.ChestRouterSystem;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class RoutingListener implements Listener{

    private final AutoSorter plugin;
    private final ChestRouterManager chestRouterManager;


    public RoutingListener(AutoSorter plugin, ChestRouterManager chestRouterManager){
        this.plugin = plugin;
        this.chestRouterManager = chestRouterManager;

    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event){

        if(!(event.getWhoClicked() instanceof org.bukkit.entity.Player))
            return;
        Inventory topInventory = event.getView().getTopInventory();

        var chest = SmartChest.from(topInventory.getHolder());
        if(chest.isEmpty())
            return; // Not a valid chest
        ChestRouterSystem chestRouterSystem = chestRouterManager.getSystemManagingChest(chest.get());
        // If the chest is not an input chest, we ignore this event
        if(chestRouterSystem.getChestType(chest.get()) != ChestType.INPUT)
            return;

        Bukkit.getScheduler().runTask(plugin,
                                      () -> chestRouterManager.startRoutingTaskIfNeeded(chestRouterSystem.getName(),
                                                                                        chest.get())
                                     );
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event){

        if(!(event.getWhoClicked() instanceof org.bukkit.entity.Player))
            return;
        Inventory dragged = event.getInventory();

        var chest = SmartChest.from(dragged.getHolder());
        if(chest.isEmpty())
            return; // Not a valid chest
        ChestRouterSystem chestRouterSystem = chestRouterManager.getSystemManagingChest(chest.get());

        // If the chest is not an input chest, we ignore this event
        if(chestRouterSystem.getChestType(chest.get()) != ChestType.INPUT)
            return;

        Bukkit.getScheduler().runTask(plugin,
                                      () -> chestRouterManager.startRoutingTaskIfNeeded(chestRouterSystem.getName(),
                                                                                        chest.get()));
    }

    @EventHandler
    public void onInventoryMoveItem(InventoryMoveItemEvent event){
        Inventory dest = event.getDestination();
        InventoryHolder holder = dest.getHolder();

        var chest = SmartChest.from(holder);
        if(chest.isEmpty())
            return; // Not a valid chest
        ChestRouterSystem chestRouterSystem = chestRouterManager.getSystemManagingChest(chest.get());

        // If the chest is not an input chest, we ignore this event
        if(chestRouterSystem.getChestType(chest.get()) != ChestType.INPUT)
            return;

        Bukkit.getScheduler().runTask(plugin,
                                      () -> chestRouterManager.startRoutingTaskIfNeeded(chestRouterSystem.getName(),
                                                                                        chest.get()));
    }
}
