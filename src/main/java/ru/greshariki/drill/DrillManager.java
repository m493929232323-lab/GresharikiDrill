package ru.greshariki.drill;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Управляет кирками-бурами: создаёт, проверяет по PDC-тегу.
 * Важно: проверка СТРОГО по тегу PDC — тогда переименование на наковальне,
 * зачарования и lore не ломают функционал бура.
 */
public class DrillManager {

    private final GresharikiDrill plugin;
    private final NamespacedKey drillKey;
    private final NamespacedKey recipeKey;

    public DrillManager(GresharikiDrill plugin) {
        this.plugin = plugin;
        this.drillKey = new NamespacedKey(plugin, "drill");
        this.recipeKey = new NamespacedKey(plugin, "drill_pickaxe");
    }

    public ItemStack createDrill(Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(drillKey, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isDrill(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(drillKey, PersistentDataType.BYTE);
    }

    public void registerRecipe() {
        try {
            ShapedRecipe recipe = new ShapedRecipe(recipeKey, createDrill(Material.DIAMOND_PICKAXE));
            recipe.shape("DDD", "NSN", ".S.");
            recipe.setIngredient('D', Material.DIAMOND);
            recipe.setIngredient('N', Material.NETHERITE_INGOT);
            recipe.setIngredient('S', Material.STICK);
            plugin.getServer().addRecipe(recipe);
        } catch (Throwable t) {
            plugin.getLogger().warning("Не удалось зарегистрировать крафт: " + t.getMessage());
        }
    }
}
