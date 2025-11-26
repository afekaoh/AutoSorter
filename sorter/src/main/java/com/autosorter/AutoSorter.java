package com.autosorter;

import com.autosorter.commands.SorterCommand;
import com.autosorter.commands.TabCompletion;
import com.autosorter.listeners.*;
import com.autosorter.router.ChestRouterManager;
import com.autosorter.gui.GuiManager;
import com.autosorter.utils.ChestPersistenceManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.bukkit.plugin.java.JavaPlugin;

public class AutoSorter extends JavaPlugin{

    private ChestRouterManager chestRouterManager;
    private ChestPersistenceManager persistenceManager;

    @Override
    public void onEnable(){
        getLogger().info("AutoSorter is enabling!");

        // Load existing chest data
        this.persistenceManager = new ChestPersistenceManager(this);
        this.chestRouterManager = new ChestRouterManager(this, persistenceManager.loadChestsAndRouting());

        // Initialize GUI Manager
        GuiManager guiManager = new GuiManager(this.chestRouterManager);

        // Register Commands
        Objects.requireNonNull(getCommand("sortchest")).setExecutor(new SorterCommand(this, guiManager));
        Objects.requireNonNull(getCommand("sortchest")).setTabCompleter(new TabCompletion(this.chestRouterManager));

        // Register Listeners
        var listeners = new ArrayList<>(List.of(
                new GuiListener(this, this.chestRouterManager, guiManager),
                new ChestDestructionListener(this.chestRouterManager),
                new RoutingListener(this, this.chestRouterManager),
                new WandListener(guiManager),
                new ChestPlacementListener(this.chestRouterManager, this)
                                               ));
        if(getServer().getPluginManager().getPlugin("DispenserVillagerTrading") != null){
            this.getLogger().info("DispenserVillagerTrading plugin detected, enabling trade deposit feature.");
            listeners.add(new onTradeDepositListener(this, chestRouterManager));
        }

        // Register all listeners
        listeners.forEach(listener -> getServer().getPluginManager().registerEvents(listener, this));
    }

    @Override
    public void onDisable(){
        backupChests();
        getLogger().info("AutoSorter is disabling.");
    }

    public void backupChests(){

        this.persistenceManager.saveChestsAndRouting(chestRouterManager.getChestRouters());
        getLogger().info("AutoSorter backup saved to chest_data.yml.");
    }

    public Map<String, Integer> getSystemsNamesAndChestCounts(){
        return chestRouterManager.getSystemsNamesAndChestCounts();
    }

    public boolean addChestRoutingSystem(String systemName){
        return chestRouterManager.addSystem(systemName);
    }

    public boolean removeChestRoutingSystem(String systemName){
        return chestRouterManager.removeSystem(systemName);
    }

    public ChestRouterManager getChestRouterManager(){
        return chestRouterManager;
    }
}