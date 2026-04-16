package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevExtension;
import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.net.HttpURLConnection;
import java.net.URL;

@DisableCachingByDefault(because = "Gets versions from API")
public class PrintAvailableVersionsTask extends DefaultTask {
    public PrintAvailableVersionsTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Prints available versions of VH to the console.");
    }

    @TaskAction
    public void perform() {
        try {
            String metadataProvider = getProject().getExtensions().getByType(VhAddonDevExtension.class).getMetadataProvider().get();
            URL url = new URL(metadataProvider + "info.json");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                BufferedReader in = new BufferedReader(new java.io.InputStreamReader(conn.getInputStream()));
                String inputLine;
                StringBuilder response = new StringBuilder();
                while ((inputLine = in.readLine()) != null) {
                    response.append(inputLine);
                }
                in.close();
                // parse the response as json and print the available versions to the console
                JSONObject jsonResponse = new JSONObject(response.toString());
                JSONArray versions = jsonResponse.getJSONArray("versions");
                VhAddonDevPlugin.LOGGER.lifecycle("Available VH versions:");
                for (int i = 0; i < versions.length(); i++) {
                    VhAddonDevPlugin.LOGGER.lifecycle("- {}", versions.getString(i));
                }
            } else {
                throw new RuntimeException("Failed to get available versions. Response code: " + responseCode);
            }
        } catch (Exception e) {
            throw new RuntimeException("An error occurred while getting available versions", e);
        }
    }
}
