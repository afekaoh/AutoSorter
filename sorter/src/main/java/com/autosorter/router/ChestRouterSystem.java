package com.autosorter.router;

import com.autosorter.model.ChestType;
import com.autosorter.model.SmartChest;
import com.autosorter.router.strategy.DefaultStrategy;
import com.autosorter.router.strategy.RoutingStrategies;
import com.autosorter.router.strategy.RoutingStrategy;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class ChestRouterSystem{

    // Map of Material to Set of Chests that route to them
    private final Map<Material, Set<SmartChest>> routingMap;
    private final Map<SmartChest, Set<ItemStack>> receiverChestsFilterMap;
    private final Set<SmartChest> overflowChests;
    private final Set<SmartChest> inputChests;
    private final Set<SmartChest> allChests;
    private final String name;
    private RoutingStrategy strategy;

    // Snapshots for GUI caching
    private final Map<SmartChest, List<ItemStack>> lastFiltersSnapshot = new HashMap<>();
    private final Map<SmartChest, ChestType> lastTypeSnapshot = new HashMap<>();

    public ChestRouterSystem(String name, String strategy, Set<SmartChest> inputChests,
                             Set<SmartChest> overflowChests, Map<SmartChest, Set<ItemStack>> receiverChestsFilterMap){
        this.overflowChests = overflowChests != null ? overflowChests : new HashSet<>();
        this.receiverChestsFilterMap = Objects.requireNonNullElseGet(receiverChestsFilterMap, HashMap::new);
        this.inputChests = inputChests != null ? inputChests : new HashSet<>();
        RoutingStrategy routingStrategy = RoutingStrategies.create(strategy);
        this.strategy = routingStrategy != null ? routingStrategy : new DefaultStrategy();
        this.routingMap = new HashMap<>();
        // Initialize routing map with existing receiver chests
        this.receiverChestsFilterMap.keySet().forEach(this::updateRoutingForChest);
        this.allChests = Stream.of(this.receiverChestsFilterMap.keySet(), this.overflowChests, this.inputChests)
                               .flatMap(Set::stream)
                               .collect(Collectors.toCollection(HashSet::new));
        this.name = name;

    }

    // --- Chest Type ---
    public void setChestType(SmartChest chest, ChestType type){
        this.removeChest(chest, false);
        switch(type){
            case ChestType.INPUT:
                inputChests.add(chest);
                allChests.add(chest);
                break;
            case ChestType.RECEIVER:
                receiverChestsFilterMap.computeIfAbsent(chest, c -> new HashSet<>());
                allChests.add(chest);
                break;
            case ChestType.OVERFLOW:
                overflowChests.add(chest);
                allChests.add(chest);
                break;
            case ChestType.NONE:
                // The chest is already removed then do nothing
                break;
        }
    }

    public ChestType getChestType(SmartChest chest){
        if(inputChests.contains(chest)) return ChestType.INPUT;

        else if(receiverChestsFilterMap.containsKey(chest)) return ChestType.RECEIVER;

        else if(overflowChests.contains(chest)) return ChestType.OVERFLOW;

        else if(allChests.contains(chest)) return ChestType.NONE; // Not found in any type, but is part of the system

        else return null; // Not part of the system
    }

    // --- List Chests ---
    public Map<Material, Set<SmartChest>> getRouteMap(){
        return this.routingMap;
    }

    public void setFilters(SmartChest chest, List<ItemStack> filters){

        var chestsFiltersList = receiverChestsFilterMap.get(chest);
        if(chestsFiltersList == null){
            chestsFiltersList = new HashSet<>(filters);
        }
        else {
            chestsFiltersList.clear(); // Clear existing filters
            chestsFiltersList.addAll(filters); // Add new filters
        }
        // Update the map with the new filters
        receiverChestsFilterMap.put(chest, chestsFiltersList);
        updateRoutingIfChanged(chest);
    }

    public List<ItemStack> getFilters(SmartChest chest){

        var chestsFilterList = receiverChestsFilterMap.get(chest);
        if(chestsFilterList == null){
            return new ArrayList<>(); // No filters set
        }

        return new ArrayList<>(chestsFilterList); // Return a copy of the filters
    }

    public boolean isNotSorterChest(SmartChest chest){
        return (getChestType(chest) == ChestType.NONE && this.name.equalsIgnoreCase("default"))
               ||
               (getChestType(chest) == null);
    }

    public void cacheGuiSnapshot(SmartChest chest){
        lastFiltersSnapshot.put(chest, cloneFilters(getFilters(chest)));
        lastTypeSnapshot.put(chest, getChestType(chest));
    }

    private List<ItemStack> cloneFilters(List<ItemStack> filters){
        return filters.stream().filter(Objects::nonNull).map(ItemStack::clone).toList();
    }

    public void updateRoutingIfChanged(SmartChest chest){

        List<ItemStack> currentFilters = cloneFilters(getFilters(chest));
        List<ItemStack> oldFilters = lastFiltersSnapshot.getOrDefault(chest, List.of());

        ChestType currentType = getChestType(chest);
        ChestType oldType = lastTypeSnapshot.getOrDefault(chest, ChestType.NONE);

        // Case: it was a RECEIVER but no longer is — remove it
        if(oldType == ChestType.RECEIVER && currentType != ChestType.RECEIVER){
            routingMap.values().forEach(set -> set.remove(chest));
            return;
        }

        // Case: now a RECEIVER but wasn't — add it
        if(oldType != ChestType.RECEIVER && currentType == ChestType.RECEIVER){

            updateRoutingForChest(chest);
            return;
        }

        // Case: both are RECEIVER, but filters changed — update it
        if(currentType == ChestType.RECEIVER && !currentFilters.equals(oldFilters)){
            updateRoutingForChest(chest);
        }
        // Otherwise, no update needed
    }

    public void updateRoutingForChest(SmartChest chest){
        routingMap.values().forEach(set -> set.remove(chest));

        if(getChestType(chest) != ChestType.RECEIVER) return;

        for(ItemStack filter : getFilters(chest)){
            if(filter == null || filter.getType().isAir()) continue;

            Material mat = filter.getType();
            if(mat == Material.AIR){
                continue; // Skip air items
            }
            routingMap.computeIfAbsent(mat, k -> new HashSet<>()).add(chest);
            this.strategy.onTopologyChanged(this, mat); // Notify strategy of topology change
        }

    }

    public SmartChest getBestRoutingTargetReceiver(ItemStack itemToSort){
        return this.strategy.pickReceiver(this, itemToSort);
    }

    public SmartChest getBestRoutingTargetOverFlow(ItemStack itemToSort){
        return this.strategy.pickOverflow(this, itemToSort);
    }

    public Set<SmartChest> getInputChests(){
        return inputChests;
    }

    public Map<SmartChest, Set<ItemStack>> getReceiverChestsFilterMap(){
        return this.receiverChestsFilterMap;
    }

    public Set<SmartChest> getOverflowChests(){
        return overflowChests;
    }

    public void removeChest(SmartChest chest, boolean isChange){
        allChests.remove(chest);
        if(this.getChestType(chest) == ChestType.RECEIVER){
            routingMap.values().forEach(set -> set.remove(chest));
        }
        inputChests.remove(chest);
        overflowChests.remove(chest);
        var filters = receiverChestsFilterMap.remove(chest);

        if(filters != null && !filters.isEmpty()){
            // Notify strategy of topology change for all materials
            filters.forEach(filter -> strategy.onTopologyChanged(this, filter.getType()));
            if(!isChange){
                // Optionally drop the filter items in the world if we remove not during change
                filters.forEach(item -> {
                    if(item != null && item.getType() != Material.AIR)
                        chest.getLocation().getWorld().dropItemNaturally(chest.getLocation(), item.clone());
                });
            }
        }
    }

    public void addChest(SmartChest chest, ChestType type){
        if(type == null){
            type = ChestType.NONE;
        }
        switch(type){
            case ChestType.INPUT:
                inputChests.add(chest);
                allChests.add(chest);
                break;
            case ChestType.OVERFLOW:
                overflowChests.add(chest);
                allChests.add(chest);
                break;
            case ChestType.RECEIVER:
                receiverChestsFilterMap.computeIfAbsent(chest, c -> new HashSet<>());
                allChests.add(chest);
                break;
            case ChestType.NONE:
                allChests.add(chest);
                break;
            default:
                throw new IllegalArgumentException("Unknown chest type: " + type);
        }
    }


    public Set<ItemStack> clearFilters(SmartChest chest){
//        Set<ItemStack> removedFilters = receiverChestsFilterMap.remove(chest);
        Set<ItemStack> currentFilters = new HashSet<>(receiverChestsFilterMap.get(chest));
        if(!currentFilters.isEmpty()){
            receiverChestsFilterMap.get(chest).clear(); // Clear the existing filters
            updateRoutingForChest(chest); // Update routing after clearing filters
        }
        return currentFilters;
    }

    public boolean isChestInSystem(SmartChest chest){
        return this.allChests.contains(chest);
    }

    public String getName(){
        return this.name;
    }

    public int getChestsCount(){
        return this.allChests.size();
    }


    public RoutingStrategy getStrategy(){
        return strategy;
    }

    public String getStrategyId(){
        return this.strategy.getId();
    }

    public void setStrategy(RoutingStrategy strategy){
        this.strategy = strategy;
    }

    public void setStrategyById(String strategyId){
        RoutingStrategy routingStrategy = RoutingStrategies.create(strategyId);
        if(routingStrategy == null){
            throw new IllegalArgumentException("Unknown strategy ID: " + strategyId);
        }
        this.strategy = routingStrategy;
        // Notify strategy of topology change for all materials
        for(Material mat : routingMap.keySet()){
            this.strategy.onTopologyChanged(this, mat);
        }
    }

    public void transferChestToDoubleChest(SmartChest chest){
        var type = getChestType(chest);
        var filters = getFilters(chest);
        SmartChest doubleChest = SmartChest.from(chest.getLocation().getBlock()).orElse(null); // Get the double
        // chest at the same location
        if(doubleChest == null){
            return; // Not a valid double chest
        }
        removeChest(chest, true);
        addChest(doubleChest, type);
        if(type == ChestType.RECEIVER)
            setFilters(doubleChest, filters);
    }
}