package ru.greshariki.drill;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class DrillCommand implements CommandExecutor, TabCompleter {

    private final GresharikiDrill plugin;

    public DrillCommand(GresharikiDrill plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(color("&bGreshariki Drill &7— команды:"));
            sender.sendMessage(color("&e/drill give <игрок> <diamond|netherite> &7— выдать бур"));
            return true;
        }

        if (args[0].equalsIgnoreCase("give")) {
            if (!sender.hasPermission("greshariki.drill.give")) {
                sender.sendMessage(color(plugin.getConfig().getString("messages.prefix", "")
                        + plugin.getConfig().getString("messages.no-permission", "")));
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(color("&e/drill give <игрок> <diamond|netherite>"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(color(plugin.getConfig().getString("messages.prefix", "")
                        + plugin.getConfig().getString("messages.player-not-found", "")
                        .replace("{player}", args[1])));
                return true;
            }
            Material mat;
            String typeName;
            if (args[2].equalsIgnoreCase("netherite")) {
                mat = Material.NETHERITE_PICKAXE;
                typeName = "незеритовая";
            } else if (args[2].equalsIgnoreCase("diamond")) {
                mat = Material.DIAMOND_PICKAXE;
                typeName = "алмазная";
            } else {
                sender.sendMessage(color("&e/drill give <игрок> <diamond|netherite>"));
                return true;
            }
            target.getInventory().addItem(plugin.getDrillManager().createDrill(mat));
            sender.sendMessage(color(plugin.getConfig().getString("messages.prefix", "")
                    + plugin.getConfig().getString("messages.given", "")
                    .replace("{type}", typeName).replace("{player}", target.getName())));
            return true;
        }

        sender.sendMessage(color("&e/drill give <игрок> <diamond|netherite>"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(Arrays.asList("give"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
            return filter(names, args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return filter(Arrays.asList("diamond", "netherite"), args[2]);
        }
        return Collections.emptyList();
    }

    private List<String> filter(List<String> options, String token) {
        List<String> out = new ArrayList<>();
        for (String o : options) if (o.toLowerCase().startsWith(token.toLowerCase())) out.add(o);
        return out;
    }

    private String color(String s) {
        return s.replace('&', '\u00A7');
    }
}
