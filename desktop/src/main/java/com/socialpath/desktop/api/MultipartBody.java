package com.socialpath.desktop.api;

import java.io.FileNotFoundException;
import java.io.UncheckedIOException;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A form with files (multipart/form-data). Files are read from disk while they are being sent. */
public class MultipartBody {

    private static final String LINE = "\r\n";

    private final String boundary = "socialpath-" + UUID.randomUUID();
    private final List<BodyPublisher> parts = new ArrayList<>();

    /**
     * Adds a text field.
     * @param name the field
     * @param value the text; null leaves the field out
     * @return this form
     */
    public MultipartBody text(String name, String value) {
        if (value != null) {
            parts.add(BodyPublishers.ofString(head(name, "") + LINE + value + LINE));
        }
        return this;
    }

    /**
     * Adds a file.
     * @param name the field
     * @param file the file; null leaves the field out
     * @return this form
     */
    public MultipartBody file(String name, Path file) {
        if (file == null) {
            return this;
        }
        String filename = file.getFileName().toString().replace("\"", "%22");
        try {
            parts.add(BodyPublishers.ofString(head(name, "; filename=\"" + filename + "\"")
                    + "Content-Type: application/octet-stream" + LINE + LINE));
            parts.add(BodyPublishers.ofFile(file));
            parts.add(BodyPublishers.ofString(LINE));
        } catch (FileNotFoundException e) {
            throw new UncheckedIOException("The file could not be read: " + file.getFileName(), e);
        }
        return this;
    }

    private String head(String name, String more) {
        return "--" + boundary + LINE + "Content-Disposition: form-data; name=\"" + name + "\"" + more + LINE;
    }

    String contentType() {
        return "multipart/form-data; boundary=" + boundary;
    }

    BodyPublisher publisher() {
        List<BodyPublisher> whole = new ArrayList<>(parts);
        whole.add(BodyPublishers.ofString("--" + boundary + "--" + LINE));
        return BodyPublishers.concat(whole.toArray(BodyPublisher[]::new));
    }
}
