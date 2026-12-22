package com.socialpath.desktop.ui;

import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Turns a picture file into an image no larger than needed. JavaFX reads
 * most files itself. WebP goes through ImageIO, and so do photos that were
 * taken with the camera turned: the turn is noted in the file (EXIF), and
 * unlike a browser JavaFX does not look there.
 */
final class ImageDecoder {

    private ImageDecoder() {
    }

    /**
     * Reads a picture.
     * @param file the file's content
     * @param size the longest side at most, in pixels
     * @return the picture
     * @throws IOException when it is not a picture that can be read
     */
    static Image decode(byte[] file, int size) throws IOException {
        int orientation = ExifOrientation.of(file);
        if (orientation == ExifOrientation.UPRIGHT) {
            Image image = decodeByJavaFx(file, size);
            if (!image.isError()) {
                return image;
            }
        }
        BufferedImage picture = ImageIO.read(new ByteArrayInputStream(file));
        if (picture == null) {
            throw new IOException("Not a readable picture");
        }
        return toFx(turn(shrink(picture, size), orientation));
    }

    private static Image decodeByJavaFx(byte[] file, int size) {
        Image full = new Image(new ByteArrayInputStream(file));
        if (full.isError() || Math.max(full.getWidth(), full.getHeight()) <= size) {
            return full;
        }
        return new Image(new ByteArrayInputStream(file), size, size, true, true);
    }

    static BufferedImage shrink(BufferedImage picture, int size) {
        double scale = Math.min(1, (double) size / Math.max(picture.getWidth(), picture.getHeight()));
        return draw(picture, (int) Math.max(1, Math.round(picture.getWidth() * scale)),
                (int) Math.max(1, Math.round(picture.getHeight() * scale)), AffineTransform.getScaleInstance(scale, scale));
    }

    static BufferedImage turn(BufferedImage picture, int orientation) {
        if (orientation == ExifOrientation.UPRIGHT) {
            return picture;
        }
        int width = picture.getWidth();
        int height = picture.getHeight();
        boolean onItsSide = orientation >= 5;
        return draw(picture, onItsSide ? height : width, onItsSide ? width : height,
                ExifOrientation.transform(orientation, width, height));
    }

    private static BufferedImage draw(BufferedImage picture, int width, int height, AffineTransform transform) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(picture, transform, null);
        graphics.dispose();
        return result;
    }

    private static Image toFx(BufferedImage picture) {
        int width = picture.getWidth();
        int height = picture.getHeight();
        int[] pixels = picture.getRGB(0, 0, width, height, null, 0, width);
        WritableImage image = new WritableImage(width, height);
        image.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        return image;
    }
}
