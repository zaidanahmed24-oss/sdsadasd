package dev.relicforge;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Locale;

/**
 * Every relic in Relicforge. Weapons have a passive and two active abilities;
 * armor pieces have a passive and share the "Shrinebound" set bonus.
 */
public enum RelicType {

    // ---------------------------------------------------------------- weapons
    EMBERFANG("Emberfang", 0xFF6A1F, Material.NETHERITE_SWORD, Category.WEAPON, null,
            "Kindling", "Hits ignite foes. Every 4th hit erupts for bonus damage.",
            "Flare Dash", "Dash forward through enemies, scorching all you pass.",
            "Cinderfall", "A ring of fire detonates around you after a short fuse.",
            12, 35),

    TIDECALLER("Tidecaller", 0x2FB8C9, Material.TRIDENT, Category.WEAPON, null,
            "Undertow", "Dolphin's Grace and Conduit Power while held. +30% damage to wet foes.",
            "Surge", "Ride a wave forward, even on dry land, battering anyone in your wake.",
            "Maelstrom", "Summon a whirlpool that drags enemies inward and drowns them slowly.",
            10, 40),

    GALEHEART("Galeheart", 0xB8E6F0, Material.MACE, Category.WEAPON, null,
            "Featherfall", "You take no fall damage while holding Galeheart.",
            "Updraft", "Ride a column of wind high into the air. Perfect before a smash.",
            "Tempest Ring", "A burst of wind hurls every enemy away and lifts them off their feet.",
            20, 30),

    GRAVEMOURN("Gravemourn", 0x3FE0C5, Material.NETHERITE_HOE, Category.WEAPON, null,
            "Soul Tithe", "A heavy scythe. Heals you for 20% of the damage you deal.",
            "Reap", "Sweep a wide arc in front of you, healing for every soul struck.",
            "Wraithform", "Vanish into shadow. Your next strike within 5s deals heavy bonus damage.",
            14, 45),

    STORMPIERCER("Stormpiercer", 0xFFD93B, Material.NETHERITE_SWORD, Category.WEAPON, null,
            "Static", "Hits build charge. At 5 charges your next hit calls down lightning.",
            "Arc Lance", "Hurl lightning at your target that chains to up to 3 nearby enemies.",
            "Thunderhead", "A storm follows you, striking a nearby enemy every second.",
            15, 50),

    FROSTBIND("Frostbind", 0x8FD8FF, Material.NETHERITE_AXE, Category.WEAPON, null,
            "Rime", "Hits chill foes, freezing and slowing them.",
            "Glacier Lance", "Launch a spear of ice that pierces the first enemy it meets.",
            "Frozen Tomb", "Encase the enemy you look at in ice, rooting them in place.",
            12, 40),

    VOIDSTEP("Voidstep", 0xA64DFF, Material.NETHERITE_SWORD, Category.WEAPON, null,
            "Backstab", "+40% damage when striking an enemy from behind.",
            "Blink", "Tear through space to where you are looking.",
            "Rift Mark", "Mark a target. Use again within 8s to step out of the void behind them.",
            8, 30),

    THORNWHISPER("Thornwhisper", 0x5FD35F, Material.NETHERITE_SWORD, Category.WEAPON, null,
            "Overgrowth", "Slowly regenerate health while held.",
            "Bramble Volley", "Loose a fan of poisoned thorn arrows.",
            "Rootsnare", "Roots erupt around you, binding and wounding nearby enemies.",
            14, 35),

    // ------------------------------------------------------------------ armor
    WARDPLATE_HELM("Wardplate Helm", 0xE8C15A, Material.NETHERITE_HELMET, Category.ARMOR, EquipmentSlot.HEAD,
            "Clear Sight", "Night Vision and Water Breathing while worn.",
            null, null, null, null, 0, 0),

    WARDPLATE_CUIRASS("Wardplate Cuirass", 0xE8C15A, Material.NETHERITE_CHESTPLATE, Category.ARMOR, EquipmentSlot.CHEST,
            "Bulwark", "Take 12% less damage from every source.",
            null, null, null, null, 0, 0),

    WARDPLATE_GREAVES("Wardplate Greaves", 0xE8C15A, Material.NETHERITE_LEGGINGS, Category.ARMOR, EquipmentSlot.LEGS,
            "Swiftstride", "Speed I and Haste I while worn.",
            null, null, null, null, 0, 0),

    WARDPLATE_TREADS("Wardplate Treads", 0xE8C15A, Material.NETHERITE_BOOTS, Category.ARMOR, EquipmentSlot.FEET,
            "Skyward", "No fall damage. Press jump in mid-air to double jump.",
            null, null, null, null, 0, 0);

    public enum Category { WEAPON, ARMOR }

    private final String displayName;
    private final TextColor color;
    private final Material material;
    private final Category category;
    private final EquipmentSlot slot;
    private final String passiveName, passiveDesc;
    private final String ability1Name, ability1Desc;
    private final String ability2Name, ability2Desc;
    private final int defaultCooldown1, defaultCooldown2;

    RelicType(String displayName, int color, Material material, Category category, EquipmentSlot slot,
              String passiveName, String passiveDesc,
              String ability1Name, String ability1Desc,
              String ability2Name, String ability2Desc,
              int defaultCooldown1, int defaultCooldown2) {
        this.displayName = displayName;
        this.color = TextColor.color(color);
        this.material = material;
        this.category = category;
        this.slot = slot;
        this.passiveName = passiveName;
        this.passiveDesc = passiveDesc;
        this.ability1Name = ability1Name;
        this.ability1Desc = ability1Desc;
        this.ability2Name = ability2Name;
        this.ability2Desc = ability2Desc;
        this.defaultCooldown1 = defaultCooldown1;
        this.defaultCooldown2 = defaultCooldown2;
    }

    /** Lower-case id used in config files, commands and texture names, e.g. "emberfang". */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static RelicType fromId(String id) {
        if (id == null) return null;
        try {
            return valueOf(id.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public String displayName() { return displayName; }
    public TextColor color() { return color; }
    public Material material() { return material; }
    public Category category() { return category; }
    public EquipmentSlot slot() { return slot; }
    public boolean isWeapon() { return category == Category.WEAPON; }
    public boolean isArmor() { return category == Category.ARMOR; }
    public String passiveName() { return passiveName; }
    public String passiveDesc() { return passiveDesc; }
    public String ability1Name() { return ability1Name; }
    public String ability1Desc() { return ability1Desc; }
    public String ability2Name() { return ability2Name; }
    public String ability2Desc() { return ability2Desc; }
    public int defaultCooldown1() { return defaultCooldown1; }
    public int defaultCooldown2() { return defaultCooldown2; }
}
