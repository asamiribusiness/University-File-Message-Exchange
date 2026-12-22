package service;

import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class ClientConnection {

    public interface Listener {
        void onLog(String line);
        void onConnected(String name);
        void onDisconnected(boolean wasConnected);
        void onUsersChanged(String csv);
    }

    private final String host, name;
    private final Listener listener;
    private Socket socket;
    private DataInputStream  in;
    private DataOutputStream out;
    private volatile boolean connected = false;

    public ClientConnection(String host, String name, Listener listener) {
        this.host = host; this.name = name; this.listener = listener;
    }

    public boolean isConnected() { return connected; }

    public void connect() {
        new Thread(() -> {
            boolean everConnected = false;
            try {
                Socket s = new Socket();
                s.connect(new InetSocketAddress(host, Protocol.PORT), 5000);
                socket = s;
                in  = new DataInputStream(new BufferedInputStream(s.getInputStream()));
                out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
                out.writeUTF(name); out.flush();
                connected = true; everConnected = true;
                listener.onConnected(name);
                readLoop();
            } catch (IOException e) {
                listener.onLog(everConnected
                        ? 	"سرور اتصال را قطع کرد."
                        : "اتصال ناموفق بود: " + e.getMessage());
            } finally {
                connected = false;
                listener.onDisconnected(everConnected);
            }
        }).start();
    }

    public void disconnect() {
        connected = false;
        try { if (socket != null && !socket.isClosed()) socket.close(); }
        catch (IOException e) { listener.onLog(	"اتصال: " + e.getMessage()); }
    }

    private void readLoop() throws IOException {
        while (connected) {
            String type = in.readUTF();
            switch (type) {
                case "MSG": {
                    String from = in.readUTF();
                    listener.onLog(from + ": " + in.readUTF());
                    break;
                }
                case "FILE": receiveFile(); break;
                case "INFO":  listener.onLog("* " + in.readUTF()); break;
                case "ERROR": listener.onLog("! " + in.readUTF()); break;
                case "USERS": listener.onUsersChanged(in.readUTF()); break;
                default:      listener.onLog(	"نوع پیغام ناشناخته: " + type);
            }
        }
    }

    private void receiveFile() throws IOException {
        String from = in.readUTF();
        String name = Protocol.safeName(in.readUTF());
        long   size = in.readLong();
        Path target = FileReceiver.receive(in, name, size, Paths.get("downloads"));
        listener.onLog("* Received file '" + name + "' from " + from
                + " -> " + target.toAbsolutePath());
    }

    public void sendMessage(String to, String text) throws IOException {
        synchronized (out) {
            out.writeUTF("MSG"); out.writeUTF(to); out.writeUTF(text); out.flush();
        }
    }

    public void sendFile(String to, Path file) throws IOException {
        long size = Files.size(file);
        if (size > Protocol.MAX_FILE_SIZE)
            throw new IOException("File too large (max 100 MB).");
        String name = Protocol.safeName(file.getFileName().toString());
        synchronized (out) {
            out.writeUTF("FILE"); out.writeUTF(to); out.writeUTF(name);
            out.writeLong(size); Files.copy(file, out); out.flush();
        }
    }
}