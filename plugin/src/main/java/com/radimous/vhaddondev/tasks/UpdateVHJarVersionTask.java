package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.util.MetadataClient;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Updates one or more Vault Hunters version/file-ID properties in {@code gradle.properties}
 * while preserving original line endings, delimiters, whitespace, and ISO-8859-1 encoding.
 * Supports both single-property mode ({@code vhJarVersionPropName} + {@code vhVersion})
 * and multi-profile mode ({@code vhVersionProperties}, e.g. remastered + regular VH3 simultaneously).
 */
@DisableCachingByDefault(because = "Updates gradle.properties in place")
public abstract class UpdateVHJarVersionTask extends DefaultTask {
    /**
     * Default VH version used when {@link #getVhVersionProperties()} is empty.
     *
     * @return VH version property
     */
    @Input
    public abstract Property<String> getVhVersion();

    /**
     * Default property name updated when {@link #getVhVersionProperties()} is empty.
     *
     * @return jar version property name
     */
    @Input
    public abstract Property<String> getVhJarVersionPropName();

    /**
     * Optional multi-profile map of {@code gradle.properties} keys to VH versions/aliases.
     *
     * @return multi-profile version map property
     */
    @Input
    public abstract MapProperty<String, String> getVhVersionProperties();

    /**
     * Metadata provider base URL.
     *
     * @return metadata provider URL property
     */
    @Input
    public abstract Property<String> getMetadataProvider();

    /**
     * Whether plain HTTP URLs are permitted.
     *
     * @return allow insecure HTTP property
     */
    @Input
    public abstract Property<Boolean> getAllowInsecureHttp();

    /**
     * Target {@code gradle.properties} file (defaults to {@code rootProject/gradle.properties}).
     *
     * @return target gradle.properties file property
     */
    @Internal
    public abstract RegularFileProperty getGradlePropertiesFile();

    /**
     * Creates the task in the {@code vh-addon-dev} task group.
     */
    public UpdateVHJarVersionTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Updates VH file ID property (or properties) in gradle.properties for remastered and/or regular VH3.");
    }

    /**
     * Resolves configured VH version(s) from the metadata provider and updates {@code gradle.properties}.
     */
    @TaskAction
    public void perform() {
        Map<String, String> requestedProps = new LinkedHashMap<>(getVhVersionProperties().get());
        if (requestedProps.isEmpty()) {
            requestedProps.put(getVhJarVersionPropName().get(), getVhVersion().get());
        }

        String metadataProvider = getMetadataProvider().get();
        boolean allowInsecureHttp = getAllowInsecureHttp().get();
        Map<String, String> resolvedValues = new LinkedHashMap<>();

        for (Map.Entry<String, String> entry : requestedProps.entrySet()) {
            String propName = entry.getKey();
            String targetVersion = entry.getValue();
            try {
                MetadataClient.VersionInfo info = MetadataClient.fetchVersionInfo(targetVersion, metadataProvider, allowInsecureHttp);
                resolvedValues.put(propName, info.vaultHuntersVersion());
            } catch (IOException e) {
                throw new GradleException(
                        "Failed resolving VH version '" + targetVersion + "' for property '" + propName + "': " + e.getMessage(), e);
            }
        }

        Path propertiesPath = getGradlePropertiesFile().get().getAsFile().toPath();
        try {
            updatePropertiesFile(propertiesPath, resolvedValues);
            for (Map.Entry<String, String> entry : resolvedValues.entrySet()) {
                VhAddonDevPlugin.LOGGER.lifecycle("Updated {} in {} to {}",
                        entry.getKey(), propertiesPath.getFileName(), entry.getValue());
            }
        } catch (IOException e) {
            throw new GradleException("Failed updating " + propertiesPath + ": " + e.getMessage(), e);
        }
    }

    /**
     * Updates every key in {@code newValues} inside {@code propertiesPath}, preserving original line endings
     * and delimiter formatting. Fails without writing if any requested property is missing.
     *
     * @param propertiesPath path to {@code gradle.properties}
     * @param newValues map of property names to replacement values
     * @throws IOException on read/write error or missing file/property
     */
    public static void updatePropertiesFile(Path propertiesPath, Map<String, String> newValues) throws IOException {
        if (!Files.exists(propertiesPath)) {
            throw new IOException("Properties file does not exist: " + propertiesPath);
        }
        String raw = Files.readString(propertiesPath, StandardCharsets.ISO_8859_1);
        String lineEnding = raw.contains("\r\n") ? "\r\n" : "\n";
        boolean trailingNewline = raw.endsWith("\n");

        String normalized = raw.replace("\r\n", "\n");
        String[] lines = normalized.split("\n", -1);
        int lineCount = trailingNewline ? lines.length - 1 : lines.length;

        Map<String, Pattern> patterns = new LinkedHashMap<>();
        Map<String, Boolean> found = new LinkedHashMap<>();
        for (String key : newValues.keySet()) {
            patterns.put(key, Pattern.compile("^([ \\t]*)" + Pattern.quote(key) + "([ \\t]*[=:][ \\t]*)(.*)$"));
            found.put(key, false);
        }

        List<String> updatedLines = new ArrayList<>(lineCount);
        for (int i = 0; i < lineCount; i++) {
            String line = lines[i];
            String replaced = line;
            for (Map.Entry<String, Pattern> pEntry : patterns.entrySet()) {
                Matcher matcher = pEntry.getValue().matcher(line);
                if (matcher.matches()) {
                    replaced = matcher.group(1) + pEntry.getKey() + matcher.group(2) + newValues.get(pEntry.getKey());
                    found.put(pEntry.getKey(), true);
                    break;
                }
            }
            updatedLines.add(replaced);
        }

        List<String> missing = found.entrySet().stream()
                .filter(e -> !e.getValue())
                .map(Map.Entry::getKey)
                .toList();
        if (!missing.isEmpty()) {
            throw new IOException("Could not find property/properties " + missing + " in " + propertiesPath);
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < updatedLines.size(); i++) {
            if (i > 0) {
                out.append(lineEnding);
            }
            out.append(updatedLines.get(i));
        }
        if (trailingNewline) {
            out.append(lineEnding);
        }
        Files.writeString(propertiesPath, out.toString(), StandardCharsets.ISO_8859_1);
    }
}
