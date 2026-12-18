package ru.greshariki.drill;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Greshariki Drill — кирка-бур 3x3x3.
 * Экосистема Грешариков: MiningMoney + Drill.
 */
public final class GresharikiDrill extends JavaPlugin {

    private DrillManager drillManager;
    private WorldGuardHook regionGuard;

    @Override
    public void onLoad() {
        // Флаг WorldGuard можно регистрировать ТОЛЬКО в onLoad — это требование WG.
        if (Bukkit.getPluginManager().getPlugin("WorldGuard") != null) {
            if (WorldGuardHook.registerFlag()) {
                getLogger().info("WorldGuard найден — флаг greshariki-drill зарегистрирован.");
            } else {
                getLogger().warning("Не удалось зарегистрировать флаг greshariki-drill.");
            }
        }
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        drillManager = new DrillManager(this);

        if (Bukkit.getPluginManager().getPlugin("WorldGuard") != null
                && WorldGuardHook.isFlagRegistered()) {
            regionGuard = new WorldGuardHook(this);
            getLogger().info("Интеграция с WorldGuard активна (режим: "
                    + getConfig().getString("region-mode", "flag-based") + ").");
        } else {
            getLogger().info("WorldGuard не найден — бур работает без региональных ограничений.");
        }

        PluginCommand cmd = getCommand("drill");
        DrillCommand executor = new DrillCommand(this);
        cmd.setExecutor(executor);
        cmd.setTabCompleter(executor);

        getServer().getPluginManager().registerEvents(new DrillListener(this), this);

        if (getConfig().getBoolean("crafting.enabled", true)) {
            drillManager.registerRecipe();
        }
        getLogger().info("Greshariki Drill 1.0.0 запущен — копаем 3x3x3!");
    }

    public DrillManager getDrillManager() {
        return drillManager;
    }

    public WorldGuardHook getRegionGuard() {
        return regionGuard;
    }
}
