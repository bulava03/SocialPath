package com.socialpath.desktop.ui;

import java.awt.geom.AffineTransform;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** How the camera was held, as noted in a JPEG file (EXIF tag 0x0112): a number from 1 to 8. */
final class ExifOrientation {

    static final int UPRIGHT = 1;
    private static final int LAST = 8;
    private static final int JPEG = 0xFFD8;
    private static final int APP1 = 0xFFE1;
    private static final int START_OF_SCAN = 0xFFDA;
    private static final int EXIF = 0x45786966;
    private static final int TAG = 0x0112;
    private static final int ENTRY_LENGTH = 12;

    private ExifOrientation() {
    }

    /**
     * Reads the note.
     * @param file a picture file
     * @return the orientation, UPRIGHT when nothing usable is noted
     */
    static int of(byte[] file) {
        try {
            ByteBuffer data = ByteBuffer.wrap(file);
            if (Short.toUnsignedInt(data.getShort()) != JPEG) {
                return UPRIGHT;
            }
            int marker = Short.toUnsignedInt(data.getShort());
            while (marker != START_OF_SCAN && marker >>> 8 == 0xFF) {
                int next = data.position() + Short.toUnsignedInt(data.getShort());
                if (marker == APP1 && data.getInt() == EXIF) {
                    data.getShort();
                    return read(data.slice(data.position(), next - data.position()));
                }
                data.position(next);
                marker = Short.toUnsignedInt(data.getShort());
            }
        } catch (BufferUnderflowException | IllegalArgumentException | IndexOutOfBoundsException e) {
            // A damaged or cut file: shown as it is.
            return UPRIGHT;
        }
        return UPRIGHT;
    }

    private static int read(ByteBuffer tiff) {
        tiff.order(tiff.getShort(0) == 0x4949 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        int directory = tiff.getInt(4);
        int entries = Short.toUnsignedInt(tiff.getShort(directory));
        for (int i = 0; i < entries; i++) {
            int entry = directory + 2 + i * ENTRY_LENGTH;
            if (Short.toUnsignedInt(tiff.getShort(entry)) == TAG) {
                int value = Short.toUnsignedInt(tiff.getShort(entry + 8));
                return value >= UPRIGHT && value <= LAST ? value : UPRIGHT;
            }
        }
        return UPRIGHT;
    }

    /**
     * What puts a picture upright.
     * @param orientation the noted orientation
     * @param width the width of the picture as stored
     * @param height the height of the picture as stored
     * @return the transform
     */
    static AffineTransform transform(int orientation, int width, int height) {
        return switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, width, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, width, height);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, height);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, height, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, height, width);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, width);
            default -> new AffineTransform();
        };
    }
}
