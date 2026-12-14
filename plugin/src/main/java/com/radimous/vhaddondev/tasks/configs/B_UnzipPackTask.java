package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.util.PathSafety;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Stages Vault Hunters config files into {@code build/vh-addon-dev/staged/} from either:
 * <ul>
 *   <li>a downloaded/cached/local modpack {@code .zip} (extracting ONLY {@code <overridesDir>/config/**}
 *       and {@code <overridesDir>/defaultconfigs/**} with strict Zip Slip validation), or</li>
 *   <li>a local directory (such as a Prism instance's {@code .minecraft} folder).</li>
 * </ul>
 */
@DisableCachingByDefault(because = "Extracts or copies staged config files")
public abstract class B_UnzipPackTask extends DefaultTask {
    /**
     * Overrides directory prefix inside the modpack zip (default {@code "overrides"}).
     *
     * @return overrides directory name property
     */
    @Input
    public abstract Property<String> getOverridesDir();

    /**
     * Whether {@code defaultconfigs} should also be staged when present.
     *
     * @return copy defaultconfigs flag property
     */
    @Input
    public abstract Property<Boolean> getCopyDefaultConfigs();

    /**
     * Descriptor file written by {@code downloadPackZip} containing the resolved zip or directory path.
     *
     * @return resolved source descriptor file property
     */
    @InputFile
    public abstract RegularFileProperty getResolvedSourceFile();

    /**
     * Staging output directory receiving {@code config/} and optional {@code defaultconfigs/}.
     *
     * @return staging directory property
     */
    @OutputDirectory
    public abstract DirectoryProperty getStagedDir();

    /**
     * Creates the task and wires its dependency on {@code downloadPackZip}.
     */
    public B_UnzipPackTask() {
        this.setDescription("Stages config files from the downloaded pack zip or local config source.");
        this.dependsOn("downloadPackZip");
        this.getOutputs().upToDateWhen(t -> false);
    }

    /**
     * Cleans any previous staging output and stages fresh configs from the resolved source.
     */
    @TaskAction
    public void perform() {
        Path descriptorFile = getResolvedSourceFile().get().getAsFile().toPath();
        Path stagedDir = getStagedDir().get().getAsFile().toPath();
        boolean copyDefaultConfigs = getCopyDefaultConfigs().get();

        try {
            String sourceStr = Files.readString(descriptorFile, StandardCharsets.UTF_8).trim();
            Path sourcePath = Path.of(sourceStr);
            if (!Files.exists(sourcePath)) {
                throw new GradleException("Resolved pack source does not exist: " + sourcePath);
            }

            // Always clear stale staging files from prior runs before staging
            PathSafety.deleteRecursively(stagedDir);
            Files.createDirectories(stagedDir);

            if (Files.isDirectory(sourcePath)) {
                stageFromLocalDirectory(sourcePath, stagedDir, copyDefaultConfigs);
            } else {
                stageFromZip(sourcePath, stagedDir, getOverridesDir().get(), copyDefaultConfigs);
            }
        } catch (GradleException e) {
            throw e;
        } catch (Exception e) {
            throw new GradleException("Failed staging Vault configs: " + e.getMessage(), e);
        }
    }

    private static void stageFromLocalDirectory(Path sourceDir, Path stagedDir, boolean copyDefaultConfigs) throws IOException {
        Path effectiveRoot = sourceDir;
        if (!Files.isDirectory(effectiveRoot.resolve("config"))) {
            // Auto-descend into Prism instance roots (<instance>/.minecraft or <instance>/minecraft)
            if (Files.isDirectory(effectiveRoot.resolve(".minecraft/config"))) {
                effectiveRoot = effectiveRoot.resolve(".minecraft");
            } else if (Files.isDirectory(effectiveRoot.resolve("minecraft/config"))) {
                effectiveRoot = effectiveRoot.resolve("minecraft");
            }
        }

        Path sourceConfig = effectiveRoot.resolve("config");
        if (!Files.isDirectory(sourceConfig)) {
            // Also allow pointing directly at a config/ or config/the_vault/ folder
            if (Files.isDirectory(effectiveRoot.resolve("the_vault"))) {
                sourceConfig = effectiveRoot;
            } else if (Files.exists(effectiveRoot.resolve("shop_pedestal.json"))
                    || Files.isDirectory(effectiveRoot.resolve("vault_altar"))) {
                int count = PathSafety.copyDirectory(effectiveRoot, stagedDir.resolve("config/the_vault"));
                VhAddonDevPlugin.LOGGER.lifecycle("Staged {} Vault config files from {}", count, effectiveRoot);
                return;
            } else {
                throw new GradleException("Local config source does not contain config/ or the_vault/: " + sourceDir);
            }
        }

        int copied = PathSafety.copyDirectory(sourceConfig, stagedDir.resolve("config"));
        if (copyDefaultConfigs) {
            Path sourceDefault = effectiveRoot.resolve("defaultconfigs");
            if (Files.isDirectory(sourceDefault)) {
                copied += PathSafety.copyDirectory(sourceDefault, stagedDir.resolve("defaultconfigs"));
            }
        }
        VhAddonDevPlugin.LOGGER.lifecycle("Staged {} config files from local directory {}", copied, effectiveRoot);
    }

    /**
     * Extracts only {@code <overridesDir>/config/**} and optional {@code <overridesDir>/defaultconfigs/**}
     * from {@code zipPath} into {@code stagedDir}, rejecting any Zip Slip entry.
     *
     * @param zipPath modpack zip file
     * @param stagedDir destination staging directory
     * @param overridesDirCfg configured overrides directory prefix (may be empty if configs are at zip root)
     * @param copyDefaultConfigs whether to extract {@code defaultconfigs/**}
     * @throws IOException on zip read/write failure or path traversal detection
     */
    public static void stageFromZip(
            Path zipPath,
            Path stagedDir,
            String overridesDirCfg,
            boolean copyDefaultConfigs
    ) throws IOException {
        String prefix = normalizePrefix(overridesDirCfg);
        String configPrefix = prefix + "config/";
        String defaultConfigsPrefix = prefix + "defaultconfigs/";
        int extractedFiles = 0;

        try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipPath))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String rawName = entry.getName().replace('\\', '/');
                // Validate EVERY entry against Zip Slip before even checking filters
                PathSafety.resolveInside(stagedDir, rawName);

                String relativeInsideStage = null;
                if (rawName.startsWith(configPrefix)) {
                    relativeInsideStage = "config/" + rawName.substring(configPrefix.length());
                } else if (copyDefaultConfigs && rawName.startsWith(defaultConfigsPrefix)) {
                    relativeInsideStage = "defaultconfigs/" + rawName.substring(defaultConfigsPrefix.length());
                }

                if (relativeInsideStage != null && !relativeInsideStage.isEmpty()) {
                    Path target = PathSafety.resolveInside(stagedDir, relativeInsideStage);
                    if (entry.isDirectory()) {
                        Files.createDirectories(target);
                    } else {
                        Files.createDirectories(target.getParent());
                        Files.copy(zis, target, StandardCopyOption.REPLACE_EXISTING);
                        extractedFiles++;
                    }
                }
                zis.closeEntry();
            }
        }

        if (!Files.isDirectory(stagedDir.resolve("config"))) {
            throw new GradleException(
                    "Pack zip " + zipPath.getFileName() + " did not contain '" + configPrefix + "'");
        }
        VhAddonDevPlugin.LOGGER.lifecycle("Extracted {} config files from {}", extractedFiles, zipPath.getFileName());
    }

    private static String normalizePrefix(String overridesDir) {
        if (overridesDir == null || overridesDir.isBlank()) {
            return "";
        }
        String clean = overridesDir.trim().replace('\\', '/');
        while (clean.startsWith("/")) {
            clean = clean.substring(1);
        }
        return clean.endsWith("/") ? clean : clean + "/";
    }
}
