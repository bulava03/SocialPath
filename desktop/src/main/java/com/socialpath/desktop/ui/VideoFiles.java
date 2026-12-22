package com.socialpath.desktop.ui;

import com.socialpath.desktop.api.PostsApi;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Watched videos, kept in temporary files until the program closes: the
 * player cannot sign its requests, so it plays from the disk.
 */
class VideoFiles {

    private final PostsApi posts;
    private final Map<String, Path> files = new ConcurrentHashMap<>();
    private Path folder;

    VideoFiles(PostsApi posts) {
        this.posts = posts;
    }

    /**
     * Gets a video, downloading it the first time.
     * @param id its file id
     * @return the file
     */
    Path file(String id) throws IOException {
        Path known = files.get(id);
        if (known != null && Files.exists(known)) {
            return known;
        }
        Path target = Files.createTempFile(folder(), "video", ".mp4");
        target.toFile().deleteOnExit();
        posts.saveVideo(id, target);
        files.put(id, target);
        return target;
    }

    private synchronized Path folder() throws IOException {
        if (folder == null) {
            folder = Files.createTempDirectory("socialpath");
            folder.toFile().deleteOnExit();
        }
        return folder;
    }

    /** Deletes the files; one still in use is left for the system to clean up. */
    void clear() {
        files.values().stream().map(Path::toFile).forEach(File::delete);
        files.clear();
    }
}
