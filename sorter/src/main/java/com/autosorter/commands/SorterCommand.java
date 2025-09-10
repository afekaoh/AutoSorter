package com.autosorter.commands;

import com.autosorter.AutoSorter;
import com.autosorter.gui.GuiManager;
import com.autosorter.model.SmartChest;
import com.autosorter.model.SortingWand;

import com.autosorter.router.ChestRouterSystem;
import com.autosorter.router.strategy.RoutingStrategies;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;

import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public class SorterCommand implements CommandExecutor{

    private final AutoSorter plugin;
    private final GuiManager guiManager;

    public SorterCommand(AutoSorter plugin, GuiManager guiManager){
        this.plugin = plugin;
        this.guiManager = guiManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             String @NotNull [] args){
        if(!(sender instanceof Player player)){
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        if(args.length > 0 && args[0].equalsIgnoreCase("systems")){
            Map<String, Integer> rm = plugin.getSystemsNamesAndChestCounts();
            if(rm.isEmpty() || (rm.size() == 1 && rm.containsKey("default") && rm.get("default") == 0)){
                player.sendMessage("§cNo chests configured yet.");
                return true;
            }
            player.sendMessage(Component.text("Configured Chest Systems:").colorIfAbsent(NamedTextColor.GOLD));
            rm.forEach((name, count) -> {
                var message = Component.text("- " + name + ": " + count + " chest"
                                             + (count == 1 ? "" : "s")).colorIfAbsent(NamedTextColor.YELLOW);
                player.sendMessage(message);
            });
            return true;
        }
        else if(args.length == 1 && args[0].equalsIgnoreCase("backup")){
            try {
                plugin.backupChests();
                sender.sendMessage(Component.text("AutoSorter backup saved to chest_data.yml.")
                                            .colorIfAbsent(NamedTextColor.GREEN));
            } catch(IOException e){
                var message = Component.text("Backup failed: ")
                                       .append(Component.text(e.getMessage()))
                                       .colorIfAbsent(NamedTextColor.RED);
                sender.sendMessage(message);
                plugin.getLogger().severe(Arrays.stream(e.getStackTrace())
                                                .map(StackTraceElement::toString)
                                                .reduce((a, b) -> a + "\n" + b)
                                                .orElse("No stack trace available"));
            }
            return true;
        }
        else if(args.length == 1 && args[0].equalsIgnoreCase("wand")){
            var inventory = player.getInventory();
            ItemStack wand = SortingWand.createWand();
            // Check if the player already has a Sorting Wand
            if(inventory.containsAtLeast(wand, 1)){
                player.sendMessage(
                        Component.text("You already have a Sorting Wand!")
                                 .colorIfAbsent(NamedTextColor.RED));
                return true;
            }
            if(inventory.firstEmpty() == -1){
                player.sendMessage(
                        Component.text("Your inventory is full! Please make space to receive the Sorting Wand.")
                                 .colorIfAbsent(NamedTextColor.RED));
                return true;
            }
            player.getInventory().addItem(SortingWand.createWand());
            player.updateInventory(); // Ensure the inventory is updated
            player.sendMessage(Component.text("You received a Sorting Wand!").colorIfAbsent(NamedTextColor.GREEN));
            return true;
        }
        else if(args.length == 1 && args[0].equalsIgnoreCase("addSystem")){
            player.sendMessage(Component.text("Usage: /sortchest addSystem <systemName>")
                                        .colorIfAbsent(NamedTextColor.YELLOW));
            return true;
        }
        else if(args.length == 2 && args[0].equalsIgnoreCase("addSystem")){
            String systemName = args[1];
            if(systemName.contains(".") || systemName.contains(" ")){
                player.sendMessage(Component.text("System name cannot contain spaces or dots.")
                                            .colorIfAbsent(NamedTextColor.RED));
                return true;
            }
            boolean added = plugin.addChestRoutingSystem(systemName);
            if(added){
                player.sendMessage(Component.text("Added new chest routing system: " + systemName)
                                            .colorIfAbsent(NamedTextColor.GREEN));
            }
            else {
                player.sendMessage(Component.text("A chest routing system with that name already exists.")
                                            .colorIfAbsent(NamedTextColor.RED));
            }
            return true;
        }
        else if(args.length == 1 && args[0].equalsIgnoreCase("removeSystem")){
            player.sendMessage(Component.text("Usage: /sortchest removeSystem <systemName>")
                                        .colorIfAbsent(NamedTextColor.YELLOW));
            return true;
        }
        else if(args.length == 2 && args[0].equalsIgnoreCase("removeSystem")){
            String systemName = args[1];
            if(systemName.equals("default")){
                player.sendMessage(Component.text("The default system cannot be removed.")
                                            .colorIfAbsent(NamedTextColor.RED));
                return true;
            }
            boolean removed = plugin.removeChestRoutingSystem(systemName);
            if(removed){
                player.sendMessage(Component.text("Removed chest routing system: " + systemName)
                                            .colorIfAbsent(NamedTextColor.GREEN));
            }
            else {
                player.sendMessage(Component.text("No chest routing system found with that name.")
                                            .colorIfAbsent(NamedTextColor.RED));
            }
            return true;
        }
        // /sortchest changeStrategy <systemName> <strategyName>
        else if(args.length == 1 && args[0].equalsIgnoreCase("changeStrategy")){
            player.sendMessage(Component.text("Usage: /sortchest changeStrategy <systemName> <strategyName>")
                                        .colorIfAbsent(NamedTextColor.YELLOW));
            // Optional: list available strategies
            var ids = String.join(", ",
                                  RoutingStrategies.allIds().stream().sorted(String::compareToIgnoreCase).toList());
            player.sendMessage(Component.text("Available strategies: " + ids).colorIfAbsent(NamedTextColor.GRAY));
            return true;
        }
        else if(args.length == 3 && args[0].equalsIgnoreCase("changeStrategy")){
            String systemName = args[1];
            String strategyId = args[2];

            ChestRouterSystem sys = plugin.getChestRouterManager().getSystem(systemName);
            if(sys == null){
                player.sendMessage(Component.text("No chest routing system found with that name.")
                                            .colorIfAbsent(NamedTextColor.RED));
                return true;
            }
            var strat = RoutingStrategies.create(strategyId); // factory: fresh instance per system
            if(strat == null){
                var ids = String.join(", ",
                                      RoutingStrategies.allIds().stream().sorted(String::compareToIgnoreCase).toList());
                player.sendMessage(Component.text("Unknown strategy. Available: " + ids)
                                            .colorIfAbsent(NamedTextColor.RED));
                return true;
            }

            sys.setStrategy(strat);

            // Persist immediately (two common options — pick the one you have available)
            try {
                plugin.backupChests();
            } catch(IOException e){
                throw new RuntimeException(e);
            }

            player.sendMessage(Component.text("Strategy for " + systemName + " set to " + strat.getId() + ".")
                                        .colorIfAbsent(NamedTextColor.GREEN));
            return true;
        }
        else if(args.length > 0){
            player.sendMessage(Component.text("Unknown subcommand. Available subcommands: systems, backup, wand, " +
                                              "addSystem, removeSystem, changeStrategy")
                                        .colorIfAbsent(NamedTextColor.RED));
            return true;
        }
        Block targetBlock = player.getTargetBlockExact(5); // 5 blocks range
        if(targetBlock == null){
            player.sendMessage("§cYou must be looking directly at a chest to configure it.");
            return true;
        }

        var chest = SmartChest.from(targetBlock);
        if(chest.isEmpty()){
            player.sendMessage("§cYou must be looking directly at a chest to configure it.");
            return true;
        }
        guiManager.openConfigGui(player, chest.get());
        return true;

    }
}