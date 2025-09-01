package com.autosorter.commands;

import com.autosorter.router.ChestRouterManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.stream.Stream;

public class TabCompletion implements TabCompleter{

    private final ChestRouterManager chestRouterManager;

    public TabCompletion(ChestRouterManager chestRouterManager){
        this.chestRouterManager = chestRouterManager;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, Command cmd, @NotNull String label,
                                      String @NotNull [] args){
        if(cmd.getName().equalsIgnoreCase("sortchest"))
            if(sender instanceof Player){
                if(args.length == 0){
                    // Sort the list ignoring case
                    return Stream.of("systems", "backup", "wand", "addSystem", "removeSystem")
                                 .sorted(String::compareToIgnoreCase)
                                 .toList();
                }
                else if(args.length == 1){
                    String partial = args[0].toLowerCase();
                    return Stream.of("systems", "backup", "wand", "addSystem", "removeSystem")
                                 .filter(s -> s.toLowerCase().startsWith(partial))
                                 .sorted(String::compareToIgnoreCase)
                                 .toList();
                }
                else if(args.length == 2){
                    if(args[0].equalsIgnoreCase("removeSystem")){
                        return chestRouterManager.getChestRouters()
                                                 .keySet()
                                                 .stream()
                                                 .filter(s -> !s.equalsIgnoreCase("default"))
                                                 .sorted(String::compareToIgnoreCase).toList();
                    }
                }
            }
        return null;
    }
}