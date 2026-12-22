package service;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class FileReceiver {
    private static final int BUF = 4096;
    private FileReceiver() {}

    public static Path receive(InputStream in, String name, long size, Path directory)
            throws IOException {
        Files.createDirectories(directory);
        Path target = directory.resolve(name);
        int i = 1;
        while (Files.exists(target)) target = directory.resolve((i++) + "_" + name);

        try (OutputStream fos = Files.newOutputStream(target)) {
            byte[] buf = new byte[BUF];
            long remaining = size;
            while (remaining > 0) {
                int n = in.read(buf, 0, (int) Math.min(buf.length, remaining));
                if (n < 0) throw new EOFException("Connection lost during file transfer");
                fos.write(buf, 0, n);
                remaining -= n;
            }
        }
        return target;
    }
}