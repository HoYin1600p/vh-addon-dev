package com.radimous.vhaddondev;

import com.radimous.vhaddondev.tasks.configs.removeitems.Altar;
import com.radimous.vhaddondev.tasks.configs.removeitems.Antiques;
import com.radimous.vhaddondev.tasks.configs.removeitems.Enchantments;
import com.radimous.vhaddondev.tasks.configs.removeitems.LootTables;
import com.radimous.vhaddondev.tasks.configs.removeitems.Paxel;
import com.radimous.vhaddondev.tasks.configs.removeitems.Pulverizing;
import com.radimous.vhaddondev.tasks.configs.removeitems.Quests;
import com.radimous.vhaddondev.tasks.configs.removeitems.RemoveUtil;
import com.radimous.vhaddondev.tasks.configs.removeitems.SanitizeResult;
import com.radimous.vhaddondev.tasks.configs.removeitems.Spirit;
import com.radimous.vhaddondev.tasks.configs.removeitems.ShopPedestal;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SanitizersTest {
    private static final Set<String> DEFAULT_ALLOWED = Set.of("minecraft", "the_vault");

    @Test
    void removeUtilHandlesTagsColonsAndShorthands() {
        assertFalse(RemoveUtil.isModdedItem("emerald", DEFAULT_ALLOWED));
        assertFalse(RemoveUtil.isModdedItem("minecraft:stone", DEFAULT_ALLOWED));
        assertFalse(RemoveUtil.isModdedItem("the_vault:vault_gold", DEFAULT_ALLOWED));
        assertFalse(RemoveUtil.isModdedItem("#minecraft:logs", DEFAULT_ALLOWED));
        assertFalse(RemoveUtil.isModdedItem("#the_vault:custom", DEFAULT_ALLOWED));

        assertTrue(RemoveUtil.isModdedItem("sophisticatedbackpacks:backpack", DEFAULT_ALLOWED));
        assertTrue(RemoveUtil.isModdedItem("#decorative_blocks:beams", DEFAULT_ALLOWED));
        assertTrue(RemoveUtil.isModdedItem("a:b:c", DEFAULT_ALLOWED));
        assertTrue(RemoveUtil.isModdedItem(":broken", DEFAULT_ALLOWED));

        assertFalse(RemoveUtil.isModdedTag("forge:dyes", DEFAULT_ALLOWED));
        assertFalse(RemoveUtil.isModdedTag("#forge:ingots", DEFAULT_ALLOWED));
        assertFalse(RemoveUtil.isModdedTag("minecraft:leaves", DEFAULT_ALLOWED));
        assertTrue(RemoveUtil.isModdedTag("decorative_blocks:beams", DEFAULT_ALLOWED));
    }

    @Test
    void altarHandlesRegularVh3WithoutExoticLevels(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("vault_altar_ingredients.json");
        String regularJson = """
                {
                  "LEVELS": {
                    "0": {
                      "resource": [
                        {
                          "value": {
                            "items": [
                              {"item": "minecraft:dirt"},
                              {"item": "regions_unexplored:forest_dirt"}
                            ],
                            "amount": {"min": 1, "max": 4},
                            "scale": 1.0
                          },
                          "weight": 1
                        },
                        {
                          "value": {
                            "items": [
                              {"item": "create:zinc_ingot"}
                            ],
                            "amount": {"min": 1, "max": 2},
                            "scale": 1.0
                          },
                          "weight": 1
                        }
                      ]
                    }
                  }
                }
                """;
        Files.writeString(file, regularJson, StandardCharsets.UTF_8);

        SanitizeResult res = Altar.removeModded(file, DEFAULT_ALLOWED);
        assertTrue(res.existed());
        assertTrue(res.warnings().isEmpty());
        assertEquals(3, res.removedCount()); // 2 modded items + 1 emptied non-tag entry dropped

        JSONObject parsed = new JSONObject(Files.readString(file, StandardCharsets.UTF_8));
        JSONArray resource = parsed.getJSONObject("LEVELS").getJSONObject("0").getJSONArray("resource");
        assertEquals(1, resource.length());
        JSONArray keptItems = resource.getJSONObject(0).getJSONObject("value").getJSONArray("items");
        assertEquals(1, keptItems.length());
        assertEquals("minecraft:dirt", keptItems.getJSONObject(0).getString("item"));
    }

    @Test
    void altarHandlesRemastered2203ExoticLevelsTagsAndExcludes(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("vault_altar_ingredients.json");
        String remasteredJson = """
                {
                  "LEVELS": {
                    "0": {
                      "resource": [
                        {"value": {"items": [{"item": "minecraft:stone"}]}, "weight": 1}
                      ]
                    }
                  },
                  "EXOTIC_LEVELS": {
                    "10": {
                      "resource": [
                        {
                          "value": {
                            "items": [],
                            "tags": ["minecraft:logs", "forge:dyes", "decorative_blocks:custom"],
                            "exclude": ["#minecraft:warped_stems", "#decorative_blocks:beams", "mekanism:dust_sulfur"]
                          },
                          "weight": 10
                        }
                      ],
                      "farmable": [
                        {
                          "value": {
                            "items": [{"item": "the_vault:velara_leaves"}, {"item": "twigs:bamboo_leaves"}],
                            "tags": ["minecraft:leaves"]
                          },
                          "weight": 24
                        }
                      ]
                    }
                  }
                }
                """;
        Files.writeString(file, remasteredJson, StandardCharsets.UTF_8);

        SanitizeResult res = Altar.removeModded(file, DEFAULT_ALLOWED);
        assertEquals(4, res.removedCount()); // decorative_blocks:custom tag, #decorative_blocks:beams, mekanism:dust_sulfur, twigs:bamboo_leaves

        JSONObject parsed = new JSONObject(Files.readString(file, StandardCharsets.UTF_8));
        JSONObject exoticRes = parsed.getJSONObject("EXOTIC_LEVELS")
                .getJSONObject("10").getJSONArray("resource").getJSONObject(0).getJSONObject("value");
        assertEquals(2, exoticRes.getJSONArray("tags").length());
        assertEquals("minecraft:logs", exoticRes.getJSONArray("tags").getString(0));
        assertEquals("forge:dyes", exoticRes.getJSONArray("tags").getString(1));
        assertEquals(1, exoticRes.getJSONArray("exclude").length());
        assertEquals("#minecraft:warped_stems", exoticRes.getJSONArray("exclude").getString(0));

        // Tag-only entry whose tags are all modded (no items field) must be dropped
        Path tagOnlyModded = dir.resolve("altar_tag_only_modded.json");
        Files.writeString(tagOnlyModded, """
                {
                  "LEVELS": {
                    "0": {
                      "resource": [
                        {"value": {"items": [{"item": "minecraft:stone"}]}, "weight": 1},
                        {"value": {"tags": ["mekanism:ores"]}, "weight": 1}
                      ]
                    }
                  }
                }
                """, StandardCharsets.UTF_8);
        SanitizeResult tagOnlyRes = Altar.removeModded(tagOnlyModded, DEFAULT_ALLOWED);
        assertEquals(2, tagOnlyRes.removedCount()); // 1 modded tag + 1 emptied tag-only entry dropped
        JSONArray resArr = new JSONObject(Files.readString(tagOnlyModded, StandardCharsets.UTF_8))
                .getJSONObject("LEVELS").getJSONObject("0").getJSONArray("resource");
        assertEquals(1, resArr.length());
    }

    @Test
    void shopPedestalFiltersOffersCurrenciesAndGuardsEmptyPools(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("shop_pedestal.json");
        String json = """
                {
                  "LEVELS": [
                    {
                      "MIN_LEVEL": 0,
                      "TRADE_POOL": [
                        {"value": {"OFFER": {"item": "the_vault:plain_burger"}, "CURRENCY": "the_vault:vault_gold", "MIN_COST": 1, "MAX_COST": 1}, "weight": 10},
                        {"value": {"OFFER": {"item": "sophisticatedbackpacks:iron_backpack"}, "CURRENCY": "the_vault:vault_gold", "MIN_COST": 8, "MAX_COST": 12}, "weight": 5},
                        {"value": {"OFFER": {"item": "minecraft:apple"}, "CURRENCY": "create:brass_ingot", "MIN_COST": 1, "MAX_COST": 2}, "weight": 5}
                      ]
                    },
                    {
                      "MIN_LEVEL": 30,
                      "TRADE_POOL": [
                        {"value": {"OFFER": {"item": "sophisticatedbackpacks:gold_backpack"}, "CURRENCY": "the_vault:vault_gold", "MIN_COST": 10, "MAX_COST": 15}, "weight": 5}
                      ]
                    }
                  ]
                }
                """;
        Files.writeString(file, json, StandardCharsets.UTF_8);

        SanitizeResult res = ShopPedestal.removeModded(file, DEFAULT_ALLOWED);
        assertEquals(3, res.removedCount());
        assertEquals(1, res.warnings().size()); // dropped empty tier 30

        JSONObject parsed = new JSONObject(Files.readString(file, StandardCharsets.UTF_8));
        assertEquals(1, parsed.getJSONArray("LEVELS").length());
        assertEquals(1, parsed.getJSONArray("LEVELS").getJSONObject(0).getJSONArray("TRADE_POOL").length());

        // Also verify all-empty tiers fallback
        Path allModded = dir.resolve("all_modded_shop.json");
        Files.writeString(allModded, """
                {
                  "LEVELS": [
                    {
                      "MIN_LEVEL": 0,
                      "TRADE_POOL": [
                        {"value": {"OFFER": {"item": "sophisticatedbackpacks:backpack"}, "CURRENCY": "the_vault:vault_gold", "MIN_COST": 1, "MAX_COST": 2}, "weight": 1}
                      ]
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);
        SanitizeResult fallbackRes = ShopPedestal.removeModded(allModded, DEFAULT_ALLOWED);
        assertFalse(fallbackRes.warnings().isEmpty());
        JSONObject fallbackParsed = new JSONObject(Files.readString(allModded, StandardCharsets.UTF_8));
        assertEquals(1, fallbackParsed.getJSONArray("LEVELS").length());
        assertEquals(1, fallbackParsed.getJSONArray("LEVELS").getJSONObject(0).getJSONArray("TRADE_POOL").length());
    }

    @Test
    void questsAntiquesEnchantmentsPaxelSpiritPulverizingLootTables(@TempDir Path dir) throws Exception {
        // Quests (regular + remastered legacyQuests)
        Path questFile = dir.resolve("quests.json");
        Files.writeString(questFile, """
                {
                  "quests": [
                    {"id": "shard_pouch", "reward": {"items": [{"item": "sophisticatedbackpacks:backpack", "amount": 1}, {"item": "the_vault:shard_pouch", "amount": 1}], "vaultExp": 0}}
                  ],
                  "legacyQuests": [
                    {"id": "old", "reward": {"items": [{"item": "sophisticatedbackpacks:pickup_upgrade", "amount": 1}], "vaultExp": 0}}
                  ]
                }
                """, StandardCharsets.UTF_8);
        assertEquals(2, Quests.removeModded(questFile, "quest/quests.json", DEFAULT_ALLOWED).removedCount());
        JSONObject qOut = new JSONObject(Files.readString(questFile, StandardCharsets.UTF_8));
        assertEquals(1, qOut.getJSONArray("quests").getJSONObject(0).getJSONObject("reward").getJSONArray("items").length());
        assertEquals(0, qOut.getJSONArray("legacyQuests").getJSONObject(0).getJSONObject("reward").getJSONArray("items").length());

        // Antiques
        Path antiquesFile = dir.resolve("antiques.json");
        Files.writeString(antiquesFile, """
                {
                  "antiques": {
                    "the_vault:compressed_cube": {
                      "reward": {
                        "results": [
                          {"item": {"item": "compressium:gold_2"}, "weight": 1.0},
                          {"item": {"item": "minecraft:netherite_block"}, "weight": 1.0}
                        ]
                      }
                    }
                  }
                }
                """, StandardCharsets.UTF_8);
        assertEquals(1, Antiques.removeModded(antiquesFile, DEFAULT_ALLOWED).removedCount());

        // Enchantments
        Path enchFile = dir.resolve("gear_enchantment.json");
        Files.writeString(enchFile, """
                {
                  "costs": {
                    "protection": {"items": [{"id": "emerald", "count": 5}, {"id": "create:brass_ingot", "count": 1}], "levels": 1},
                    "supplementaries:stasis": {"items": [{"id": "emerald", "count": 5}], "levels": 1},
                    "create:capacity": {"items": [{"id": "emerald", "count": 5}], "levels": 1}
                  }
                }
                """, StandardCharsets.UTF_8);
        assertEquals(3, Enchantments.removeModded(enchFile, DEFAULT_ALLOWED).removedCount());
        JSONObject eOut = new JSONObject(Files.readString(enchFile, StandardCharsets.UTF_8)).getJSONObject("costs");
        assertTrue(eOut.has("protection"));
        assertFalse(eOut.has("supplementaries:stasis"));
        assertEquals(1, eOut.getJSONObject("protection").getJSONArray("items").length());

        // Paxel
        Path paxelFile = dir.resolve("paxel.json");
        Files.writeString(paxelFile, """
                {
                  "PULVERIZING_MAP": {
                    "minecraft:moss_block": {"item": {"item": "mekanism:bio_fuel", "amount": 1}, "probability": 1.0},
                    "minecraft:cobblestone": {"item": {"item": "minecraft:gravel", "amount": 1}, "probability": 1.0}
                  },
                  "TIER_VALUES": {
                    "the_vault:vault_pickaxe": {"BASE_REPAIR_SLOTS": 3},
                    "other_mod:pickaxe": {"BASE_REPAIR_SLOTS": 3}
                  }
                }
                """, StandardCharsets.UTF_8);
        assertEquals(2, Paxel.removeModded(paxelFile, DEFAULT_ALLOWED).removedCount());

        // Spirit
        Path spiritFile = dir.resolve("spirit.json");
        Files.writeString(spiritFile, """
                {
                  "levelCosts": [
                    {
                      "minLevel": 0,
                      "item": "mod:coin",
                      "itemCost": [
                        [{"item": "sophisticatedbackpacks:iron_backpack"}, 1],
                        [{"item": "the_vault:vault_map"}, 5]
                      ]
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);
        SanitizeResult spiritRes = Spirit.removeModded(spiritFile, DEFAULT_ALLOWED);
        assertEquals(2, spiritRes.removedCount());
        assertEquals(1, spiritRes.warnings().size());
        JSONObject sOut = new JSONObject(Files.readString(spiritFile, StandardCharsets.UTF_8))
                .getJSONArray("levelCosts").getJSONObject(0);
        assertEquals("the_vault:vault_gold", sOut.getString("item"));
        assertEquals(1, sOut.getJSONArray("itemCost").length());

        // Tool Pulverizing
        Path pulvFile = dir.resolve("pulverizing.json");
        Files.writeString(pulvFile, """
                {
                  "loot": {
                    "compressium:cobblestone_1": [{"pool": [{"weight": 1, "item": {"id": "compressium:gravel_1"}}]}],
                    "minecraft:obsidian": [{"pool": [{"weight": 1, "item": {"id": "create:powdered_obsidian"}}]}],
                    "minecraft:cobblestone": [{"pool": [{"weight": 1, "item": {"id": "minecraft:gravel"}}]}]
                  }
                }
                """, StandardCharsets.UTF_8);
        assertTrue(Pulverizing.removeModded(pulvFile, DEFAULT_ALLOWED).removedCount() >= 2);
        JSONObject pOut = new JSONObject(Files.readString(pulvFile, StandardCharsets.UTF_8)).getJSONObject("loot");
        assertTrue(pOut.has("minecraft:cobblestone"));
        assertFalse(pOut.has("compressium:cobblestone_1"));
        assertFalse(pOut.has("minecraft:obsidian"));

        // Loot Tables (nested pools like enigma_chest_0.json)
        Path lootFile = dir.resolve("enigma_chest_0.json");
        Files.writeString(lootFile, """
                {
                  "entries": [
                    {
                      "pool": [
                        {
                          "weight": 70,
                          "pool": [
                            {"weight": 7, "item": {"id": "minecraft:netherite_ingot"}},
                            {"weight": 7, "item": {"id": "easy_villagers:villager"}}
                          ]
                        },
                        {
                          "weight": 5,
                          "pool": [
                            {"weight": 1, "item": {"id": "quark:pickarang"}}
                          ]
                        }
                      ]
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);
        assertTrue(LootTables.removeModded(lootFile, "enigma_chest_0.json", DEFAULT_ALLOWED).removedCount() >= 2);
        JSONArray topPool = new JSONObject(Files.readString(lootFile, StandardCharsets.UTF_8))
                .getJSONArray("entries").getJSONObject(0).getJSONArray("pool");
        assertEquals(1, topPool.length());
        assertEquals(1, topPool.getJSONObject(0).getJSONArray("pool").length());
    }
}
