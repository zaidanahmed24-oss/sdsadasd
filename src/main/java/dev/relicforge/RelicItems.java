package dev.relicforge;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Builds and identifies every custom item. Items are tagged with persistent data so
 * renaming them in an anvil (which is blocked anyway) can never turn a normal item into a relic.
 */
public final class RelicItems {

    public enum Kind { AWAKENED, DORMANT, RELIC_CORE, SHRINE_CORE }

    public static final String NAMESPACE = "relicforge";
    private static final TextColor GRAY = NamedTextColor.GRAY;
    private static final TextColor DARK = NamedTextColor.DARK_GRAY;

    private final RelicforgePlugin plugin;
    private final NamespacedKey keyKind;
    private final NamespacedKey keyRelic;
    private final NamespacedKey keyInstance;

    public RelicItems(RelicforgePlugin plugin) {
        this.plugin = plugin;
        this.keyKind = new NamespacedKey(plugin, "kind");
        this.keyRelic = new NamespacedKey(plugin, "relic");
        this.keyInstance = new NamespacedKey(plugin, "instance");
    }

    // ------------------------------------------------------------- builders

    /** The finished, usable legendary. */
    public ItemStack awakened(RelicType type) {
        ItemStack item = new ItemStack(type.material());
        ItemMeta meta = item.getItemMeta();

        meta.displayName(plain(type.displayName(), type.color()).decorate(TextDecoration.BOLD));
        meta.setItemModel(model(type.id()));
        meta.setUnbreakable(true);
        meta.setEnchantmentGlintOverride(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ARMOR_TRIM);

        if (meta instanceof ArmorMeta armorMeta) {
            armorMeta.setTrim(new ArmorTrim(TrimMaterial.GOLD, TrimPattern.SILENCE));
        }
        if (type == RelicType.GRAVEMOURN) {
            // A hoe normally hits for 1. Give the scythe axe-like damage and speed.
            meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
                    new NamespacedKey(plugin, "gravemourn_damage"), 9.0,
                    AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
            meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                    new NamespacedKey(plugin, "gravemourn_speed"), -3.0,
                    AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        }

        List<Component> lore = new ArrayList<>();
        lore.add(plain(type.isWeapon() ? "Legendary Relic Weapon" : "Legendary Relic Armor", DARK)
                .decorate(TextDecoration.ITALIC));
        lore.add(Component.empty());
        lore.add(plain("Passive: ", type.color()).append(plain(type.passiveName(), NamedTextColor.WHITE)));
        lore.add(plain("  " + type.passiveDesc(), GRAY));

        if (type.isWeapon()) {
            lore.add(Component.empty());
            lore.add(plain("[Right-click] ", NamedTextColor.YELLOW)
                    .append(plain(type.ability1Name(), NamedTextColor.WHITE))
                    .append(plain("  " + plugin.cooldowns().baseCooldown(type, 1) + "s", DARK)));
            lore.add(plain("  " + type.ability1Desc(), GRAY));
            lore.add(plain("[Sneak + Right-click] ", NamedTextColor.YELLOW)
                    .append(plain(type.ability2Name(), NamedTextColor.WHITE))
                    .append(plain("  " + plugin.cooldowns().baseCooldown(type, 2) + "s", DARK)));
            lore.add(plain("  " + type.ability2Desc(), GRAY));
        } else {
            lore.add(Component.empty());
            lore.add(plain("Set Bonus (4/4): ", NamedTextColor.GOLD).append(plain("Shrinebound", NamedTextColor.WHITE)));
            lore.add(plain("  Lethal damage leaves you at 2 hearts and heals you instead.", GRAY));
            lore.add(plain("  Relic ability cooldowns are 15% shorter.", GRAY));
        }
        meta.lore(lore);

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(keyKind, PersistentDataType.STRING, Kind.AWAKENED.name());
        pdc.set(keyRelic, PersistentDataType.STRING, type.id());
        pdc.set(keyInstance, PersistentDataType.STRING, UUID.randomUUID().toString());

        item.setItemMeta(meta);
        return item;
    }

