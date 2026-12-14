package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.tasks.configs.removeitems.Altar;
import com.radimous.vhaddondev.tasks.configs.removeitems.Antiques;
import com.radimous.vhaddondev.tasks.configs.removeitems.Enchantments;
import com.radimous.vhaddondev.tasks.configs.removeitems.LootTables;
import com.radimous.vhaddondev.tasks.configs.removeitems.Paxel;
import com.radimous.vhaddondev.tasks.configs.removeitems.Pulverizing;
import com.radimous.vhaddondev.tasks.configs.removeitems.Quests;
import com.radimous.vhaddondev.tasks.configs.removeitems.SanitizeResult;
import com.radimous.vhaddondev.tasks.configs.removeitems.ShopPedestal;
import com.radimous.vhaddondev.tasks.configs.removeitems.Spirit;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Sanitizes staged Vault Hunters configs by removing modded items, enchantments,
 * trades, quest rewards, antiques, pulverizing rules, and loot table items that are
 * absent in a standalone addon development environment.
 */
@DisableCachingByDefault(because = "Modifies staged config files in place")
public abstract class D_RemoveModdedItemsTask extends DefaultTask {
    /**
     * Staged pack root directory (containing {@code config/} and optional {@code defaultconfigs/}).
     *
     * @return staging directory property
     */
    @Internal
    public abstract DirectoryProperty getStagedDir();

    /**
     * Allowed item/enchantment/block namespaces retained during sanitization.
     *
     * @return allowed namespaces property
     */
    @Input
    public abstract ListProperty<String> getAllowedItemNamespaces();

    /**
     * Whether sanitizer errors should be logged and skipped instead of failing the task.
     *
     * @return lenient sanitize flag property
     */
    @Input
    public abstract Property<Boolean> getLenientSanitize();

    /**
     * Creates the task and wires its dependency on {@code moveModdedConfigs}.
     */
    public D_RemoveModdedItemsTask() {
        this.setDescription("Removes modded items from staged Vault Hunters configs (regular VH3 and Remastered).");
        this.dependsOn("moveModdedConfigs");
    }

