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

/**
 * Queries the configured VH metadata provider and prints the resolved version, pack zip URL,
 * and Vault Hunters CurseForge jar file ID.
 */
@DisableCachingByDefault(because = "Gets version info from the remote metadata API, which can change at any time.")
public abstract class GetVersionInfoTask extends DefaultTask {
    /**
     * Configured Vault Hunters version or alias ({@code latest-remastered}, {@code latest-regular}, or concrete version).
     *
     * @return VH version property
     */
    @Input
    public abstract Property<String> getVhVersion();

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
    public GetVersionInfoTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Gets version info for the specified VH version and prints it to the console.");
    }

    /**
     * Fetches and prints version metadata without mutating the project extension at execution time.
     */
    @TaskAction
    public void perform() {
        String vhVersion = getVhVersion().get();
        String metadataProvider = getMetadataProvider().get();
        boolean allowInsecureHttp = getAllowInsecureHttp().get();
        try {
            MetadataClient.VersionInfo info = MetadataClient.fetchVersionInfo(vhVersion, metadataProvider, allowInsecureHttp);
            VhAddonDevPlugin.LOGGER.lifecycle("Version info for '{}' (resolved: {}):", vhVersion, info.resolvedVersion());
            VhAddonDevPlugin.LOGGER.lifecycle("  Zip URL: {}", info.vaultPackUrl());
            VhAddonDevPlugin.LOGGER.lifecycle("  VH jar version/fileId: {}", info.vaultHuntersVersion());
        } catch (IOException e) {
            throw new GradleException("Failed to fetch version info for '" + vhVersion + "': " + e.getMessage(), e);
        }
    }
}
