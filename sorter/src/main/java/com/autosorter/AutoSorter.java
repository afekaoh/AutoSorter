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
import java.util.Map;
import java.util.Objects;

import org.bukkit.plugin.java.JavaPlugin;

public class AutoSorter extends JavaPlugin{

    //    private ChestRouterSystem chestRouterSystem;
    private ChestRouterManager chestRouterManager;
    private ChestPersistenceManager persistenceManager;

    @Override
    public void onEnable(){
        getLogger().info("AutoSorter is enabling!");
        // Load configuration if needed
        if(!getDataFolder().exists())
            getDataFolder().mkdirs();
        this.persistenceManager = new ChestPersistenceManager(this);
        // Load existing chest data
        Map<String, ChestRouterSystem> systems;
        try {
            systems = persistenceManager.loadChestsAndRouting();
        } catch(IOException e){
            getLogger().severe("Failed to load chest data: " + e.getMessage());
            return;
        }
        this.chestRouterManager = new ChestRouterManager(this, systems);
        if(systems.isEmpty()){
            chestRouterManager.addSystem("default");
        }
        GuiManager guiManager = new GuiManager(this.chestRouterManager);
        // Register Commands

        // Register Sorter Command might be replaced with a costume item instead of a command.
        Objects.requireNonNull(getCommand("sortchest")).setExecutor(new SorterCommand(this, guiManager));
        Objects.requireNonNull(getCommand("sortchest")).setTabCompleter(new TabCompletion(this.chestRouterManager));

        // Register Listeners

        // Register GUI Listener
        getServer()
                .getPluginManager()
                .registerEvents(new GuiListener(this, this.chestRouterManager, guiManager), this);

        // Register Chest Breaking Listener
        getServer()
                .getPluginManager()
                .registerEvents(new ChestDestructionListener(this.chestRouterManager), this);

        // Register Routing Listener
        getServer()
                .getPluginManager()
                .registerEvents(new RoutingListener(this, this.chestRouterManager), this);

        // Register Wand Listener
        getServer()
                .getPluginManager()
                .registerEvents(new WandListener(guiManager), this);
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
}