    /** The crafted, sealed form of a relic. It must be awakened at a Shrine. */
    public ItemStack dormant(RelicType type) {
        ItemStack item = new ItemStack(Material.ECHO_SHARD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain("Dormant " + type.displayName(), type.color()));
        meta.setItemModel(model("dormant_" + type.id()));
        meta.setMaxStackSize(1);
        meta.setEnchantmentGlintOverride(true);
        meta.lore(List.of(
                plain("A sealed relic, humming faintly.", DARK).decorate(TextDecoration.ITALIC),
                Component.empty(),
                plain("Bring it to a Shrine and right-click", GRAY),
                plain("the Shrine Core to begin the Awakening.", GRAY),
                Component.empty(),
                plain("The ritual is announced to the whole server.", NamedTextColor.RED)
        ));
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(keyKind, PersistentDataType.STRING, Kind.DORMANT.name());
        pdc.set(keyRelic, PersistentDataType.STRING, type.id());
        item.setItemMeta(meta);
        return item;
    }

    /** Crafting ingredient shared by every relic recipe. */
    public ItemStack relicCore() {
        ItemStack item = new ItemStack(Material.HEART_OF_THE_SEA);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain("Relic Core", TextColor.color(0xF2E28B)));
        meta.setItemModel(model("relic_core"));
        meta.setEnchantmentGlintOverride(true);
        meta.lore(List.of(
                plain("Condensed power, waiting for a shape.", DARK).decorate(TextDecoration.ITALIC),
                plain("Used to craft every Dormant Relic.", GRAY)
        ));
        meta.getPersistentDataContainer().set(keyKind, PersistentDataType.STRING, Kind.RELIC_CORE.name());
        item.setItemMeta(meta);
        return item;
    }

    /** Placeable centrepiece of a Shrine. */
    public ItemStack shrineCore() {
        ItemStack item = new ItemStack(Material.LODESTONE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain("Shrine Core", TextColor.color(0xC9A6FF)));
        meta.setItemModel(model("shrine_core"));
        meta.setEnchantmentGlintOverride(true);
        int pillarHeight = plugin.getConfig().getInt("shrine.pillar-height", 2);
        String pillarBlock = plugin.getConfig().getString("shrine.pillar-block", "CRYING_OBSIDIAN");
        List<Component> lore = new ArrayList<>();
        lore.add(plain("The heart of an altar.", DARK).decorate(TextDecoration.ITALIC));
        lore.add(Component.empty());
        lore.add(plain("Place it, then build 4 pillars", GRAY));
        if (pillarHeight > 0) {
            lore.add(plain(pillarHeight + " blocks tall of " + pretty(pillarBlock), GRAY));
            lore.add(plain("2 blocks diagonally from each corner.", GRAY));
        }
        meta.lore(lore);
        meta.getPersistentDataContainer().set(keyKind, PersistentDataType.STRING, Kind.SHRINE_CORE.name());
        item.setItemMeta(meta);
        return item;
    }

    // -------------------------------------------------------------- readers

    public Kind kindOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        String raw = item.getItemMeta().getPersistentDataContainer().get(keyKind, PersistentDataType.STRING);
        if (raw == null) return null;
        try {
            return Kind.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public RelicType relicOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        return RelicType.fromId(item.getItemMeta().getPersistentDataContainer().get(keyRelic, PersistentDataType.STRING));
    }

    /** Returns the relic type only if the item is an awakened (usable) relic. */
    public RelicType awakenedRelic(ItemStack item) {
        return kindOf(item) == Kind.AWAKENED ? relicOf(item) : null;
    }

    public RelicType dormantRelic(ItemStack item) {
        return kindOf(item) == Kind.DORMANT ? relicOf(item) : null;
    }

    public boolean isCustom(ItemStack item) {
        return kindOf(item) != null;
    }

    // -------------------------------------------------------------- helpers

    private static NamespacedKey model(String path) {
        return new NamespacedKey(NAMESPACE, path);
    }

    private static Component plain(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private static String pretty(String materialName) {
        String[] parts = materialName.toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }
}
