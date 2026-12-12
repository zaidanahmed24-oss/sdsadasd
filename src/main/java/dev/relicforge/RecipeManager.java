package dev.relicforge;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Loads recipes.yml and registers every Relicforge crafting recipe. */
public final class RecipeManager {

    private final RelicforgePlugin plugin;
    private final List<NamespacedKey> registered = new ArrayList<>();

    public RecipeManager(RelicforgePlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        unregisterAll();
        File file = new File(plugin.getDataFolder(), "recipes.yml");
        if (!file.exists()) plugin.saveResource("recipes.yml", false);
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);

        register("relic_core", yml.getConfigurationSection("relic-core"), plugin.items().relicCore());
        register("shrine_core", yml.getConfigurationSection("shrine-core"), plugin.items().shrineCore());

        ConfigurationSection relics = yml.getConfigurationSection("relics");
        if (relics != null) {
            for (String id : relics.getKeys(false)) {
                RelicType type = RelicType.fromId(id);
                if (type == null) {
                    plugin.getLogger().warning("recipes.yml: unknown relic '" + id + "', skipping.");
                    continue;
                }
                register("dormant_" + type.id(), relics.getConfigurationSection(id), plugin.items().dormant(type));
            }
        }
        plugin.getLogger().info("Registered " + registered.size() + " recipes.");
        for (Player p : Bukkit.getOnlinePlayers()) discover(p);
    }

    private void register(String keyName, ConfigurationSection sec, ItemStack result) {
        if (sec == null) return;
        List<String> shape = sec.getStringList("shape");
        ConfigurationSection ingredients = sec.getConfigurationSection("ingredients");
        if (shape.isEmpty() || shape.size() > 3 || ingredients == null) {
            plugin.getLogger().warning("recipes.yml: recipe '" + keyName + "' needs a shape and ingredients.");
            return;
        }
        NamespacedKey key = new NamespacedKey(plugin, keyName);
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape(shape.toArray(new String[0]));

        for (String symbol : ingredients.getKeys(false)) {
            if (symbol.length() != 1) continue;
            RecipeChoice choice = choice(ingredients.getString(symbol));
            if (choice == null) {
                plugin.getLogger().warning("recipes.yml: recipe '" + keyName + "' has unknown ingredient '"
                        + ingredients.getString(symbol) + "'.");
                return;
            }
            try {
                recipe.setIngredient(symbol.charAt(0), choice);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("recipes.yml: recipe '" + keyName + "': " + e.getMessage());
                return;
            }
        }
        try {
            if (Bukkit.addRecipe(recipe)) registered.add(key);
        } catch (IllegalStateException | IllegalArgumentException e) {
            plugin.getLogger().warning("recipes.yml: could not register '" + keyName + "': " + e.getMessage());
        }
    }

    private RecipeChoice choice(String raw) {
        if (raw == null) return null;
        if (raw.equalsIgnoreCase("relic_core")) return new RecipeChoice.ExactChoice(plugin.items().relicCore());
        Material m = Material.matchMaterial(raw.toUpperCase(Locale.ROOT));
        if (m == null || m.isAir() || !m.isItem()) return null;
        return new RecipeChoice.MaterialChoice(m);
    }

    public void discover(Player player) {
        if (!registered.isEmpty()) player.discoverRecipes(registered);
    }

    public boolean isOurs(NamespacedKey key) {
        return key != null && registered.contains(key);
    }

    public void unregisterAll() {
        for (NamespacedKey key : registered) Bukkit.removeRecipe(key);
        registered.clear();
    }
}
