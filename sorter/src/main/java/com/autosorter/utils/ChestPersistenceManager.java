package com.autosorter.utils;

import java.io.File;
import java.io.IOException;
import java.util.*;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import com.autosorter.AutoSorter;
import com.autosorter.model.SmartChest;
import com.autosorter.router.ChestRouterSystem;


public class ChestPersistenceManager{
    private final static String CONFIG_FILE_NAME = "chest_data.yml";
    private final File configFile;
    private final AutoSorter plugin;

    public ChestPersistenceManager(AutoSorter plugin){
        this.plugin = plugin;
        this.configFile = new File(plugin.getDataFolder(), CONFIG_FILE_NAME);
    }

    private String serializeLocation(Location loc){
        return loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }

    private Location deserializeLocation(String s){
        String[] parts = s.split(":");
        World world = Bukkit.getWorld(parts[0]);
        int x = Integer.parseInt(parts[1]);
        int y = Integer.parseInt(parts[2]);
        int z = Integer.parseInt(parts[3]);
        return new Location(world, x, y, z);
    }

    public void saveChestsAndRouting(Map<String, ChestRouterSystem> systems) throws IOException{
        YamlConfiguration config = new YamlConfiguration();

        for(var chestSystem : systems.entrySet()){
            String sysId = chestSystem.getKey();
            ChestRouterSystem system = chestSystem.getValue();

            String base = "routingSystems." + sysId;
            var inputChests = system.getInputChests();
            var overflowChests = system.getOverflowChests();
            var receiverChestFilterMap = system.getReceiverChestsFilterMap();

            config.set(base + ".input-chests", inputChests
                    .stream()
                    .map(c -> serializeLocation(c.getLocation()))
                    .toList());

            config.set(base + ".overflow-chests",
                       overflowChests.stream().map(c -> serializeLocation(c.getLocation())).toList());

            Map<String, List<String>> receivingSection = new HashMap<>();
            for(var entry : receiverChestFilterMap.entrySet()){
                String chestLocation = serializeLocation(entry.getKey().getLocation());
                Set<ItemStack> filters = entry.getValue();
                List<String> filtersAsStrings = filters.stream().map(this::serializeItemStack).toList();
                receivingSection.put(chestLocation, filtersAsStrings);
            }
            config.set(base + ".receiving-map", receivingSection);
        }

        config.save(this.configFile);
    }

    private String serializeItemStack(ItemStack item){
        if(item == null || item.getType() == Material.AIR){
            return "AIR";
        }
        return item.getType().name();
    }

    private ItemStack deserializeItemStack(String s, boolean isLegacy){
        if("AIR".equals(s)){
            return new ItemStack(Material.AIR);
        }
        Material material;
        int amount;
        if(isLegacy){
            String[] parts = s.split(":");
            material = Material.valueOf(parts[0]);
            amount = Integer.parseInt(parts[1]);
        }
        else {
            material = Material.valueOf(s);
            amount = 1;
        }
        return new ItemStack(material, amount);
    }

    public Map<String, ChestRouterSystem> loadChestsAndRouting() throws IOException{
        YamlConfiguration config = YamlConfiguration.loadConfiguration(this.configFile);
        Map<String, ChestRouterSystem> systems = new HashMap<>();

        // check if legacy format
        if(config.contains("input-chests") || config.contains("overflow-chests") || config.contains("receiving-map")){
            // legacy format detected, load single default system
            plugin.getLogger().info("Legacy chest configuration format detected, loading single default system.");
            var singleSystem = getSingleSystem(config, true, "routingSystems.default");
            systems.put("default", singleSystem);
        }
        else if(config.contains("routingSystems")){
            ConfigurationSection routingSystemsSection = config.getConfigurationSection("routingSystems");
            if(routingSystemsSection != null){
                for(String systemId : routingSystemsSection.getKeys(false)){
                    var system = getSingleSystem(config, false, "routingSystems." + systemId);
                    systems.put(systemId, system);
                }
            }
        }
        return systems;
    }

    private ChestRouterSystem getSingleSystem(YamlConfiguration config, Boolean isLegacy, String base){
        String input_path = isLegacy ? "input-chests" : base + ".input-chests";
        String overflow_path = isLegacy ? "overflow-chests" : base + ".overflow-chests";
        String receiving_path = isLegacy ? "receiving-map" : base + ".receiving-map";
        var inputChests = new HashSet<>(
                config.getStringList(input_path)
                      .stream()
                      .map(this::deserializeLocation)
                      .map(l -> SmartChest.from(l.getBlock()).orElse(null))
                      .filter(Objects::nonNull)
                      .toList());

        var overflowChests = new HashSet<>(
                config.getStringList(overflow_path)
                      .stream()
                      .map(this::deserializeLocation)
                      .map(l -> SmartChest.from(l.getBlock()).orElse(null))
                      .filter(Objects::nonNull)
                      .toList());

        ConfigurationSection receivers = config.getConfigurationSection(receiving_path);
        Map<SmartChest, Set<ItemStack>> receiverChestFilterMap = new HashMap<>();
        if(receivers != null){
            for(String locationKey : receivers.getKeys(false)){
                Location loc = deserializeLocation(locationKey);
                var optionalChest = SmartChest.from(loc.getBlock());
                if(optionalChest.isEmpty()){
                    continue; // Skip if not a valid SmartChest
                }
                var chest = optionalChest.get(); // Get the SmartChest instance
                Set<ItemStack> filters = new HashSet<>();
                receivers.getStringList(locationKey)
                         .stream()
                         .map((String s) -> deserializeItemStack(s, isLegacy))
                         .forEach(filters::add)
                ;
                receiverChestFilterMap.put(chest, filters);
            }
        }
        return new ChestRouterSystem(inputChests, receiverChestFilterMap, overflowChests, base.split("\\.")[1]);
    }
}