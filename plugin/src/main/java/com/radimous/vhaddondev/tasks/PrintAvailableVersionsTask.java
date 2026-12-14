package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.util.MetadataClient;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Fetches and prints all available Vault Hunters versions (both regular VH3 and Remastered)
 * from the configured metadata provider.
 */
@DisableCachingByDefault(because = "Gets versions from remote metadata API")
public abstract class PrintAvailableVersionsTask extends DefaultTask {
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
     * Creates the task in the {@code vh-addon-dev} task group.
     */
    public PrintAvailableVersionsTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Prints available VH versions (remastered and regular) to the console.");
    }

    /**
     * Fetches {@code info.json} and prints all available versions with alias tags.
     */
    @TaskAction
    public void perform() {
        String metadataProvider = getMetadataProvider().get();
        boolean allowInsecureHttp = getAllowInsecureHttp().get();
        try {
            MetadataClient.MetadataInfo info = MetadataClient.fetchMetadataInfo(metadataProvider, allowInsecureHttp);
            VhAddonDevPlugin.LOGGER.lifecycle("Available VH versions:");
            for (String version : info.versions()) {
                String tagged = version + versionTags(version, info.latest(), info.latestRemastered(), info.latestRegular());
                VhAddonDevPlugin.LOGGER.lifecycle("- {}", tagged);
            }
        } catch (IOException e) {
            throw new GradleException("Failed to fetch available versions from " + metadataProvider + ": " + e.getMessage(), e);
        }
    }

    static String versionTags(String version, String latest, String latestRemastered, String latestRegular) {
        if (version == null) {
            return "";
        }
        List<String> matchingTags = new ArrayList<>();
        if (version.equals(latest)) {
            matchingTags.add("latest");
        }
        if (version.equals(latestRemastered)) {
            matchingTags.add("latest-remastered");
        }
        if (version.equals(latestRegular)) {
            matchingTags.add("latest-regular");
        }
        if (matchingTags.isEmpty()) {
            return "";
        }
        return " (" + String.join(", ", matchingTags) + ")";
    }
}
