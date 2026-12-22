package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Group.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What may be attached, who may be removed, and the words about replies. */
class RulesTest {

    @TempDir
    private Path folder;

    private Path file(String name, int megabytes) throws IOException {
        Path file = folder.resolve(name);
        try (RandomAccessFile content = new RandomAccessFile(file.toFile(), "rw")) {
            content.setLength(megabytes * 1024L * 1024 + 1);
        }
        return file;
    }

    @Test
    void media_UpToFivePhotosOrOneVideo() throws IOException {
        Path photo = file("a.JPG", 1);
        Path video = file("b.mp4", 99);

        assertNull(MediaRules.problemWith(List.of()));
        assertNull(MediaRules.problemWith(List.of(photo, photo, photo, photo, photo)));
        assertNull(MediaRules.problemWith(List.of(video)));
        assertEquals("Up to 5 photos or 1 video.",
                MediaRules.problemWith(List.of(photo, photo, photo, photo, photo, photo)));
        assertEquals("You can attach only a single video without photos.",
                MediaRules.problemWith(List.of(photo, video)));
    }

    @Test
    void media_SizeAndKind() throws IOException {
        assertEquals("A photo must not exceed 10 MB.", MediaRules.problemWith(List.of(file("big.png", 10))));
        assertEquals("A video must not exceed 100 MB.", MediaRules.problemWith(List.of(file("big.mov", 100))));
        assertEquals("Only photos and videos are allowed.", MediaRules.problemWith(List.of(file("notes.txt", 0))));
        assertEquals("The file could not be read: gone.png",
                MediaRules.problemWith(List.of(folder.resolve("gone.png"))));
    }

    @Test
    void replies_InTheSitesWords() {
        assertEquals("Show 1 reply", RepliesText.of(false, 1, 1));
        assertEquals("Show 4 replies", RepliesText.of(false, 4, 10));
        assertEquals("Show 10 of 1,234 replies", RepliesText.of(false, 1234, 10));
        assertEquals("Show the last reply", RepliesText.of(true, 1, 1));
        assertEquals("Show the last 4 replies", RepliesText.of(true, 4, 10));
        assertEquals("Show next 10 of 25 remaining replies", RepliesText.of(true, 25, 10));
    }

    @Test
    void members_AreRemovedByThoseAboveThem() {
        assertTrue(ListPages.mayRemove(Role.OWNER, Role.ADMIN));
        assertTrue(ListPages.mayRemove(Role.ADMIN, Role.MEMBER));
        assertFalse(ListPages.mayRemove(Role.OWNER, Role.OWNER));
        assertFalse(ListPages.mayRemove(Role.ADMIN, Role.ADMIN));
        assertFalse(ListPages.mayRemove(Role.MEMBER, Role.MEMBER));
    }
}
