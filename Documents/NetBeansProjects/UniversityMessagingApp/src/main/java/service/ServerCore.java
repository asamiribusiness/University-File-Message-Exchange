package service;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/** Owns the ServerSocket and the client registry. Knows nothing about Swing. */
public class ServerCore {

    public interface Listener {
        void onLog(String line);
        void onUsersChanged(String csvUsernames);
    }

    private final Listener listener;
    private final ConcurrentHashMap<String, ClientHandler> clients = new ConcurrentHashMap<>();
    private ServerSocket server;
    private volatile boolean running = false;

    public ServerCore(Listener listener) {
        this.listener = listener;
    }

    public boolean isRunning() { return running; }

    public void start() throws IOException {
        if (running) return;
        server = new ServerSocket(Protocol.PORT);
        running = true;
        new Thread(this::acceptLoop, "accept-loop").start();
        listener.onLog("سرور روی پورت #" + Protocol.PORT
                + " راه‌اندازی شد\nدر انتظار اتصال کلاینت‌ها....");
    }

    public void stop() {
        if (!running) return;
        running = false;
        try {
            if (server != null) server.close();
        } catch (IOException e) {
            listener.onLog("Connection: " + e.getMessage());
        }
        server = null;
        for (ClientHandler h : clients.values()) h.close();
        clients.clear();
        refreshUsers();
        listener.onLog("سرور با موفقیت بسته شد!");
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket s = server.accept();
                new Thread(new ClientHandler(s, this),
                        "client-" + s.getInetAddress()).start();
            } catch (IOException e) {
                if (running) listener.onLog("اتصال: " + e.getMessage());
            }
        }
    }

    boolean registerClient(String username, ClientHandler handler) {
        if (clients.putIfAbsent(username, handler) != null) return false;
        refreshUsers();
        return true;
    }

    void unregisterClient(String username) {
        if (clients.remove(username) != null) refreshUsers();
    }

    ClientHandler findClient(String username) {
        return username == null ? null : clients.get(username.toLowerCase());
    }

    Set<String> onlineUsers() {
        return new TreeSet<>(clients.keySet());
    }

    void refreshUsers() {
        String csv = String.join(",", onlineUsers()); // snapshot BEFORE invokeLater
        for (ClientHandler h : clients.values()) h.safeSend("USERS", csv);
        listener.onUsersChanged(csv);
    }

    void log(String line) { listener.onLog(line); }

    public boolean routeMessage(String from, String to, String text, ClientHandler sender) {
        if (to.equalsIgnoreCase("ALL")) {
            for (ClientHandler h : clients.values())
                if (h != sender) h.safeSendMessage(from, text);
            return true;
        }
        ClientHandler target = findClient(to);
        if (target == null) return false;
        target.safeSendMessage(from + " (private)", text);
        return true;
    }

    public boolean routeFile(String from, String to, String fileName, Path file,
                             ClientHandler sender) {
        if (to.equalsIgnoreCase("ALL")) {
            for (ClientHandler h : clients.values()) {
                if (h == sender) continue;
                try { h.sendFile(from, fileName, file); } catch (IOException ignored) {}
            }
            return true;
        }
        ClientHandler target = findClient(to);
        if (target == null) return false;
        try {
            target.sendFile(from, fileName, file);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}