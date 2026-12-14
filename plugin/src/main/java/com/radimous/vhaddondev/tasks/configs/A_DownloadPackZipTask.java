package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.util.HttpUtil;
import com.radimous.vhaddondev.util.MetadataClient;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

/**
 * Resolves and downloads the Vault Hunters modpack zip (with optional persistent caching
 * under {@code <gradleUserHome>/caches/vh-addon-dev/}), or writes a pointer to a configured
 * {@code localConfigSource} without making any network requests.
 */
@DisableCachingByDefault(because = "Resolves remote or local pack source")
public abstract class A_DownloadPackZipTask extends DefaultTask {
    /**
     * Target VH version or alias.
     *
     * @return VH version property
     */
    @Input
    public abstract Property<String> getVhVersion();

    /**
     * Optional explicit zip download URL.
     *
     * @return custom zip URL property
     */
    @Input
    @Optional
    public abstract Property<String> getZipUrl();

    /**
     * Optional local directory or zip path overriding remote download.
     *
     * @return local config source property
     */
    @Input
    @Optional
    public abstract Property<String> getLocalConfigSource();

    /**
     * Metadata provider base URL.
     *
     * @return metadata provider URL property
     */
    @Input
    public abstract Property<String> getMetadataProvider();

    /**
     * Whether downloaded zips should be cached across builds.
     *
     * @return cache downloads flag property
     */
    @Input
    public abstract Property<Boolean> getCacheDownloads();

    /**
     * Whether plain HTTP URLs are permitted.
     *
     * @return allow insecure HTTP property
     */
    @Input
    public abstract Property<Boolean> getAllowInsecureHttp();

    /**
     * Project root directory used to resolve relative {@link #getLocalConfigSource()} paths.
     *
     * @return project directory property
     */
    @Internal
    public abstract DirectoryProperty getProjectDirPath();

    /**
     * Persistent cache directory under Gradle user home.
     *
     * @return cache directory property
     */
    @Internal
    public abstract DirectoryProperty getCacheDir();

    /**
     * Working directory under {@code build/vh-addon-dev} for non-cached downloads.
     *
     * @return work directory property
     */
    @Internal
    public abstract DirectoryProperty getWorkDir();

    /**
     * Output descriptor file recording the resolved local zip or directory path for {@code unzipPack}.
     *
     * @return source descriptor output file property
     */
    @OutputFile
    public abstract RegularFileProperty getResolvedSourceFile();

    /**
     * Creates the task.
     */
    public A_DownloadPackZipTask() {
        this.setDescription("Downloads (or locates locally / in cache) the VH pack source.");
        this.getOutputs().upToDateWhen(t -> false);
    }

    /**
     * Resolves the pack source and writes its local path to {@link #getResolvedSourceFile()}.
     */
    @TaskAction
    public void perform() {
        Path descriptorFile = getResolvedSourceFile().get().getAsFile().toPath();
        try {
            Files.createDirectories(descriptorFile.getParent());
        } catch (IOException e) {
            throw new GradleException("Could not create staging metadata directory: " + e.getMessage(), e);
        }

        String localSource = getLocalConfigSource().getOrNull();
        if (localSource != null && !localSource.isBlank()) {
            Path rawLocal = Path.of(localSource);
            Path localPath = rawLocal.isAbsolute()
                    ? rawLocal.normalize()
                    : getProjectDirPath().get().getAsFile().toPath().resolve(rawLocal).normalize();
            if (!Files.exists(localPath)) {
                throw new GradleException("Configured vhaddon.localConfigSource does not exist: " + localPath);
            }
            VhAddonDevPlugin.LOGGER.lifecycle("Using local Vault config source: {}", localPath);
            writeDescriptor(descriptorFile, localPath);
            return;
        }

        boolean allowInsecureHttp = getAllowInsecureHttp().get();
        String url = getZipUrl().getOrNull();
        if (url == null || url.isBlank()) {
            try {
                MetadataClient.VersionInfo info = MetadataClient.fetchVersionInfo(
                        getVhVersion().get(),
                        getMetadataProvider().get(),
                        allowInsecureHttp);
                url = info.vaultPackUrl();
                VhAddonDevPlugin.LOGGER.lifecycle("Resolved VH '{}' -> {} (jar fileId: {})",
                        getVhVersion().get(), info.resolvedVersion(), info.vaultHuntersVersion());
            } catch (IOException e) {
                throw new GradleException("Failed resolving VH version '" + getVhVersion().get() + "': " + e.getMessage(), e);
            }
        }

        boolean cacheDownloads = getCacheDownloads().get();
        Path targetZip;
        if (cacheDownloads) {
            String key = HttpUtil.sha256Hex(url);
            targetZip = getCacheDir().get().getAsFile().toPath().resolve("pack-" + key + ".zip");
            if (Files.isRegularFile(targetZip)) {
                if (isValidZip(targetZip)) {
                    VhAddonDevPlugin.LOGGER.lifecycle("Using cached VH pack zip: {}", targetZip);
                    writeDescriptor(descriptorFile, targetZip);
                    return;
                }
                VhAddonDevPlugin.LOGGER.warn("Cached VH pack zip was corrupt; evicting and re-downloading: {}", targetZip);
                try {
                    Files.deleteIfExists(targetZip);
                } catch (IOException ignored) {
                    // Will be overwritten atomically below
                }
            }
        } else {
            targetZip = getWorkDir().get().getAsFile().toPath().resolve("vh-pack.zip");
        }

        try {
            VhAddonDevPlugin.LOGGER.lifecycle("Downloading {}", url);
            HttpUtil.downloadFile(url, targetZip, allowInsecureHttp);
            if (!isValidZip(targetZip)) {
                Files.deleteIfExists(targetZip);
                throw new IOException("Downloaded file from " + url + " is not a valid zip archive");
            }
            writeDescriptor(descriptorFile, targetZip);
        } catch (IOException e) {
            throw new GradleException("Failed downloading pack zip from " + url + ": " + e.getMessage(), e);
        }
    }

    private static boolean isValidZip(Path zipPath) {
        try (ZipFile zf = new ZipFile(zipPath.toFile())) {
            return zf.size() > 0;
        } catch (IOException e) {
            return false;
        }
    }

    private static void writeDescriptor(Path descriptorFile, Path resolvedSource) {
        try {
            Files.writeString(descriptorFile, resolvedSource.toAbsolutePath().normalize().toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new GradleException("Failed writing resolved source descriptor: " + e.getMessage(), e);
        }
    }
}
