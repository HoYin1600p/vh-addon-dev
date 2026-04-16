package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevExtension;
import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.tasks.GetVersionInfoTask;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

@DisableCachingByDefault(because = "Download task")
public class A_DownloadPackZipTask extends DefaultTask {
    public A_DownloadPackZipTask() {
        this.setDescription("Downloads the VH pack zip file.");
    }

    @TaskAction
    public void perform() {
        String zipUrl = getProject().getExtensions().getByType(VhAddonDevExtension.class).getZipUrl().getOrNull();
        if (zipUrl == null) {
            // get it from GetVersionInfoTask, which should have been run before this task
            String metadataProvider = getProject().getExtensions().getByType(VhAddonDevExtension.class).getMetadataProvider().get();
            zipUrl = GetVersionInfoTask.getInfo(getProject().getExtensions().getByType(VhAddonDevExtension.class).getVhVersion().get(), metadataProvider).getString("vault_pack_url");
        }
        try {
            VhAddonDevPlugin.LOGGER.lifecycle("Downloading " + zipUrl);
            URL url = new URL(zipUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                // save the response to a file called vh-pack.zip in the build directory
                InputStream in = conn.getInputStream();
                Path outputPath = getProject().getBuildDir().toPath().resolve("vh-pack.zip");
                Files.copy(in, outputPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                in.close();
            } else {
                throw new RuntimeException("Failed to download pack zip. Response code: " + responseCode);
            }
        } catch (Exception e) {
            throw new RuntimeException("An error occurred while downloading the pack zip", e);
        }
    }

}
