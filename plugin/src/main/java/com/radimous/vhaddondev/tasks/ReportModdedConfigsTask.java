package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.tasks.configs.removeitems.RemoveUtil;
import com.radimous.vhaddondev.util.PathSafety;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Read-only audit task that scans {@code config/the_vault/**&#47;*.json} in configured destinations
 * (or {@code localConfigSource}) and reports any remaining non-allowed namespaced IDs.
 */
@DisableCachingByDefault(because = "Audit report task")
public abstract class ReportModdedConfigsTask extends DefaultTask {
    private static final Pattern NAMESPACED_ID = Pattern.compile("^#?[a-z0-9_.-]+:[a-z0-9_./-]+$");

    /**
     * Project root directory for resolving relative destinations.
     *
     * @return project directory property
     */
    @Internal
    public abstract DirectoryProperty getProjectDirPath();

    /**
     * Configured sanitized destination directories.
     *
     * @return config destinations list property
     */
    @Input
    public abstract ListProperty<String> getConfigDestinations();

    /**
     * Optional local config source directory to scan directly when destinations are empty.
     *
     * @return local config source property
     */
    @Input
    @Optional
    public abstract Property<String> getLocalConfigSource();

    /**
     * Allowed namespaces excluded from the report.
     *
     * @return allowed namespaces list property
     */
    @Input
    public abstract ListProperty<String> getAllowedItemNamespaces();

    /**
     * Creates the task in the {@code vh-addon-dev} task group.
     */
    public ReportModdedConfigsTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Reports remaining modded namespaced IDs in config/the_vault JSON files.");
    }

    /**
     * Scans Vault config JSON files and logs a per-file namespace summary.
     */
    @TaskAction
    public void perform() {
        Set<String> allowed = Set.copyOf(getAllowedItemNamespaces().get());
        Path vaultConfigDir = resolveTargetVaultConfigDir();
        if (vaultConfigDir == null || !Files.isDirectory(vaultConfigDir)) {
            throw new GradleException("Could not find a config/the_vault directory to scan. Run updateVaultConfigs or set vhaddon.localConfigSource.");
        }

        List<Path> jsonFiles;
        try (Stream<Path> walk = Files.walk(vaultConfigDir)) {
            jsonFiles = walk.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new GradleException("Failed scanning " + vaultConfigDir + ": " + e.getMessage(), e);
        }

        Map<String, Map<String, Integer>> report = new LinkedHashMap<>();
        for (Path file : jsonFiles) {
            String rel = vaultConfigDir.relativize(file).toString().replace('\\', '/');
            try {
                String text = Files.readString(file, StandardCharsets.UTF_8);
                Object root = new JSONTokener(text).nextValue();
                Map<String, Integer> counts = new TreeMap<>();
                scanValue(root, allowed, counts);
                if (!counts.isEmpty()) {
                    report.put(rel, counts);
                }
            } catch (Exception e) {
                VhAddonDevPlugin.LOGGER.warn("Could not parse {}: {}", rel, e.getMessage());
            }
        }

        VhAddonDevPlugin.LOGGER.lifecycle(
                "Modded ID report for {} ({} files with non-allowed namespaces out of {} JSON files):",
                vaultConfigDir, report.size(), jsonFiles.size());
        for (Map.Entry<String, Map<String, Integer>> entry : report.entrySet()) {
            VhAddonDevPlugin.LOGGER.lifecycle("  {} -> {}", entry.getKey(), entry.getValue());
        }
    }

    private Path resolveTargetVaultConfigDir() {
        Path projectDir = getProjectDirPath().get().getAsFile().toPath();
        for (String dest : getConfigDestinations().get()) {
            Path candidate = PathSafety.resolveInside(projectDir, dest).resolve("config/the_vault");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        String local = getLocalConfigSource().getOrNull();
        if (local != null && !local.isBlank()) {
            Path raw = Path.of(local);
            Path p = raw.isAbsolute() ? raw.normalize() : projectDir.resolve(raw).normalize();
            if (Files.isDirectory(p.resolve(".minecraft/config/the_vault"))) {
                return p.resolve(".minecraft/config/the_vault");
            }
            if (Files.isDirectory(p.resolve("minecraft/config/the_vault"))) {
                return p.resolve("minecraft/config/the_vault");
            }
            if (Files.isDirectory(p.resolve("config/the_vault"))) {
                return p.resolve("config/the_vault");
            }
            if (Files.isDirectory(p.resolve("the_vault"))) {
                return p.resolve("the_vault");
            }
            if (Files.isDirectory(p)) {
                return p;
            }
        }
        return null;
    }

    private static void scanValue(Object value, Set<String> allowed, Map<String, Integer> counts) {
        if (value instanceof JSONObject obj) {
            for (String key : obj.keySet()) {
                checkToken(key, allowed, counts);
                scanValue(obj.get(key), allowed, counts);
            }
        } else if (value instanceof JSONArray arr) {
            for (int i = 0; i < arr.length(); i++) {
                scanValue(arr.get(i), allowed, counts);
            }
        } else if (value instanceof String s) {
            checkToken(s, allowed, counts);
        }
    }

    private static void checkToken(String token, Set<String> allowed, Map<String, Integer> counts) {
        if (!NAMESPACED_ID.matcher(token).matches()) {
            return;
        }
        if (RemoveUtil.isModdedItem(token, allowed)) {
            String normalized = token.startsWith("#") ? token.substring(1) : token;
            String ns = normalized.substring(0, normalized.indexOf(':'));
            counts.merge(ns, 1, Integer::sum);
        }
    }
}
