package com.socialpath.desktop.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageDecoderTest {

    private static byte[] jpegWith(int orientation, ByteOrder order) throws IOException {
        ByteArrayOutputStream plain = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB), "jpg", plain);
        byte[] jpeg = plain.toByteArray();
        ByteBuffer tiff = ByteBuffer.allocate(26).order(order);
        tiff.put((order == ByteOrder.LITTLE_ENDIAN ? "II" : "MM").getBytes()).putShort((short) 42).putInt(8);
        tiff.putShort((short) 1).putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation);
        ByteBuffer file = ByteBuffer.allocate(jpeg.length + 36);
        file.putShort((short) 0xFFD8).putShort((short) 0xFFE1).putShort((short) 34).put("Exif".getBytes())
                .putShort((short) 0).put(tiff.array());
        return file.put(jpeg, 2, jpeg.length - 2).array();
    }

    @Test
    void orientation_IsReadInBothByteOrders() throws IOException {
        for (int orientation = 1; orientation <= 8; orientation++) {
            assertEquals(orientation, ExifOrientation.of(jpegWith(orientation, ByteOrder.LITTLE_ENDIAN)));
            assertEquals(orientation, ExifOrientation.of(jpegWith(orientation, ByteOrder.BIG_ENDIAN)));
        }
    }

    @Test
    void orientation_OfAnythingElse_IsUpright() throws IOException {
        byte[] jpeg = jpegWith(6, ByteOrder.BIG_ENDIAN);
        assertEquals(1, ExifOrientation.of(jpegWith(77, ByteOrder.BIG_ENDIAN)));
        assertEquals(1, ExifOrientation.of(new byte[0]));
        assertEquals(1, ExifOrientation.of("not a picture".getBytes()));
        for (int length = 0; length < 38; length++) {
            assertEquals(1, ExifOrientation.of(Arrays.copyOf(jpeg, length)), "cut at " + length);
        }
    }

    /** The colours of the corners of a 3x2 picture, from the top left clockwise, once it is upright. */
    @ParameterizedTest
    @CsvSource({"1,1 2 3 4", "2,2 1 4 3", "3,3 4 1 2", "4,4 3 2 1", "5,1 4 3 2", "6,4 1 2 3", "7,3 2 1 4", "8,2 3 4 1"})
    void turn_PutsEveryCornerInItsPlace(int orientation, String expected) {
        BufferedImage stored = new BufferedImage(3, 2, BufferedImage.TYPE_INT_ARGB);
        int[][] corners = {{0, 0}, {2, 0}, {2, 1}, {0, 1}};
        for (int i = 0; i < corners.length; i++) {
            stored.setRGB(corners[i][0], corners[i][1], 0xFF000000 | (i + 1));
        }

        BufferedImage upright = ImageDecoder.turn(stored, orientation);

        int right = upright.getWidth() - 1;
        int bottom = upright.getHeight() - 1;
        assertEquals(orientation >= 5 ? 1 : 2, right);
        String found = (upright.getRGB(0, 0) & 0xFF) + " " + (upright.getRGB(right, 0) & 0xFF) + " "
                + (upright.getRGB(right, bottom) & 0xFF) + " " + (upright.getRGB(0, bottom) & 0xFF);
        assertEquals(expected, found);
    }

    @Test
    void shrink_KeepsProportionsAndNeverEnlarges() {
        BufferedImage small = ImageDecoder.shrink(new BufferedImage(400, 100, BufferedImage.TYPE_INT_RGB), 200);
        assertEquals(200, small.getWidth());
        assertEquals(50, small.getHeight());
        assertEquals(400, ImageDecoder.shrink(new BufferedImage(400, 100, BufferedImage.TYPE_INT_RGB), 900).getWidth());
        assertArrayEquals(new double[] {230, 460}, PhotoGrid.fit(1000, 2000, 800, 460));
    }

    @Test
    void webP_CanBeRead() {
        assertTrue(ImageIO.getImageReadersBySuffix("webp").hasNext());
    }
}
