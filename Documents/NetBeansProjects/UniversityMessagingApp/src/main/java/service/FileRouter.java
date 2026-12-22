package service;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/** Reads a file from a socket stream. Rejects oversized files by draining them. */
public final class FileRouter {
    private static final int BUF = 4096;

    private FileRouter() {}

    /**
     * @return the stored Path, or null if the file was rejected (caller should not route).
     */
    public static Path receiveOrReject(InputStream in, String fileName, long size,
                                       Path directory, Consumer<String> errorCallback)
            throws IOException {
        if (size < 0) throw new IOException("اندازه فایل غیر معتبر");
        if (size > Protocol.MAX_FILE_SIZE) {
            skipFully(in, size);
            errorCallback.accept("فایل رد شد: بیش از حد بزرگ (حداکثر ۱۰۰ میګابایټ).");
            return null;
        }
        Files.createDirectories(directory);
        Path stored = directory.resolve(System.currentTimeMillis() + "_" + fileName);
        try (OutputStream fos = Files.newOutputStream(stored)) {
            copyExactly(in, fos, size);
        }
        return stored;
    }

    private static void copyExactly(InputStream in, OutputStream out, long size)
            throws IOException {
        byte[] buf = new byte[BUF];
        long remaining = size;
        while (remaining > 0) {
            int n = in.read(buf, 0, (int) Math.min(buf.length, remaining));
            if (n < 0) throw new EOFException("Connection lost during file transfer");
            out.write(buf, 0, n);
            remaining -= n;
        }
    }

    public static void skipFully(InputStream in, long n) throws IOException {
        byte[] buf = new byte[BUF];
        while (n > 0) {
            int r = in.read(buf, 0, (int) Math.min(buf.length, n));
            if (r < 0) throw new EOFException();
            n -= r;
        }
    }
}