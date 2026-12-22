package service;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** One instance per connected client; one thread per instance. */
public class ClientHandler implements Runnable {

    private static final Path FILE_DIR = Paths.get("server_files");

    private final Socket socket;
    private final ServerCore core;
    private DataInputStream in;
    private DataOutputStream out;
    private String username;

    ClientHandler(Socket socket, ServerCore core) {
        this.socket = socket;
        this.core = core;
    }

    synchronized void send(String type, String text) throws IOException {
        out.writeUTF(type);
        out.writeUTF(text);
        out.flush();
    }
    void safeSend(String type, String text) {
        try { send(type, text); } catch (IOException ignored) {}
    }

    synchronized void sendMessage(String from, String text) throws IOException {
        out.writeUTF("MSG");
        out.writeUTF(from);
        out.writeUTF(text);
        out.flush();
    }
    void safeSendMessage(String from, String text) {
        try { sendMessage(from, text); } catch (IOException ignored) {}
    }

    synchronized void sendFile(String from, String fileName, Path file) throws IOException {
        out.writeUTF("FILE");
        out.writeUTF(from);
        out.writeUTF(fileName);
        out.writeLong(Files.size(file));
        Files.copy(file, out);
        out.flush();
    }

    void close() {
        try { socket.close(); } catch (IOException ignored) {}
    }

    @Override
    public void run() {
        try (Socket s = socket) {
            in  = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));

            String requested = in.readUTF().trim();
            String key = requested.toLowerCase();
            if (!requested.matches("\\w{1,20}")
                    || key.equals("all") || key.equals("server")
                    || !core.registerClient(key, this)) {
                safeSend("ERROR","نام کاربری نامعتبر یا تکراری است (حروف لاتین، اعداد، _؛ حداکثر ۲۰ کاراکتر).");
                return;
            }
            username = key;
            core.log(requested + " وصل شد از " + s.getInetAddress().getHostAddress());
            safeSend("INFO","خوش آمدید، " + requested + "!");

            while (true) {
                String cmd = in.readUTF();
                switch (cmd) {
                    case "MSG":  handleMessage(); break;
                    case "FILE": handleFile();    break;
                    default:     safeSend("ERROR", "Unknown command: " + cmd);
                }
            }
        } catch (IOException e) {
            // client disconnected or server closed
        } finally {
            if (username != null) {
                core.unregisterClient(username);
                core.log(username + " قطع شد.");
            }
        }
    }

    private void handleMessage() throws IOException {
        String to   = in.readUTF().trim();
        String text = in.readUTF();
        if (to.equalsIgnoreCase("SERVER")) {
            core.log(username + ": " + text);
            return;
        }
        if (core.routeMessage(username, to, text, this))
            core.log(username + " → " + to + ": " + text);
        else
            safeSend("ERROR",  	"کاربر '" + to + "' آنلاین نیست.");
    }

    private void handleFile() throws IOException {
        String to       = in.readUTF().trim();
        String fileName = Protocol.safeName(in.readUTF());
        long   size     = in.readLong();

        Path stored = FileRouter.receiveOrReject(in, fileName, size, FILE_DIR,
                                                  msg -> safeSend("ERROR", msg));
        if (stored == null) return;

        if (to.equalsIgnoreCase("SERVER")) {
            core.log(username + " sent file '" + fileName + "' (" + size
                    + " bytes) -> saved to " + stored.toAbsolutePath());
            safeSend("INFO", "فایل '" + fileName + "' به سرور تحویل شد.");
            return;
        }
        if (core.routeFile(username, to, fileName, stored, this)) {
            core.log(username + " → " + to + ": فایل '" + fileName + "' (" + size + " بایت)");
            safeSend("INFO","فایل '" + fileName + "' به " + to + " ارسال شد.");
        } else {
            safeSend("ERROR",	"کاربر '" + to + "' آنلاین نیست.");
        }
    }
}