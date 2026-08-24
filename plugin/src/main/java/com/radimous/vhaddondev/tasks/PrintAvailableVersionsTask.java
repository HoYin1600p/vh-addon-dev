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
import java.util.ArrayList;
import java.util.List;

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

                String latest = jsonResponse.getString("latest");
                String latestRemastered = jsonResponse.getString("latest-remastered");
                String latestRegular = jsonResponse.getString("latest-regular");

                JSONArray versions = jsonResponse.getJSONArray("versions");
                VhAddonDevPlugin.LOGGER.lifecycle("Available VH versions:");
                for (int i = 0; i < versions.length(); i++) {
                    var version = versions.getString(i);
                    var versionWithTags = version + versionTags(version, latest, latestRemastered, latestRegular);
                    VhAddonDevPlugin.LOGGER.lifecycle("- {}", versionWithTags);
                }
            } else {
                throw new RuntimeException("Failed to get available versions. Response code: " + responseCode);
            }
        } catch (Exception e) {
            throw new RuntimeException("An error occurred while getting available versions", e);
        }
    }
    private static String versionTags(String version, String latest, String latestRemastered, String latestRegular) {
        if (version == null) {
            return "";
        }
        List<String> matchingTags = new ArrayList<>();
        if (version.equals(latest)) matchingTags.add("latest");
        if (version.equals(latestRemastered)) matchingTags.add("latest-remastered");
        if (version.equals(latestRegular)) matchingTags.add("latest-regular");
        if (matchingTags.isEmpty()){
            return "";
        }
        return " (" + String.join(", ", matchingTags) + ")";
    }
}
