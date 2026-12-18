package ru.greshariki.drill;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.registry.FlagRegistry;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Интеграция с WorldGuard 7.
 * Все вызовы обёрнуты в try-catch, чтобы плагин не падал
 * на версиях MC, где API WG отличается.
 */
public class WorldGuardHook {

    public enum Mode { EVERYWHERE, WILDERNESS_ONLY, FLAG_BASED }

    private static StateFlag drillFlag;

    private final GresharikiDrill plugin;
    private final Mode mode;

    private WorldGuardHook(GresharikiDrill plugin) {
        this.plugin = plugin;
        String raw = plugin.getConfig().getString("region-mode", "flag-based").toLowerCase().trim();
        switch (raw) {
            case "everywhere":       this.mode = Mode.EVERYWHERE; break;
            case "wilderness-only":  this.mode = Mode.WILDERNESS_ONLY; break;
            default:                 this.mode = Mode.FLAG_BASED; break;
        }
    }

    /** Вызывается из onLoad() — в onEnable регистрировать флаг уже поздно. */
    public static boolean registerFlag() {
        if (drillFlag != null) return true;
        try {
            FlagRegistry registry = WorldGuard.getInstance().getFlagRegistry();
            StateFlag flag = new StateFlag("greshariki-drill", false);
            registry.register(flag);
            drillFlag = flag;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isFlagRegistered() {
        return drillFlag != null;
    }

    private RegionQuery query() {
        return WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
    }

    /** Можно ли бурить центральный блок. */
    public boolean canDrill(Player player, Location loc) {
        try {
            switch (mode) {
                case EVERYWHERE:
                    return true;
                case WILDERNESS_ONLY:
                    return query().getApplicableRegions(BukkitAdapter.adapt(loc)).getRegions().isEmpty();
                case FLAG_BASED:
                default:
                    if (drillFlag == null) return true;
                    StateFlag.State state = query().queryState(
                            BukkitAdapter.adapt(loc),
                            WorldGuardPlugin.inst().wrapPlayer(player),
                            drillFlag);
                    return state != StateFlag.State.DENY;
            }
        } catch (Throwable t) {
            return true; // при любой ошибке не блокируем игрока
        }
    }

    /** Проверка build-права на конкретный блок куба — чтобы WG не ломал куб пополам. */
    public boolean canBuild(Player player, Location loc) {
        try {
            return query().testBuild(BukkitAdapter.adapt(loc), WorldGuardPlugin.inst().wrapPlayer(player));
        } catch (Throwable t) {
            return true;
        }
    }
}
