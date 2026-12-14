package com.radimous.vhaddondev.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Filesystem safety helpers preventing path traversal (Zip Slip / destination escapes)
 * and ensuring {@link Files#walk} directory streams are always closed on Windows.
 */
public final class PathSafety {
    private PathSafety() {
    }

    /**
     * Resolves {@code relativePath} inside {@code baseDir} and rejects any traversal escaping {@code baseDir}.
     *
     * @param baseDir root boundary directory
     * @param relativePath untrusted relative path
     * @return normalized path guaranteed to lie inside {@code baseDir}
     * @throws IllegalArgumentException if {@code relativePath} is absolute or escapes {@code baseDir}
     */
    public static Path resolveInside(Path baseDir, String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new IllegalArgumentException("Path must not be blank");
        }
        Path baseNormalized = baseDir.toAbsolutePath().normalize();
        String sanitized = relativePath.replace('\\', '/');
        if (sanitized.startsWith("/") || (sanitized.length() >= 2 && sanitized.charAt(1) == ':')) {
            throw new IllegalArgumentException("Absolute path is not allowed inside " + baseNormalized + ": " + relativePath);
        }
        Path candidate = baseNormalized.resolve(sanitized).normalize();
        if (!candidate.startsWith(baseNormalized)) {
            throw new IllegalArgumentException("Path escapes target directory " + baseNormalized + ": " + relativePath);
        }
        return candidate;
    }

    /**
     * Deletes a file or directory tree recursively, closing all walk handles properly.
     *
     * @param target path to delete (no-op if it does not exist)
     * @throws IOException if any deletion fails
     */
    public static void deleteRecursively(Path target) throws IOException {
        if (!Files.exists(target)) {
            return;
        }
        List<Path> paths;
        try (Stream<Path> walk = Files.walk(target)) {
            paths = walk.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path p : paths) {
            Files.deleteIfExists(p);
        }
    }

    /**
     * Copies all files and subdirectories from {@code sourceDir} into {@code targetDir},
     * closing all directory walk streams properly.
     *
     * @param sourceDir existing source directory
     * @param targetDir target directory (created if missing)
     * @return number of regular files copied
     * @throws IOException on any read/write error
     */
    public static int copyDirectory(Path sourceDir, Path targetDir) throws IOException {
        Files.createDirectories(targetDir);
        List<Path> entries;
        try (Stream<Path> walk = Files.walk(sourceDir)) {
            entries = walk.toList();
        }
        int copied = 0;
        for (Path source : entries) {
            Path relative = sourceDir.relativize(source);
            Path destination = targetDir.resolve(relative);
            if (Files.isDirectory(source)) {
                Files.createDirectories(destination);
            } else {
                Files.createDirectories(destination.getParent());
                Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
                copied++;
            }
        }
        return copied;
    }
}
