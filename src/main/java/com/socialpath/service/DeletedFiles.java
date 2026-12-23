package com.socialpath.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Hides the files of posts that administrators have deleted, and removes them
 * once the posts are deleted for good. Both are told by the table
 * deleted_files. A row goes only after its file, so a restart in between
 * leaves nothing behind.
 */
@Component
@RequiredArgsConstructor
public class DeletedFiles {

    private final JdbcTemplate jdbc;
    private final VideoService videoService;
    private final FileStorageService fileStorageService;

    /**
     * Whether a file belongs to a post that is deleted, though perhaps not for good.
     * @param file the file id
     * @return true when nobody may see it on the site
     */
    public boolean isHidden(String file) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM deleted_files WHERE file_id = ?)", Boolean.class, file));
    }

    /** Removes everything that has expired. */
    @Scheduled(fixedDelayString = "PT10S")
    public void clean() {
        for (String file : jdbc.queryForList("SELECT file_id FROM deleted_files WHERE expired", String.class)) {
            // A video may still wait for its conversion: its upload goes as well.
            videoService.discard(List.of(file)).forEach(fileStorageService::deleteFileById);
            fileStorageService.deleteFileById(file);
            jdbc.update("DELETE FROM deleted_files WHERE file_id = ?", file);
        }
    }
}
