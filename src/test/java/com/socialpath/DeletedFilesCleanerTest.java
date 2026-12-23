package com.socialpath;

import com.socialpath.service.DeletedFilesCleaner;
import com.socialpath.service.FileStorageService;
import com.socialpath.service.VideoService;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeletedFilesCleanerTest extends MySqlRepositoryTest {

    private final VideoService videos = mock(VideoService.class);
    private final FileStorageService files = mock(FileStorageService.class);

    private int left() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM deleted_files", Integer.class);
    }

    @Test
    void files_AndUploadsOfWaitingVideos_AreRemoved() {
        jdbc.update("INSERT INTO deleted_files (file_id) VALUES ('a.jpg'), ('b.mp4')");
        when(videos.discard(List.of("b.mp4"))).thenReturn(List.of("b.mov"));

        new DeletedFilesCleaner(jdbc, videos, files).clean();

        for (String file : List.of("a.jpg", "b.mp4", "b.mov")) {
            verify(files).deleteFileById(file);
        }
        assertEquals(0, left());
    }

    @Test
    void aFile_ThatCannotBeRemoved_StaysOnTheList() {
        jdbc.update("INSERT INTO deleted_files (file_id) VALUES ('a.jpg')");
        doThrow(new UncheckedIOException(new IOException("busy"))).when(files).deleteFileById("a.jpg");

        DeletedFilesCleaner cleaner = new DeletedFilesCleaner(jdbc, videos, files);
        assertThrows(UncheckedIOException.class, cleaner::clean);
        assertEquals(1, left());
    }
}
