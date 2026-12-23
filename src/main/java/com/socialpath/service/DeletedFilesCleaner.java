package com.socialpath.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Removes the files of posts that were deleted past the site, in the
 * database (deleted_files). A row goes only after its file, so a restart in
 * between leaves nothing behind.
 */
@Component
@RequiredArgsConstructor
public class DeletedFilesCleaner {

    private final JdbcTemplate jdbc;
    private final VideoService videoService;
    private final FileStorageService fileStorageService;

    /** Removes everything on the list. */
    @Scheduled(fixedDelayString = "PT10S")
    public void clean() {
        for (String file : jdbc.queryForList("SELECT file_id FROM deleted_files", String.class)) {
            // A video may still wait for its conversion: its upload goes as well.
            videoService.discard(List.of(file)).forEach(fileStorageService::deleteFileById);
            fileStorageService.deleteFileById(file);
            jdbc.update("DELETE FROM deleted_files WHERE file_id = ?", file);
        }
    }
}
