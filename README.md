# Relicforge

Legendary relic weapons and armor for SMP servers. Craft a **Shrine**, craft a **Dormant Relic**, then hold the
Shrine through a server-wide **Awakening** ritual while everyone else tries to stop you.

![Relicforge textures](preview.png)

**Requires:** Paper 1.21.4 or newer, Java 21. Players need the included resource pack for the custom textures
(without it, relics still work and just look like their base netherite items).

---

## How it works

1. **Craft a Relic Core** (the shared ingredient for every relic).
2. **Craft a Shrine Core** and place it. The whole server gets an announcement with a sound sequence.
3. **Build the Shrine:** four pillars of Crying Obsidian, 2 blocks tall, placed 2 blocks diagonally from the
   core (at x±2, z±2). Right-click the core to see missing pillar blocks highlighted in red.
4. **Craft a Dormant Relic** with its recipe (see the recipe book or `recipes.yml`).
5. **Right-click the Shrine Core with the Dormant Relic** to begin the Awakening:
   * Everyone sees a boss bar, the Shrine's coordinates and a beam of light.
   * The ritual lasts 5 minutes by default.
   * It **fails** if the channeler dies, logs out, wanders more than 15 blocks away, or **any pillar is broken**.
     The Dormant Relic then drops at the Shrine for anyone to grab.
6. Survive the timer and the relic awakens in your hands. By default each relic can only exist **once** per server.

```
 P . . . P        P = pillar (2 tall)
 . . . . .        C = Shrine Core
 . . C . .
 . . . . .
 P . . . P
```

## Weapons

Right-click = ability 1. Sneak + right-click = ability 2. Cooldowns show on the action bar.
You can also use `/ability1` and `/ability2` (handy with keybind mods).

| Relic | Base | Passive | Right-click | Sneak + Right-click |
|---|---|---|---|---|
| **Emberfang** | Sword | *Kindling*: ignite on hit, every 4th hit erupts for +4 damage | *Flare Dash* (12s): dash forward scorching everyone you pass | *Cinderfall* (35s): a fire ring collapses then detonates (10 dmg, knockback) |
| **Tidecaller** | Trident | *Undertow*: Dolphin's Grace + Conduit Power, +30% damage to wet targets | *Surge* (10s): ride a wave forward, even on land | *Maelstrom* (40s): 4s whirlpool that drags enemies in and drains them |
| **Galeheart** | Mace | *Featherfall*: no fall damage | *Updraft* (20s): launch high into the air, set up a mace smash | *Tempest Ring* (30s): blast all nearby enemies away and up |
| **Gravemourn** | Scythe | *Soul Tithe*: 20% lifesteal, heavy damage | *Reap* (14s): 120° sweep, heals per enemy hit | *Wraithform* (45s): invisibility + speed, next hit deals +8 |
| **Stormpiercer** | Sword | *Static*: every 6th hit calls lightning for +5 | *Arc Lance* (15s): lightning on your target, chains to 3 more | *Thunderhead* (50s): a storm cloud strikes a nearby enemy every second for 6s |
| **Frostbind** | Axe | *Rime*: hits freeze and slow | *Glacier Lance* (12s): an ice spear that pierces the first enemy | *Frozen Tomb* (40s): encase your target in ice, rooting them |
| **Voidstep** | Sword | *Backstab*: +40% damage from behind | *Blink* (8s): teleport up to 10 blocks where you look | *Rift Mark* (30s): mark a target, use again within 8s to appear behind them |
| **Thornwhisper** | Sword | *Overgrowth*: slowly regenerate while held | *Bramble Volley* (14s): five poisoned thorn arrows | *Rootsnare* (35s): roots bind and wound every enemy within 7 blocks |

## Wardplate armor

