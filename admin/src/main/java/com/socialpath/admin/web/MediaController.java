package com.socialpath.admin.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;

/** Photos and videos of the site, from its folder, which this server may only read. */
@Controller
public class MediaController {

    /** Only names the site itself gives, so no other file can be asked for. */
    private static final Pattern FILE_ID =
            Pattern.compile("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}(_thumb)?\\.([a-z0-9]{1,10})");
    private static final Map<String, String> TYPES = Map.of("jpg", "image/jpeg", "jpeg", "image/jpeg",
            "png", "image/png", "gif", "image/gif", "bmp", "image/bmp", "webp", "image/webp",
            "mp4", "video/mp4", "webm", "video/webm");

    private final Path folder;

    public MediaController(@Value("${app.media.dir}") Path folder) {
        this.folder = folder;
    }

    @GetMapping("/media/{id}")
    public ResponseEntity<Resource> file(@PathVariable String id) {
        var name = FILE_ID.matcher(id);
        String type = name.matches() ? TYPES.get(name.group(3)) : null;
        Path file = folder.resolve(type == null ? "none" : id);
        if (type == null || !Files.isRegularFile(file)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(type))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                // Even opened directly, a stored file can never run script here.
                .header("Content-Security-Policy", "sandbox").body(new FileSystemResource(file));
    }
}
