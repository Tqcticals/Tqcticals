package com.example.harvesterhoe;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import java.util.*;
import java.util.stream.Collectors;

public class EssenceTopCommand implements CommandExecutor {
    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String l, String[] a) {
        sender.sendMessage("\u00A7a--- Essence Top 10 ---");
        List<Map.Entry<UUID, Double>> list =
                EssenceManager.getAllBalances().entrySet().stream()
                .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed())
                .limit(10).collect(Collectors.toList());

        int i = 1;
        for (var e : list) {
            String name = Bukkit.getOfflinePlayer(e.getKey()).getName();
            sender.sendMessage("\u00A7e" + i++ + ". \u00A7b" + name +
                    "\u00A77: \u00A7a" + EssenceManager.formatAbbreviated(e.getValue()));
        }
        return true;
    }
}