| Piece | Passive |
|---|---|
| Wardplate Helm | Night Vision + Water Breathing |
| Wardplate Cuirass | Take 12% less damage |
| Wardplate Greaves | Speed I + Haste I |
| Wardplate Treads | No fall damage, double jump |
| **Full set: Shrinebound** | Survive a lethal hit at 2 hearts with Resistance II + Regeneration II (5 min cooldown). Ability cooldowns 15% shorter. |

## Recipes

All recipes are 3x3 crafting-table recipes, show in the recipe book, and can be changed in `recipes.yml`.

| Item | Ingredients (besides 1 Relic Core in the centre) |
|---|---|
| Relic Core | 4 Diamond Blocks, 4 Echo Shards, 1 Nether Star |
| Shrine Core | 4 Crying Obsidian, 4 Amethyst Blocks, 1 Lodestone |
| Emberfang | Netherite Sword, 4 Blaze Rods, 2 Fire Charges, Ghast Tear |
| Tidecaller | Trident, 4 Nautilus Shells, 2 Prismarine Crystals, Conduit |
| Galeheart | Mace, 4 Breeze Rods, 3 Wind Charges |
| Gravemourn | Netherite Hoe, 4 Sculk Catalysts, 2 Wither Skeleton Skulls, Echo Shard |
| Stormpiercer | Netherite Sword, 4 Lightning Rods, 2 Copper Bulbs, Ominous Trial Key |
| Frostbind | Netherite Axe, 4 Blue Ice, 2 Diamond Blocks, Powder Snow Bucket |
| Voidstep | Netherite Sword, 4 Eyes of Ender, 2 Dragon's Breath, Shulker Shell |
| Thornwhisper | Netherite Sword, 4 Spore Blossoms, 2 Golden Apples, Pitcher Plant |
| Wardplate pieces | Matching netherite piece, 4 Gold Blocks, 2 Diamond Blocks + Turtle Helmet / Totem of Undying / Rabbit's Foot / Phantom Membrane |

## Commands

| Command | Who | What |
|---|---|---|
| `/relic list` | everyone | Which relics are claimed and by whom |
| `/relic info <relic>` | everyone | Abilities and cooldowns |
| `/trust <player>` / `/untrust <player>` / `/trusted` | everyone | Your abilities never hit trusted players or their pets |
| `/ability1`, `/ability2` | everyone | Use abilities by command |
| `/relic give <player> <relic\|all> [dormant]` | admin | Give relics |
| `/relic core <player> [n]`, `/relic shrinecore <player> [n]` | admin | Give crafting items |
| `/relic reset <relic\|all>` | admin | Mark a relic unclaimed so it can be crafted again |
| `/relic shrines` | admin | List every Shrine |
| `/relic reload` | admin | Reload `config.yml` and `recipes.yml` |

Permissions: `relicforge.admin` (default op), `relicforge.use` (default everyone).

## Configuration

`config.yml` lets you change cooldowns, a global damage multiplier, ritual length and radius, pillar block and
height, whether relics are unique, disabled worlds, and every announcement message (MiniMessage format, so
gradients and colors work).

## Installing

1. Download `Relicforge-x.y.z.jar` from the latest build (Actions tab) or Release and put it in `plugins/`.
2. Host `Relicforge-ResourcePack.zip` somewhere with a direct download link, then in `server.properties`:
   ```
   resource-pack=https://your-link/Relicforge-ResourcePack.zip
   resource-pack-sha1=<contents of Relicforge-ResourcePack.sha1>
   require-resource-pack=true
   ```
3. Restart the server.

## Building from source

```
mvn package
```
The jar ends up in `target/`. Every push to GitHub also builds the jar and zips the resource pack automatically
(see `.github/workflows/build.yml`). Push a tag like `v1.0.0` to publish a GitHub Release.

The textures were drawn with `tools/draw_textures.py` (Python + Pillow). Edit the textures directly in
`resourcepack/assets/relicforge/textures/item/` or tweak and re-run the script.

## License

MIT. See `LICENSE`.
