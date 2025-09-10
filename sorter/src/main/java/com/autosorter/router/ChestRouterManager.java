package com.autosorter.router;

import com.autosorter.AutoSorter;
import com.autosorter.model.ChestType;
import com.autosorter.model.SmartChest;
import org.bukkit.Location;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.stream.Collectors;

public class ChestRouterManager{

    private final AutoSorter plugin;
    private final Map<String, ChestRouterSystem> chestRouters;
    private final Set<Location> activeRoutingTasks = new HashSet<>();


    public ChestRouterManager(AutoSorter plugin, Map<String, ChestRouterSystem> chestRouters){
        this.plugin = plugin;
        this.chestRouters = chestRouters;
        if(!this.chestRouters.containsKey("default"))
            this.addSystem("default");
    }

    public ChestRouterSystem getSystem(String systemName){
        return chestRouters.get(systemName);
    }

    public void addSystem(String systemName, ChestRouterSystem system){
        chestRouters.put(systemName, system);
    }

    public boolean addSystem(String systemName){
        if(chestRouters.containsKey(systemName))
            return false;
        chestRouters.put(systemName, new ChestRouterSystem(systemName, null, null, null, null));
        return true;
    }

    public boolean removeSystem(String systemName){
        var res = chestRouters.remove(systemName);
        return res != null;
    }

    public Map<String, ChestRouterSystem> getChestRouters(){
        return new HashMap<>(chestRouters);
    }


    public void startRoutingTaskIfNeeded(String systemName, SmartChest chest){
        Location loc = chest.getLocation();
        if(activeRoutingTasks.contains(loc)){
            return;
        }

        activeRoutingTasks.add(loc);
        new BukkitRunnable(){
            @Override
            public void run(){
                Inventory inv = chest.getInventory();
                boolean routedSomething = false;

                for(ItemStack item : inv.getContents()){
                    if(item == null || item.getType().isAir())
                        continue;

                    // Try to route 1 item at a time
                    ItemStack single = item.clone();
                    single.setAmount(1);
                    boolean routed = tryRouteItemToReceiver(systemName, single);
                    if(routed){
                        item.setAmount(item.getAmount() - 1);
                        routedSomething = true;
                        break; // only route one item per tick to avoid spikes
                    }
                    else {
                        // If we can't route, we should move it to overflow or mark it for manual handling
                        boolean overflowed = tryRouteItemToOverFlow(systemName, single);
                        if(overflowed){
                            item.setAmount(item.getAmount() - 1);
                            routedSomething = true;
                            break; // only route one item per tick to avoid spikes
                        }
                    }
                }

                // Stop if inventory is empty or nothing routed
                if(inv.isEmpty() || !routedSomething){
                    activeRoutingTasks.remove(loc);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 2L); // adjust interval if needed
    }

    public boolean tryRouteItemToReceiver(String systemName, ItemStack item){
        ChestRouterSystem sys = chestRouters.get(systemName);
        if (sys == null) return false;

        SmartChest target = sys.getBestRoutingTargetReceiver(item);
        boolean ok = tryRouteItemToTarget(item, target);
        if (ok && target != null) {
            // advance strategy pointer for this material (only on success)
            sys.getStrategy().onSuccessfulInsert(sys, item.getType(), target);
        }
        return ok;
    }

    public boolean tryRouteItemToOverFlow(String systemName, ItemStack item){
        if(!chestRouters.containsKey(systemName))
            return false;
        return tryRouteItemToTarget(item, this.chestRouters.get(systemName).getBestRoutingTargetOverFlow(item));
    }

    public boolean tryRouteItemToTarget(ItemStack item, SmartChest target){

        if(target == null){
            return false;
        }

        Inventory targetInv = target.getInventory();
        HashMap<Integer, ItemStack> leftover = targetInv.addItem(item.clone());
        return leftover.isEmpty(); // item successfully routed
    }

    public ChestRouterSystem getSystemManagingChest(SmartChest smartChest){
        for(var system : this.chestRouters.values()){
            if(system.getName().equalsIgnoreCase("default"))
                continue;
            if(system.isChestInSystem(smartChest)){
                return system;
            }
        }
        /* All chest are in the default system if not changed.
         If the chest is being checked than it is already part of the sorting and should be inside the default system
        */
        return getDefaultSystem();
    }

    public ChestRouterSystem getDefaultSystem(){
        return this.chestRouters.get("default");
    }

    public List<String> getAllSystemNames(){
        return this.chestRouters.keySet().stream().toList();
    }

    public void changeChestSystem(SmartChest chest, String oldSystemName, String newSystemName){
        var oldSystem = this.chestRouters.get(oldSystemName);
        var newSystem = this.chestRouters.get(newSystemName);
        if(oldSystem == null || newSystem == null){
            plugin.getLogger().info("one of the systems is null");
            return;
        }
        var type = oldSystem.getChestType(chest);
        List<ItemStack> filters = (type == ChestType.RECEIVER) ? oldSystem.getFilters(chest) : List.of();

        oldSystem.removeChest(chest, true);
        plugin.getLogger().info(() -> "removed chest from " + oldSystem.getName());

        newSystem.addChest(chest, type);
        if(type == ChestType.RECEIVER && !filters.isEmpty()){
            newSystem.setFilters(chest, filters);
        }
        plugin.getLogger().info(() -> "added chest to " + newSystem.getName());

    }

    public Map<String, Integer> getSystemsNamesAndChestCounts(){
        return this.chestRouters.entrySet().stream()
                                .collect(Collectors.toMap(
                                        Map.Entry::getKey,
                                        e -> e.getValue().getChestsCount()));
    }
}
