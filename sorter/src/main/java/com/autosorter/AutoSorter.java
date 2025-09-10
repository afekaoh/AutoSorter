package com.autosorter;

import com.autosorter.commands.SorterCommand;
import com.autosorter.commands.TabCompletion;
import com.autosorter.router.ChestRouterManager;
import com.autosorter.router.ChestRouterSystem;
import com.autosorter.gui.GuiManager;
import com.autosorter.listeners.ChestDestructionListener;
import com.autosorter.listeners.GuiListener;
import com.autosorter.listeners.RoutingListener;
import com.autosorter.listeners.WandListener;
import com.autosorter.utils.ChestPersistenceManager;

import java.io.IOException;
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
        var listeners = List.of(
                new GuiListener(this, this.chestRouterManager, guiManager),
                new ChestDestructionListener(this.chestRouterManager),
                new RoutingListener(this, this.chestRouterManager),
                new WandListener(guiManager)
                               );

        // Register all listeners
        listeners.forEach(listener -> getServer().getPluginManager().registerEvents(listener, this));
    }

    @Override
    public void onDisable(){
        try {
            backupChests();
        } catch(IOException e){
            getLogger().severe("Failed to save chest data: " + e.getMessage());
        }
        getLogger().info("AutoSorter is disabling.");
    }

    public void backupChests() throws IOException{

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