package com.socialpath.desktop.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** What can be attached to a post. The server checks the same again, and the length of a video. */
final class MediaRules {

    static final String LIMITS = "Up to 5 photos (10 MB each) or one video (up to 100 MB and 10 minutes).";
    static final List<String> PHOTOS = List.of("jpg", "jpeg", "png", "gif", "webp");
    /** Unlike the photos of posts, avatars are always converted, so more formats will do. */
    static final List<String> AVATARS = List.of("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "avif");
    static final List<String> VIDEOS = List.of("mp4", "webm", "mov", "avi", "mkv", "wmv", "3gp");
    private static final Set<String> VIDEO_SET = Set.copyOf(VIDEOS);
    private static final int MAX_FILES = 5;
    private static final long MEGABYTE = 1024L * 1024;

    private MediaRules() {
    }

    /**
     * Checks the chosen files.
     * @param files the files
     * @return what is wrong, or null when they can be sent
     */
    static String problemWith(List<Path> files) {
        if (files.size() > MAX_FILES) {
            return "Up to 5 photos or 1 video.";
        }
        if (files.size() > 1 && files.stream().anyMatch(MediaRules::isVideo)) {
            return "You can attach only a single video without photos.";
        }
        return files.stream().map(MediaRules::problemWith).filter(problem -> problem != null).findFirst().orElse(null);
    }

    private static String problemWith(Path file) {
        long size;
        try {
            size = Files.size(file);
        } catch (IOException e) {
            return "The file could not be read: " + file.getFileName();
        }
        if (isVideo(file)) {
            return size > 100 * MEGABYTE ? "A video must not exceed 100 MB." : null;
        }
        if (!PHOTOS.contains(extension(file))) {
            return "Only photos and videos are allowed.";
        }
        return size > 10 * MEGABYTE ? "A photo must not exceed 10 MB." : null;
    }

    static boolean isVideo(Path file) {
        return VIDEO_SET.contains(extension(file));
    }

    private static String extension(Path file) {
        String name = file.getFileName().toString();
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    static List<String> patterns(List<String> extensions) {
        return extensions.stream().map(extension -> "*." + extension).toList();
    }
}
