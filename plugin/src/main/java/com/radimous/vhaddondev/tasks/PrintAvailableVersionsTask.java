package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevExtension;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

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
            java.net.URL url = new java.net.URL(metadataProvider + "info.json");
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(conn.getInputStream()));
                String inputLine;
                StringBuilder response = new StringBuilder();
                while ((inputLine = in.readLine()) != null) {
                    response.append(inputLine);
                }
                in.close();
                // parse the response as json and print the available versions to the console
                org.json.JSONObject jsonResponse = new org.json.JSONObject(response.toString());
                org.json.JSONArray versions = jsonResponse.getJSONArray("versions");
                System.out.println("Available VH versions:");
                for (int i = 0; i < versions.length(); i++) {
                    System.out.println("- " + versions.getString(i));
                }
            } else {
                System.out.println("Failed to get available versions. Response code: " + responseCode);
            }
        } catch (Exception e) {
            System.out.println("An error occurred while getting available versions: " + e.getMessage());
        }
    }

}
