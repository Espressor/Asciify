package app;

import org.bytedeco.javacv.FFmpegFrameGrabber;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.Java2DFrameConverter;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.concurrent.BlockingQueue;

public class ImageTransformer {

    private final char[] palette;

    private final int charWidth;
    private final int charHeight;

    private final int width;

    public ImageTransformer(String palette, Preferences prefs) {
        this.palette = palette.toCharArray();
        this.charWidth = prefs.charWidth();
        this.charHeight = prefs.charHeight();
        this.width = prefs.width();
    }

    // Main image transforming method
    public byte[] basicImageTransform(BufferedImage image) {

        int width = image.getWidth();
        int height = image.getHeight();
        int xStep = width * charWidth / this.width;
        int yStep = width * charHeight / this.width;

        int[] rgbArray = new int[width * height];
        image.getRGB(0, 0, width, height, rgbArray, 0, width);

        return basicRawFrameTransform(width, height, xStep, yStep, rgbArray);
    }

    // Main video transforming method
    public void basicVideoTransform(FFmpegFrameGrabber grabber, BlockingQueue<byte[]> outputQueue) {

        try (Java2DFrameConverter converter = new Java2DFrameConverter()) {
            Frame frame;
            while ((frame = grabber.grabImage()) != null)
                outputQueue.put(basicImageTransform(converter.convert(frame)));

        } catch (IOException e) {
            System.out.println("Cannot read next video frame.");
        } catch (InterruptedException e) {
            System.out.println("Processing thread interrupted.");
        }
    }

    // Frame transform from a pixel array
    private byte[] basicRawFrameTransform(int width, int height, int stepX, int stepY, int[] pixels) {

        byte[] buffer = new byte[(height / stepY + 1) * (width / stepX + 1) + (height / stepY + 1)];
        int ptr = 0;

        for (int y = 0; y < height; y += stepY) {
            for (int x = 0; x < width; x += stepX) {

                final int endX = Math.min(x + stepX, width);
                final int endY = Math.min(y + stepY, height);

                buffer[ptr++] = transformBlock(pixels, x, y, endX, endY, width);

            }
            buffer[ptr++] = (byte) '\n';
        }
        return buffer;
    }

    // One block transform (produces one symbol)
    private byte transformBlock(int[] pixels, int startX, int startY, int endX, int endY, int fullWidth) {
        long midColor = 0;

        for (int y = startY; y < endY; y++) {
            final int rowOffset = y * fullWidth;
            for (int x = startX; x < endX; x++) {

                final int rgb = pixels[rowOffset + x];
                final int r = (rgb >> 16) & 0xFF;
                final int g = (rgb >> 8) & 0xFF;
                final int b = (rgb) & 0xFF;

                midColor += (r + g + b) / 3;
            }
        }

        midColor /= (long) (endX - startX) * (endY - startY);

        int index = (int) Math.min((midColor * palette.length) >> 8, palette.length - 1);
        return (byte) (palette[index]);
    }
}
