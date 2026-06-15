package app;

import java.io.BufferedOutputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;

public class AppTest {
    public static void main(String[] args) {
        try (BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(FileDescriptor.out))) {

            long timeStart = System.currentTimeMillis(), timeStop;
            for (int i = 0; i < 10; i++) {
                App.main(new String[]{"media/HSR2.mp4", "-v"});
                timeStop = System.currentTimeMillis();
                out.write((byte) (timeStop - timeStart));
                out.write((byte) '\n');
                timeStart = timeStop;
            }
            out.flush();

        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
