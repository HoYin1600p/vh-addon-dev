package com.radimous.vhaddondev.tasks.configs.removeitems;

import java.util.List;

/**
 * Outcome of running a config sanitizer on a single file.
 *
 * @param file relative or display file path
 * @param existed whether the target file existed
 * @param removedCount number of modded references removed or replaced
 * @param warnings non-fatal warnings emitted during sanitization
 */
public record SanitizeResult(
        String file,
        boolean existed,
        int removedCount,
        List<String> warnings
) {
    /**
     * Convenience result for a target file that was not present.
     *
     * @param file display file path
     * @return missing-file result
     */
    public static SanitizeResult missing(String file) {
        return new SanitizeResult(file, false, 0, List.of());
    }

    /**
     * Convenience result for an existing file with zero warnings.
     *
     * @param file display file path
     * @param removedCount number of modded items removed
     * @return clean result
     */
    public static SanitizeResult of(String file, int removedCount) {
        return new SanitizeResult(file, true, removedCount, List.of());
    }
}
