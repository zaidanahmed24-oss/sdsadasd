package dev.relicforge;

import dev.relicforge.ability.WeaponRegistry;
import dev.relicforge.armor.ArmorManager;
import dev.relicforge.command.RelicCommand;
import dev.relicforge.command.SmallCommands;
import dev.relicforge.listener.*;
import dev.relicforge.shrine.ShrineManager;
import dev.relicforge.util.Combat;
import dev.relicforge.util.TempBlocks;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class RelicforgePlugin extends JavaPlugin {

    private DataStore data;
    private RelicItems items;
    private CooldownManager cooldowns;
    private WeaponRegistry weapons;
    private ArmorManager armor;
    private ShrineManager shrines;
    private RecipeManager recipes;
    private TempBlocks tempBlocks;
    private Component prefix = Component.empty();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Combat.init(this);

        data = new DataStore(this);
        data.load();
        items = new RelicItems(this);
        cooldowns = new CooldownManager(this);
        weapons = new WeaponRegistry(this);
        armor = new ArmorManager(this);
        shrines = new ShrineManager(this);
        recipes = new RecipeManager(this);
        tempBlocks = new TempBlocks(this);

        loadPrefix();
        recipes.load();

        PluginManager pm = getServer().getPluginManager();
        AbilityListener abilityListener = new AbilityListener(this);
        pm.registerEvents(abilityListener, this);
        pm.registerEvents(new CombatListener(this), this);
        pm.registerEvents(new CraftListener(this), this);
        pm.registerEvents(new ProtectionListener(this), this);
        pm.registerEvents(new ShrineListener(this), this);
        pm.registerEvents(new PlayerListener(this, abilityListener), this);
        pm.registerEvents(armor, this);

        RelicCommand relicCommand = new RelicCommand(this);
        bind("relic", relicCommand);
        SmallCommands small = new SmallCommands(this);
        for (String name : new String[]{"ability1", "ability2", "trust", "untrust", "trusted"}) bind(name, small);

        getServer().getScheduler().runTaskTimer(this, () -> {
            weapons.tick();
            armor.tick();
        }, 20L, 10L);
        getServer().getScheduler().runTaskTimer(this, shrines::tick, 20L, 2L);
        getServer().getScheduler().runTask(this, shrines::spawnLoadedDisplays);

        getLogger().info("Relicforge enabled: " + RelicType.values().length + " relics, "
                + data.shrines().size() + " shrines.");
    }

    @Override
    public void onDisable() {
        if (shrines != null) shrines.shutdown();
        if (tempBlocks != null) tempBlocks.clearAll();
        if (armor != null) armor.revokeAll();
        if (recipes != null) recipes.unregisterAll();
        if (data != null) data.save();
    }

    private void bind(String name, org.bukkit.command.TabExecutor executor) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) {
            getLogger().warning("Command /" + name + " is missing from plugin.yml");
            return;
        }
        cmd.setExecutor(executor);
        cmd.setTabCompleter(executor);
    }

    public void reloadEverything() {
        reloadConfig();
        loadPrefix();
        recipes.load();
    }

    private void loadPrefix() {
        String raw = getConfig().getString("prefix", "<dark_gray>[</dark_gray><gradient:#C9A6FF:#7A3CFF>Relicforge</gradient><dark_gray>]</dark_gray> ");
        prefix = MiniMessage.miniMessage().deserialize(raw);
    }

    /** Whether only one copy of this relic may ever be awakened. */
    public boolean isUnique(RelicType type) {
        return getConfig().getBoolean("relics." + type.id() + ".unique", getConfig().getBoolean("unique-relics", true));
    }

    public Component prefix() { return prefix; }
    public DataStore data() { return data; }
    public RelicItems items() { return items; }
    public CooldownManager cooldowns() { return cooldowns; }
    public WeaponRegistry weapons() { return weapons; }
    public ArmorManager armor() { return armor; }
    public ShrineManager shrines() { return shrines; }
    public RecipeManager recipes() { return recipes; }
    public TempBlocks tempBlocks() { return tempBlocks; }
}
