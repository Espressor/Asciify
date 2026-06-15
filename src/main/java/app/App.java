package app;

import org.bytedeco.ffmpeg.global.avutil;
import org.bytedeco.javacv.FFmpegFrameGrabber;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

public class App {

    public static void main(String[] args) {

        // Disable log messages from ffmpeg
        avutil.av_log_set_level(avutil.AV_LOG_QUIET);

        // Parse arguments
        if (args.length == 0 || args[0].equals("-h") || args[0].equals("-help")) {
            printHelpMessage();
            return;
        }
        String source = args[0];

        boolean isVideo = false;
        String palette = " `.'-,:!;>i|?lx({]IXH$0#%@&";
        Preferences prefs = Preferences.DEFAULT;

        for (int i = 1; i < args.length; i++) {
            var arg = args[i].split("=");
            try {
                switch (arg[0]) {
                    case "-v" -> isVideo = true;
                    case "--palette" -> palette = arg[1];
                    case "--prefs" -> prefs = Preferences.fromString(arg[1]);
                    default ->
                            System.out.println("Invalid argument: " + args[i] + ". Enter 'asciify -help' to view usage.");
                }
            } catch (ArrayIndexOutOfBoundsException e) {
                System.out.println("Invalid argument: " + args[i] + ". Enter 'asciify -help' to view usage.");
                return;
            }
        }

        // Transform a video/image
        ImageTransformer transformer = new ImageTransformer(palette, prefs);
        File srcFile = new File(source);
        if (!srcFile.exists())
            System.out.printf("The file '%s' is inaccessible.", srcFile.getName());
        if (isVideo)
            processVideo(transformer, srcFile);
        else
            processImage(transformer, srcFile);
    }

    // todo: write usage manual
    private static void printHelpMessage() {
        System.out.println("""
                usage: asciify
                \t
                """);
    }

    private static void processImage(ImageTransformer transformer, File source) {

        BufferedImage rawImage;
        try {
            rawImage = ImageIO.read(source);
        } catch (IOException e) {
            System.out.printf("Cannot read the file: '%s'.\n", source.getName());
            return;
        }
        if (rawImage == null) {
            System.out.printf("File '%s' is probably not an image.\n", source.getName());
            return;
        }

        // Convert an image to rgb-based one
        BufferedImage image = new BufferedImage(rawImage.getWidth(), rawImage.getHeight(), BufferedImage.TYPE_INT_RGB);
        image.getGraphics().drawImage(rawImage, 0, 0, null);

        byte[] result = transformer.basicImageTransform(image);

        try {
            System.out.write(result);
        } catch (IOException e) {
            System.out.printf("Output error: '%s.'", e.getMessage());
        }
    }

    private static void processVideo(ImageTransformer transformer, File source) {

        // clear console ansi code
        final byte[] clearFrame = new byte[]{(byte) '\033', (byte) '[', (byte) '2', (byte) 'J'};

        // move cursor to console start ansi code
        final byte[] newFrame = new byte[]{(byte) '\033', (byte) '[', (byte) 'H'};

        FFmpegFrameGrabber grabber = new FFmpegFrameGrabber(source);
        var out = new FileOutputStream(FileDescriptor.out);

        // Transformed frames are passed through blocking queue
        var outputQueue = new ArrayBlockingQueue<byte[]>(2);
        var processingThread = new Thread(() -> transformer.basicVideoTransform(grabber, outputQueue));
        processingThread.start();

        try {
            try {
                grabber.start();
            } catch (IOException e) {
                System.out.println("Cannot read the video: " + source);
            }
            out.write(clearFrame);
            out.write(newFrame);

            int frameDuration = (int) (1000 / grabber.getFrameRate());
            System.out.println("Frame duration: " + frameDuration);
            System.out.println("Frame rate: " + grabber.getFrameRate());

            long frameStart = System.currentTimeMillis();

            while (processingThread.isAlive()) {
                final var transformedFrame = outputQueue.poll(400, TimeUnit.MILLISECONDS);
                if (transformedFrame == null)
                    break;

                Thread.sleep(Math.max(0, frameDuration - (System.currentTimeMillis() - frameStart)));
                frameStart = System.currentTimeMillis();

                out.write(newFrame);
                out.write(transformedFrame);
            }

            out.write(clearFrame);
            out.write(newFrame);
            grabber.release();
            out.close();

        } catch (IOException e) {
            System.out.printf("Output error: '%s.'", e.getMessage());
        } catch (InterruptedException e) {
            System.out.println("Interrupted.");
        } finally {
            processingThread.interrupt();
        }
    }
}
