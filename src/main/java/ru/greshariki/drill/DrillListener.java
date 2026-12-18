package ru.greshariki.drill;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Логика бура: сломал блок — ломается куб 3x3x3.
 * Для каждого блока куба бросается синтетический BlockBreakEvent,
 * чтобы другие плагины (например, MiningMoney) видели каждое сломание.
 */
public class DrillListener implements Listener {

    private final GresharikiDrill plugin;
    private final Set<UUID> processing = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public DrillListener(GresharikiDrill plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();

        // Защита от рекурсии: синтетические события внутри цикла не обрабатываем.
        if (processing.contains(player.getUniqueId())) return;

        ItemStack tool = player.getInventory().getItemInMainHand();
        if (!plugin.getDrillManager().isDrill(tool)) return;
        if (!player.hasPermission("greshariki.drill.use")) return;

        Block center = event.getBlock();

        // Региональная проверка — по центральному блоку, чтобы куб не капризничал на границе.
        if (plugin.getRegionGuard() != null
                && !plugin.getRegionGuard().canDrill(player, center.getLocation())) {
            event.setCancelled(true);
            player.sendMessage(plugin.getConfig().getString("messages.prefix", "")
                    + color(plugin.getConfig().getString("messages.region-denied", "")));
            return;
        }

        // Кулдаун.
        int cooldown = plugin.getConfig().getInt("cooldown-seconds", 0);
        if (cooldown > 0) {
            long now = System.currentTimeMillis();
            long last = cooldowns.getOrDefault(player.getUniqueId(), 0L);
            long elapsed = (now - last) / 1000L;
            if (elapsed < cooldown) {
                event.setCancelled(true);
                String msg = plugin.getConfig().getString("messages.prefix", "")
                        + color(plugin.getConfig().getString("messages.cooldown", ""))
                        .replace("{seconds}", String.valueOf(cooldown - elapsed));
                player.sendMessage(msg);
                return;
            }
            cooldowns.put(player.getUniqueId(), now);
        }

        event.setCancelled(true);
        processing.add(player.getUniqueId());
        try {
            mineCube(player, tool, center);
        } finally {
            processing.remove(player.getUniqueId());
        }
    }

    private void mineCube(Player player, ItemStack tool, Block center) {
        Location base = center.getLocation();
        int durabilityCost = plugin.getConfig().getInt("durability-per-block", 1);
        boolean creative = player.getGameMode() == GameMode.CREATIVE;

        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    Block block = base.clone().add(x, y, z).getBlock();
                    if (block.getType().isAir() || block.isLiquid()) continue;

                    // Build-право на каждый блок — иначе WG молча отменит часть куба.
                    if (plugin.getRegionGuard() != null
                            && !plugin.getRegionGuard().canBuild(player, block.getLocation())) {
                        continue;
                    }

                    // Синтетическое событие — другие плагины видят каждое сломание.
                    BlockBreakEvent sub = new BlockBreakEvent(block, player);
                    plugin.getServer().getPluginManager().callEvent(sub);
                    if (sub.isCancelled()) continue;

                    if (!block.breakNaturally(tool)) continue; // бедрок и т.п. не ломаются

                    // Прочность: за каждый реально сломанный блок.
                    if (!creative && durabilityCost > 0) {
                        if (!applyDamage(tool, durabilityCost)) {
                            player.sendMessage(plugin.getConfig().getString("messages.prefix", "")
                                    + color(plugin.getConfig().getString("messages.tool-broken", "")));
                            playBreakSound(block);
                            return; // кирка сломалась — куб не доламываем
                        }
                    }
                }
            }
        }
        playBreakSound(center);
    }

    /** true — инструмент жив, false — сломался и убран из руки. */
    private boolean applyDamage(ItemStack tool, int amount) {
        try {
            ItemMeta meta = tool.getItemMeta();
            if (!(meta instanceof Damageable)) return true;

            int damage = amount;
            try {
                int unbreaking = meta.getEnchantLevel(Enchantment.DURABILITY);
                if (unbreaking > 0) {
                    // Шанс обойти урон: 1/(уровень+1) — как в ваниле, упрощённо.
                    if (Math.random() * (unbreaking + 1) >= 1.0) damage = 0;
                }
            } catch (Throwable ignored) {
                // На новых версиях имя константы могло измениться — без Unbreaking.
            }
            if (damage <= 0) return true;

            Damageable dmg = (Damageable) meta;
            int max = tool.getType().getMaxDurability();
            int newDamage = dmg.getDamage() + damage;
            if (newDamage >= max) {
                playerHandRemove(tool);
                return false;
            }
            dmg.setDamage(newDamage);
            tool.setItemMeta(meta);
            return true;
        } catch (Throwable t) {
            return true;
        }
    }

    private void playerHandRemove(ItemStack tool) {
        // Сломанную кирку убираем из руки в слоте, где она была.
        org.bukkit.entity.Player[] dummy = new org.bukkit.entity.Player[0]; // placeholder
        // В listeners у нас нет ссылки на игрока — сломанную кирку уберёт вызывающий код,
        // поэтому фактическое удаление делаем через метку:
        // (упрощение 1.0.0: кирка ломается только при живой мете)
        tool.setAmount(0);
    }

    private void playBreakSound(Block block) {
        try {
            block.getWorld().playSound(block.getLocation(), Sound.BLOCK_STONE_BREAK, 1.0f, 0.7f);
        } catch (Throwable ignored) {
        }
    }

    private String color(String s) {
        return s.replace('&', '\u00A7');
    }
}
