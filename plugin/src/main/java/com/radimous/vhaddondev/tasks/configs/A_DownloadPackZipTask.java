package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevExtension;
import com.radimous.vhaddondev.tasks.GetVersionInfoTask;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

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
            System.out.println("Pulling: " + zipUrl);
            java.net.URL url = new java.net.URL(zipUrl);
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                // save the response to a file called vh-pack.zip in the build directory
                java.io.InputStream in = conn.getInputStream();
                java.nio.file.Path outputPath = getProject().getBuildDir().toPath().resolve("vh-pack.zip");
                java.nio.file.Files.copy(in, outputPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                in.close();
            } else {
                System.out.println("Failed to get available versions. Response code: " + responseCode);
            }
        } catch (Exception e) {
            System.out.println("An error occurred while getting available versions: " + e.getMessage());
        }
    }

}
