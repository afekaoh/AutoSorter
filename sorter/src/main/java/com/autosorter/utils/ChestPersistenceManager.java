package com.autosorter.utils;


import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.stream.Collectors;


import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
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
    private static final String CONFIG_FILE_NAME = "chest_data.yml";
    public static final String BASE_PATH = "routingSystems";
    private final File configFile;
    private final AutoSorter plugin;

    public ChestPersistenceManager(AutoSorter plugin){
        this.plugin = plugin;
        // Load configuration if needed
        File dataFolder = plugin.getDataFolder();
        if(!dataFolder.exists()) dataFolder.mkdirs();

        this.configFile = new File(dataFolder, CONFIG_FILE_NAME);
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

    public void saveChestsAndRouting(Map<String, ChestRouterSystem> systems){
        YamlConfiguration config = new YamlConfiguration();

        systems.forEach((sysId, system) -> {
            String systemBase = path(BASE_PATH, sysId);

            // Save strategy
            String strategyPath = path(systemBase, "strategy");
            config.set(strategyPath, system.getStrategyId().toLowerCase());

            // Save chests

            // Input chests
            String inputPath = path(systemBase, "input-chests");
            config.set(inputPath, system.getInputChests()
                                        .stream()
                                        .map(c -> serializeLocation(c.getLocation()))
                                        .toList());

            // Overflow chests
            String overflowPath = path(systemBase, "overflow-chests");
            config.set(overflowPath, system.getOverflowChests()
                                           .stream()
                                           .map(c -> serializeLocation(c.getLocation())).
                                           toList());

            // Receiving chests and their filters
            String receivingPath = path(systemBase, "receiving-map");
            config.set(receivingPath, system.getReceiverChestsFilterMap()
                                            .entrySet()
                                            .stream()
                                            .collect(Collectors.toMap(
                                                    entry -> serializeLocation(entry.getKey().getLocation()),
                                                    entry -> entry.getValue()
                                                                  .stream()
                                                                  .map(this::serializeItemStack)
                                                                  .toList())));
        });
        saveConfig(config);
    }

    private void saveConfig(YamlConfiguration config){
        try {
            if(configFile.exists()){
                String ts = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
                File bak = new File(configFile.getParentFile(), path(CONFIG_FILE_NAME, ts, "bak"));
                Files.copy(configFile.toPath(), bak.toPath());
            }
            // 2) Write to a temp file
            File tmp = new File(configFile.getParentFile(), CONFIG_FILE_NAME + ".tmp");
            config.save(tmp);
            // 3) Atomic move into place if supported; otherwise replace
            try {
                Files.move(tmp.toPath(), configFile.toPath(), StandardCopyOption.ATOMIC_MOVE,
                           StandardCopyOption.REPLACE_EXISTING);
            } catch(IOException atomicNotSupported){
                Files.move(tmp.toPath(), configFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch(IOException e){
            plugin.getLogger().severe("Failed to save chest data: " + e.getMessage());
        }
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

    public Map<String, ChestRouterSystem> loadChestsAndRouting(){
        YamlConfiguration config = YamlConfiguration.loadConfiguration(this.configFile);

        // check if legacy format
        if(config.contains("input-chests") || config.contains("overflow-chests") || config.contains("receiving-map"))
            // legacy format detected, load single default system
            return new HashMap<>(Map.of("default", getSingleSystem(config, true, path(BASE_PATH, "default"))));


        ConfigurationSection routingSystemsSection = config.getConfigurationSection(BASE_PATH);

        if(routingSystemsSection == null) return new HashMap<>();
        routingSystemsSection.getKeys(false).forEach(s -> plugin.getLogger().info("Found routing system: " + s));
        return routingSystemsSection.getKeys(false)
                                    .stream()
                                    .collect(Collectors.toMap(
                                            systemId -> systemId,
                                            systemId -> getSingleSystem(config, false, systemId),
                                            (a, b) -> {throw new IllegalStateException("Duplicate key");},
                                            HashMap::new));

    }

    private ChestRouterSystem getSingleSystem(YamlConfiguration config, Boolean isLegacy, String systemId){
        String inputPath = getCorrectPath(isLegacy, systemId, "input-chests");
        String overflowPath = getCorrectPath(isLegacy, systemId, "overflow-chests");
        String receivingPath = getCorrectPath(isLegacy, systemId, "receiving-map");
        String strategyPath = path(BASE_PATH, systemId, "strategy");

        String strategyId = config.getString(strategyPath, "default");

        HashSet<SmartChest> inputChests = config.getStringList(inputPath)
                                                .stream()
                                                .map(this::deserializeLocation)
                                                .flatMap(loc -> SmartChest.from(loc.getBlock()).stream())
                                                .collect(Collectors.toCollection(HashSet::new));

        HashSet<SmartChest> overflowChests = config.getStringList(overflowPath)
                                                   .stream()
                                                   .map(this::deserializeLocation)
                                                   .flatMap(loc -> SmartChest.from(loc.getBlock()).stream())
                                                   .collect(Collectors.toCollection(HashSet::new));

        ConfigurationSection receivers = config.getConfigurationSection(receivingPath);
        if(receivers == null)
            return new ChestRouterSystem(systemId, strategyId, inputChests, overflowChests, new HashMap<>());

        Map<SmartChest, Set<ItemStack>> receiverChestFilterMap =
                receivers.getKeys(false)
                         .stream()
                         .flatMap(key -> SmartChest
                                 .from(deserializeLocation(key).getBlock())
                                 .map(chest -> Map
                                         .entry(chest,
                                                receivers.getStringList(key)
                                                         .stream()
                                                         .map(s -> deserializeItemStack(s, isLegacy))
                                                         .collect(Collectors.toCollection(HashSet::new))))
                                 .stream())
                         .collect(Collectors.toMap(
                                 Map.Entry::getKey,
                                 Map.Entry::getValue,
                                 (a, b) -> {
                                     throw new IllegalStateException(
                                             "Duplicate key" + a.stream()
                                                                .map(i -> (PlainTextComponentSerializer.plainText().serialize(i.displayName()))).collect(Collectors.joining(", ")));
                                 },
                                 HashMap::new));

        return new ChestRouterSystem(systemId, strategyId, inputChests, overflowChests, receiverChestFilterMap);
    }

    private static String getCorrectPath(Boolean isLegacy, String base, String name){
        return isLegacy ? name : path(BASE_PATH, base, name);
    }

    private static String path(String... parts){
        return String.join(".", parts);
    }
}