package com.radimous.vhaddondev;

import com.sun.net.httpserver.HttpServer;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class VhAddonDevPluginFunctionalTest {

    @Test
    void endToEndRemasteredZipSanitizeCleanStaleAndConfigCache(@TempDir Path projectDir) throws Exception {
        Path packZip = projectDir.resolve("fixture-remastered.zip");
        createRemasteredFixtureZip(packZip);

        // Seed stale VH file and an unrelated Forge config in run/config
        Path runConfig = projectDir.resolve("run/config");
        Files.createDirectories(runConfig.resolve("the_vault"));
        Files.writeString(runConfig.resolve("the_vault/stale_old_version.json"), "{}", StandardCharsets.UTF_8);
        Files.writeString(runConfig.resolve("forge-client.toml"), "keep = true\n", StandardCharsets.UTF_8);

        Files.writeString(projectDir.resolve("settings.gradle"), "rootProject.name = 'test-vh-addon'\n", StandardCharsets.UTF_8);
        Files.writeString(projectDir.resolve("build.gradle"), """
                plugins {
                    id 'com.radimous.vh-addon-dev'
                }
                vhaddon {
                    localConfigSource = '%s'
                    configDestinations = ['run']
                    moddedConfigDestinations = ['run-datagen']
                }
                """.formatted(packZip.toAbsolutePath().toString().replace("\\", "\\\\")), StandardCharsets.UTF_8);

        // Run with --configuration-cache enabled to prove configuration-cache compatibility
        BuildResult result = GradleRunner.create()
                .withProjectDir(projectDir.toFile())
                .withPluginClasspath()
                .withArguments("updateVaultConfigs", "--configuration-cache", "--stacktrace")
                .build();

        assertEquals(TaskOutcome.SUCCESS, result.task(":updateVaultConfigs").getOutcome());

        // Second identical invocation must reuse the stored Gradle configuration cache
        BuildResult secondRun = GradleRunner.create()
                .withProjectDir(projectDir.toFile())
                .withPluginClasspath()
                .withArguments("updateVaultConfigs", "--configuration-cache")
                .build();
        assertEquals(TaskOutcome.SUCCESS, secondRun.task(":updateVaultConfigs").getOutcome());
        assertTrue(secondRun.getOutput().contains("Reusing configuration cache"),
                "Expected configuration cache reuse on second run:\n" + secondRun.getOutput());

        // Stale VH file cleaned, Forge config preserved
        assertFalse(Files.exists(runConfig.resolve("the_vault/stale_old_version.json")));
        assertTrue(Files.exists(runConfig.resolve("forge-client.toml")));

        // Sanitized run/ has modded items removed from shop_pedestal, quests, lang quests, antiques, pulverizing, loot_tables
        JSONObject shop = new JSONObject(Files.readString(runConfig.resolve("the_vault/shop_pedestal.json"), StandardCharsets.UTF_8));
        assertEquals(1, shop.getJSONArray("LEVELS").getJSONObject(0).getJSONArray("TRADE_POOL").length());

        JSONObject quests = new JSONObject(Files.readString(runConfig.resolve("the_vault/quest/quests.json"), StandardCharsets.UTF_8));
        assertEquals(0, quests.getJSONArray("quests").getJSONObject(0).getJSONObject("reward").getJSONArray("items").length());

        JSONObject deQuests = new JSONObject(Files.readString(runConfig.resolve("the_vault/lang/de_de/quest/quests.json"), StandardCharsets.UTF_8));
        assertEquals(0, deQuests.getJSONArray("quests").getJSONObject(0).getJSONObject("reward").getJSONArray("items").length());

        // Unsanitized run-datagen/ kept modded items intact
        JSONObject datagenShop = new JSONObject(Files.readString(
                projectDir.resolve("run-datagen/config/the_vault/shop_pedestal.json"), StandardCharsets.UTF_8));
        assertEquals(2, datagenShop.getJSONArray("LEVELS").getJSONObject(0).getJSONArray("TRADE_POOL").length());

        // Safe deleteVaultConfigs deletes config/the_vault only and preserves forge-client.toml
        BuildResult delResult = GradleRunner.create()
                .withProjectDir(projectDir.toFile())
                .withPluginClasspath()
                .withArguments("deleteVaultConfigs", "--configuration-cache")
                .build();
        assertEquals(TaskOutcome.SUCCESS, delResult.task(":deleteVaultConfigs").getOutcome());
        assertFalse(Files.exists(runConfig.resolve("the_vault")));
        assertTrue(Files.exists(runConfig.resolve("forge-client.toml")));
    }

    @Test
    void localDirectorySourceReportAndMultiProfileVersionUpdate(@TempDir Path projectDir) throws Exception {
        // Simulate local Prism instance root (auto-descends into .minecraft; Regular VH3 layout without EXOTIC_LEVELS or defaultconfigs)
        Path prismInstanceRoot = projectDir.resolve("fake-prism-instance");
        Path vaultDir = prismInstanceRoot.resolve(".minecraft/config/the_vault");
        Files.createDirectories(vaultDir.resolve("vault_altar"));
        Files.writeString(prismInstanceRoot.resolve(".minecraft/config/personal_mod.toml"), "secret = 'do-not-copy'\n", StandardCharsets.UTF_8);
        Files.writeString(vaultDir.resolve("vault_altar/vault_altar_ingredients.json"), """
                {"LEVELS":{"0":{"resource":[{"value":{"items":[{"item":"minecraft:stone"},{"item":"create:limestone"}]},"weight":1}]}}}
                """, StandardCharsets.UTF_8);
        Files.writeString(vaultDir.resolve("gear_enchantment.json"), """
                {"costs":{"protection":{"items":[{"id":"emerald","count":5}],"levels":1},"create:capacity":{"items":[{"id":"emerald","count":5}],"levels":1}}}
                """, StandardCharsets.UTF_8);
        Files.writeString(vaultDir.resolve("shop_pedestal.json"), """
                {"LEVELS":[{"MIN_LEVEL":0,"TRADE_POOL":[{"value":{"OFFER":{"item":"the_vault:plain_burger"},"CURRENCY":"the_vault:vault_gold","MIN_COST":1,"MAX_COST":1},"weight":1}]}]}
                """, StandardCharsets.UTF_8);
        Files.writeString(vaultDir.resolve("spirit.json"), """
                {"levelCosts":[{"minLevel":0,"item":"the_vault:vault_gold","itemCost":[[{"item":"the_vault:vault_map"},5]]}]}
                """, StandardCharsets.UTF_8);

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            int port = server.getAddress().getPort();
            server.createContext("/info.json", ex -> respond(ex, 200, """
                    {"latest":"remastered-4.0.3","latest-remastered":"remastered-4.0.3","latest-regular":"3.22.3","versions":["remastered-4.0.3","3.22.3"]}
                    """));
            server.createContext("/versions/remastered-4.0.3.json", ex -> respond(ex, 200, """
                    {"vault_pack_url":"https://example.com/rem.zip","vault_hunters_version":"10202754"}
                    """));
            server.createContext("/versions/3.22.3.json", ex -> respond(ex, 200, """
                    {"vault_pack_url":"https://example.com/reg.zip","vault_hunters_version":"10202757"}
                    """));
            server.start();

            Files.writeString(projectDir.resolve("settings.gradle"), "rootProject.name = 'multi-profile-test'\n", StandardCharsets.UTF_8);
            Files.writeString(projectDir.resolve("gradle.properties"),
                    "vault_hunters_remastered_version=1\nvault_hunters_regular_version=2\n", StandardCharsets.ISO_8859_1);
            Files.writeString(projectDir.resolve("build.gradle"), """
                    plugins {
                        id 'com.radimous.vh-addon-dev'
                    }
                    vhaddon {
                        metadataProvider = 'http://127.0.0.1:%d'
                        vhVersionProperties = [
                            vault_hunters_remastered_version: 'latest-remastered',
                            vault_hunters_regular_version: 'latest-regular'
                        ]
                        localConfigSource = 'fake-prism-instance'
                    }
                    """.formatted(port), StandardCharsets.UTF_8);

            BuildResult res = GradleRunner.create()
                    .withProjectDir(projectDir.toFile())
                    .withPluginClasspath()
                    .withArguments("updateVaultConfigs", "reportModdedConfigs", "updateVHJarVersion", "--configuration-cache")
                    .build();

            assertEquals(TaskOutcome.SUCCESS, res.task(":updateVaultConfigs").getOutcome());
            assertEquals(TaskOutcome.SUCCESS, res.task(":reportModdedConfigs").getOutcome());
            assertEquals(TaskOutcome.SUCCESS, res.task(":updateVHJarVersion").getOutcome());
            // Local Prism source defaults onlyVaultConfigs=true so unrelated personal mod configs are not copied
            assertFalse(Files.exists(projectDir.resolve("run/config/personal_mod.toml")));
            assertTrue(Files.isRegularFile(projectDir.resolve("run/config/the_vault/shop_pedestal.json")));

            String updatedProps = Files.readString(projectDir.resolve("gradle.properties"), StandardCharsets.ISO_8859_1);
            assertEquals("vault_hunters_remastered_version=10202754\nvault_hunters_regular_version=10202757\n", updatedProps);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void sanitizerFailsBuildOnMalformedConfigByDefault(@TempDir Path projectDir) throws Exception {
        Path badSource = projectDir.resolve("bad-source");
        Files.createDirectories(badSource.resolve("config/the_vault"));
        Files.writeString(badSource.resolve("config/the_vault/shop_pedestal.json"), "{ invalid json", StandardCharsets.UTF_8);

        Files.writeString(projectDir.resolve("settings.gradle"), "rootProject.name = 'fail-fast-test'\n", StandardCharsets.UTF_8);
        Files.writeString(projectDir.resolve("build.gradle"), """
                plugins {
                    id 'com.radimous.vh-addon-dev'
                }
                vhaddon {
                    localConfigSource = '%s'
                }
                """.formatted(badSource.toAbsolutePath().toString().replace("\\", "\\\\")), StandardCharsets.UTF_8);

        BuildResult failed = GradleRunner.create()
                .withProjectDir(projectDir.toFile())
                .withPluginClasspath()
                .withArguments("updateVaultConfigs")
                .buildAndFail();

        assertEquals(TaskOutcome.FAILED, failed.task(":removeModdedItems").getOutcome());
    }

    private static void createRemasteredFixtureZip(Path zipPath) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipPath))) {
            addEntry(zos, "overrides/config/the_vault/vault_altar/vault_altar_ingredients.json", """
                    {"LEVELS":{"0":{"resource":[{"value":{"items":[{"item":"minecraft:dirt"},{"item":"regions_unexplored:forest_dirt"}]},"weight":1}]}},"EXOTIC_LEVELS":{"10":{"resource":[{"value":{"items":[],"tags":["minecraft:logs","forge:dyes"],"exclude":["#decorative_blocks:beams"]},"weight":1}]}}}
                    """);
            addEntry(zos, "overrides/config/the_vault/gear_enchantment.json", """
                    {"costs":{"protection":{"items":[{"id":"emerald","count":5}],"levels":1},"supplementaries:stasis":{"items":[{"id":"emerald","count":5}],"levels":1}}}
                    """);
            addEntry(zos, "overrides/config/the_vault/paxel.json", """
                    {"PULVERIZING_MAP":{"minecraft:moss_block":{"item":{"item":"mekanism:bio_fuel","amount":1},"probability":1.0},"minecraft:cobblestone":{"item":{"item":"minecraft:gravel","amount":1},"probability":1.0}}}
                    """);
            addEntry(zos, "overrides/config/the_vault/shop_pedestal.json", """
                    {"LEVELS":[{"MIN_LEVEL":0,"TRADE_POOL":[{"value":{"OFFER":{"item":"the_vault:plain_burger"},"CURRENCY":"the_vault:vault_gold","MIN_COST":1,"MAX_COST":1},"weight":10},{"value":{"OFFER":{"item":"sophisticatedbackpacks:iron_backpack"},"CURRENCY":"the_vault:vault_gold","MIN_COST":8,"MAX_COST":12},"weight":5}]}]}
                    """);
            addEntry(zos, "overrides/config/the_vault/spirit.json", """
                    {"levelCosts":[{"minLevel":0,"item":"the_vault:vault_gold","itemCost":[[{"item":"sophisticatedbackpacks:iron_backpack"},1],[{"item":"the_vault:vault_map"},5]]}]}
                    """);
            addEntry(zos, "overrides/config/the_vault/antiques.json", """
                    {"antiques":{"the_vault:compressed_cube":{"reward":{"results":[{"item":{"item":"compressium:gold_2"},"weight":1.0},{"item":{"item":"minecraft:netherite_block"},"weight":1.0}]}}}}
                    """);
            addEntry(zos, "overrides/config/the_vault/quest/quests.json", """
                    {"quests":[{"id":"shard_pouch","reward":{"items":[{"item":"sophisticatedbackpacks:backpack","amount":1}],"vaultExp":0}}]}
                    """);
            addEntry(zos, "overrides/config/the_vault/lang/de_de/quest/quests.json", """
                    {"quests":[{"id":"shard_pouch","reward":{"items":[{"item":"sophisticatedbackpacks:backpack","amount":1}],"vaultExp":0}}]}
                    """);
            addEntry(zos, "overrides/config/the_vault/tool/pulverizing.json", """
                    {"loot":{"compressium:cobblestone_1":[{"pool":[{"weight":1,"item":{"id":"compressium:gravel_1"}}]}],"minecraft:cobblestone":[{"pool":[{"weight":1,"item":{"id":"minecraft:gravel"}}]}]}}
                    """);
            addEntry(zos, "overrides/config/the_vault/gen/1.0/loot_tables/enigma_chest_0.json", """
                    {"entries":[{"pool":[{"weight":10,"pool":[{"weight":5,"item":{"id":"minecraft:emerald"}},{"weight":5,"item":{"id":"easy_villagers:villager"}}]}]}]}
                    """);
        }
    }

    private static void addEntry(ZipOutputStream zos, String name, String content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static void respond(com.sun.net.httpserver.HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
