package service;

/** Shared constants and filename sanitizer used by both server and client. */
public final class Protocol {
    public static final int PORT = 12345;
    public static final long MAX_FILE_SIZE = 100L * 1024 * 1024; // 100 MB

    private Protocol() {}

    /** Replace path separators and control chars; reject "." and "..". */
    public static String safeName(String n) {
        n = n.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (n.isEmpty() || n.equals(".") || n.equals("..")) n = "file";
        return n;
    }
}