package com.autosorter.router;

import com.autosorter.model.ChestType;
import com.autosorter.model.SmartChest;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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

    // Snapshots for GUI caching
    private final Map<SmartChest, List<ItemStack>> lastFiltersSnapshot = new HashMap<>();
    private final Map<SmartChest, ChestType> lastTypeSnapshot = new HashMap<>();

    public ChestRouterSystem(Set<SmartChest> inputChests, Map<SmartChest, Set<ItemStack>> receiverChestsFilterMap,
                             Set<SmartChest> overflowChests, String name){
        this.overflowChests = overflowChests != null ? overflowChests : new HashSet<>();
        this.receiverChestsFilterMap = Objects.requireNonNullElseGet(receiverChestsFilterMap, HashMap::new);
        this.inputChests = inputChests != null ? inputChests : new HashSet<>();
        this.routingMap = new HashMap<>();
        // Initialize routing map with existing receiver chests
        this.receiverChestsFilterMap.keySet().forEach(this::updateRoutingForChest);
        this.allChests = Stream.of(this.receiverChestsFilterMap.keySet(), this.overflowChests, this.inputChests)
                               .flatMap(Set::stream)
                               .collect(Collectors.toSet());
        this.name = name;

    }

    // --- Chest Type ---
    public void setChestType(SmartChest chest, ChestType type){
        this.removeChest(chest, false);
        switch(type){
            case INPUT:
                inputChests.add(chest);
                allChests.add(chest);
                break;
            case RECEIVER:
                receiverChestsFilterMap.computeIfAbsent(chest, c -> new HashSet<>());
                allChests.add(chest);
                break;
            case OVERFLOW:
                overflowChests.add(chest);
                allChests.add(chest);
                break;
            case NONE:
                // The chest is already removed then do nothing
                break;
        }
    }

    public ChestType getChestType(SmartChest chest){
        if(inputChests.contains(chest)){
            return ChestType.INPUT;
        }
        else if(receiverChestsFilterMap.containsKey(chest)){
            return ChestType.RECEIVER;
        }
        else if(overflowChests.contains(chest)){
            return ChestType.OVERFLOW;
        }
        else return ChestType.NONE; // Not found in any set
    }

    // --- List Chests ---
    public Map<Material, Set<SmartChest>> getRouteMap(){
        return this.routingMap;
    }

    public void setFilters(SmartChest chest, List<ItemStack> filters){

        var ourChestsfilterList = receiverChestsFilterMap.get(chest);
        if(ourChestsfilterList == null){
            ourChestsfilterList = new HashSet<>(filters);
        }
        else {
            ourChestsfilterList.clear(); // Clear existing filters
            ourChestsfilterList.addAll(filters); // Add new filters
        }
        // Update the map with the new filters
        receiverChestsFilterMap.put(chest, ourChestsfilterList);
    }

    public List<ItemStack> getFilters(SmartChest chest){

        var ourChestsfilterList = receiverChestsFilterMap.get(chest);
        if(ourChestsfilterList == null){
            return new ArrayList<>(); // No filters set
        }

        return new ArrayList<>(ourChestsfilterList); // Return a copy of the filters
    }

    public boolean isNotSorterChest(SmartChest chest){
        return getChestType(chest) == ChestType.NONE;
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
        }

    }

    public SmartChest getBestRoutingTargetReceiver(ItemStack item){
        var chests = routingMap.get(item.getType());
        if(chests == null || chests.isEmpty()){
            return null; // No chests available for this material
        }
        return chests.stream().filter(c -> c.canReceiveItem(item)).min(Comparator.comparing((SmartChest c) -> c.getLocation().getWorld().getName()).thenComparing(c -> c.getLocation().getBlockY()).thenComparing(c -> c.getLocation().getBlockX()).thenComparing(c -> c.getLocation().getBlockZ())).orElse(null);
    }

    public SmartChest getBestRoutingTargetOverFlow(ItemStack itemToSort){
        if(overflowChests.isEmpty()){
            return null; // No overflow chests available
        }
        return overflowChests.stream().filter(c -> c.canReceiveItem(itemToSort)).min(Comparator.comparing((SmartChest c) -> c.getLocation().getWorld().getName()).thenComparing(c -> c.getLocation().getBlockY()).thenComparing(c -> c.getLocation().getBlockX()).thenComparing(c -> c.getLocation().getBlockZ())).orElse(null);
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
        if(!isChange && filters != null && !filters.isEmpty()){
            // Optionally drop the filter items in the world if we remove not during change
            filters.forEach(item -> {
                if(item != null && item.getType() != Material.AIR){
                    chest.getLocation().getWorld().dropItemNaturally(chest.getLocation(), item.clone());
                }
            });
        }
    }

    public void addChest(SmartChest chest, ChestType type){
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
}