    /**
     * Runs all configured sanitizers against {@code <stagedDir>/config/the_vault}.
     */
    @TaskAction
    public void perform() {
        Path configDir = getStagedDir().get().getAsFile().toPath().resolve("config");
        if (!Files.exists(configDir)) {
            throw new GradleException("Staged config directory does not exist: " + configDir);
        }
        Path vaultConfigDir = configDir.resolve("the_vault");
        if (!Files.exists(vaultConfigDir)) {
            throw new GradleException("Staged the_vault config directory does not exist: " + vaultConfigDir);
        }

        Set<String> allowedNamespaces = Set.copyOf(getAllowedItemNamespaces().get());
        boolean lenient = getLenientSanitize().get();

        List<SanitizeResult> results = new ArrayList<>();
        List<String> failures = new ArrayList<>();

        runStep("vault_altar/vault_altar_ingredients.json", true, lenient, results, failures,
                () -> Altar.removeModded(vaultConfigDir.resolve("vault_altar/vault_altar_ingredients.json"), allowedNamespaces));
        runStep("gear_enchantment.json", true, lenient, results, failures,
                () -> Enchantments.removeModded(vaultConfigDir.resolve("gear_enchantment.json"), allowedNamespaces));
        runStep("paxel.json", false, lenient, results, failures,
                () -> Paxel.removeModded(vaultConfigDir.resolve("paxel.json"), allowedNamespaces));
        runStep("shop_pedestal.json", true, lenient, results, failures,
                () -> ShopPedestal.removeModded(vaultConfigDir.resolve("shop_pedestal.json"), allowedNamespaces));
        // Optional legacy / addon pedestal configs (e.g. Wold's Vaults)
        runStep("omega_shop_pedestal.json", false, lenient, results, failures,
                () -> ShopPedestal.removeModded(vaultConfigDir.resolve("omega_shop_pedestal.json"), allowedNamespaces));
        runStep("spooky_shop_pedestal.json", false, lenient, results, failures,
                () -> ShopPedestal.removeModded(vaultConfigDir.resolve("spooky_shop_pedestal.json"), allowedNamespaces));
        runStep("spirit.json", true, lenient, results, failures,
                () -> Spirit.removeModded(vaultConfigDir.resolve("spirit.json"), allowedNamespaces));
        runStep("antiques.json", false, lenient, results, failures,
                () -> Antiques.removeModded(vaultConfigDir.resolve("antiques.json"), allowedNamespaces));
        runStep("tool/pulverizing.json", false, lenient, results, failures,
                () -> Pulverizing.removeModded(vaultConfigDir.resolve("tool/pulverizing.json"), allowedNamespaces));

        // Quest configs (base + sky + all localized lang/*/quest/*.json variants)
        runStep("quest/quests.json", false, lenient, results, failures,
                () -> Quests.removeModded(vaultConfigDir.resolve("quest/quests.json"), "quest/quests.json", allowedNamespaces));
        runStep("quest/sky_quests.json", false, lenient, results, failures,
                () -> Quests.removeModded(vaultConfigDir.resolve("quest/sky_quests.json"), "quest/sky_quests.json", allowedNamespaces));

        Path langDir = vaultConfigDir.resolve("lang");
        if (Files.isDirectory(langDir)) {
            List<Path> localizedQuests = findFiles(langDir, p -> {
                String rel = vaultConfigDir.relativize(p).toString().replace('\\', '/');
                return rel.endsWith("/quest/quests.json") || rel.endsWith("/quest/sky_quests.json");
            });
            for (Path questFile : localizedQuests) {
                String rel = vaultConfigDir.relativize(questFile).toString().replace('\\', '/');
                runStep(rel, false, lenient, results, failures,
                        () -> Quests.removeModded(questFile, rel, allowedNamespaces));
            }
        }

        // Core loot tables under gen/*/loot_tables/*.json (e.g. gen/1.0/loot_tables/enigma_chest_0.json)
        Path genDir = vaultConfigDir.resolve("gen");
        if (Files.isDirectory(genDir)) {
            List<Path> lootTables = findFiles(genDir, p -> {
                String rel = vaultConfigDir.relativize(p).toString().replace('\\', '/');
                return rel.contains("/loot_tables/") && rel.endsWith(".json");
            });
            for (Path lootFile : lootTables) {
                String rel = vaultConfigDir.relativize(lootFile).toString().replace('\\', '/');
                runStep(rel, false, lenient, results, failures,
                        () -> LootTables.removeModded(lootFile, rel, allowedNamespaces));
            }
        }

        int totalRemoved = 0;
        int modifiedFiles = 0;
        int checkedFiles = 0;
        for (SanitizeResult result : results) {
            if (result.existed()) {
                checkedFiles++;
                if (result.removedCount() > 0) {
                    modifiedFiles++;
                    totalRemoved += result.removedCount();
                }
                for (String warning : result.warnings()) {
                    VhAddonDevPlugin.LOGGER.warn("[vh-addon-dev] {}", warning);
                }
            }
        }

        VhAddonDevPlugin.LOGGER.lifecycle(
                "Sanitized {} Vault config files ({} modified, {} total modded entries removed).",
                checkedFiles, modifiedFiles, totalRemoved);

        if (!failures.isEmpty()) {
            String msg = "Sanitizing Vault configs failed on " + failures.size() + " file(s): " + String.join("; ", failures);
            if (!lenient) {
                throw new GradleException(msg);
            }
            VhAddonDevPlugin.LOGGER.error(msg);
        }
    }

    @FunctionalInterface
    private interface SanitizeAction {
        SanitizeResult run() throws Exception;
    }

    private static void runStep(
            String name,
            boolean warnIfMissing,
            boolean lenient,
            List<SanitizeResult> results,
            List<String> failures,
            SanitizeAction action
    ) {
        try {
            SanitizeResult result = action.run();
            results.add(result);
            if (!result.existed() && warnIfMissing) {
                VhAddonDevPlugin.LOGGER.warn("Expected Vault config not found (skipping): {}", name);
            }
        } catch (Exception e) {
            String detail = name + " (" + e.getMessage() + ")";
            failures.add(detail);
            if (lenient) {
                VhAddonDevPlugin.LOGGER.error("Failed sanitizing {} (continuing due to lenientSanitize=true): {}", name, e.getMessage(), e);
            }
        }
    }

    private static List<Path> findFiles(Path root, java.util.function.Predicate<Path> predicate) {
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(Files::isRegularFile).filter(predicate).sorted().toList();
        } catch (IOException e) {
            throw new GradleException("Failed scanning directory " + root + ": " + e.getMessage(), e);
        }
    }
}
