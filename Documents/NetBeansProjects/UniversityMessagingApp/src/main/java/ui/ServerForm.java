package ui;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import service.Protocol;
import service.ServerCore;

public class ServerForm extends JFrame implements ServerCore.Listener {

    private static final Path FILE_DIR = Paths.get("server_files");
    private static final String TARGET_ALL_DISPLAY = "همه";

    private final ServerCore core = new ServerCore(this);

    private JLabel lblLogo;
    private JTextArea txtChat;
    private JButton btnStart, btnClose, btnSend, btnSendFile;
    private JTextArea txtMessage;
    private JComboBox<String> cmbTarget;

    public ServerForm() {
        initComponents();
        setLocationRelativeTo(null);
        updateControls(false);
    }

    private void updateControls(boolean running) {
        btnStart.setEnabled(!running);
        btnClose.setEnabled(running);
        btnSend.setEnabled(running);
        btnSendFile.setEnabled(running);
        txtMessage.setEnabled(running);
    }

    // ---- ServerCore.Listener ----------------------------------------
    @Override public void onLog(String line) {
        SwingUtilities.invokeLater(() -> {
            txtChat.append(line + "\n");
            txtChat.setCaretPosition(txtChat.getDocument().getLength());
        });
    }

    @Override public void onUsersChanged(String csv) {
        SwingUtilities.invokeLater(() -> {
            Object sel = cmbTarget.getSelectedItem();
            cmbTarget.removeAllItems();
            cmbTarget.addItem(TARGET_ALL_DISPLAY);
            if (!csv.isEmpty())
                for (String n : csv.split(",")) cmbTarget.addItem(n);
            if (sel != null) cmbTarget.setSelectedItem(sel);
        });
    }

    // ---- Server control ---------------------------------------------
    private void startServer() {
        try {
            Files.createDirectories(FILE_DIR);
            core.start();
            updateControls(true);
        } catch (IOException e) {
            onLog("شروع سرور ناموفق بود: " + e.getMessage());
        }
    }

    private void closeServer() {
        core.stop();
        updateControls(false);
    }

    private String selectedTargetCode() {
        Object sel = cmbTarget.getSelectedItem();
        if (sel == null) return "ALL";
        String display = sel.toString();
        return TARGET_ALL_DISPLAY.equals(display) ? "ALL" : display;
    }

    // ---- Sending from the server ------------------------------------
    private void sendMessage() {
        String text = txtMessage.getText().trim();
        if (text.isEmpty() || !core.isRunning()) return;
        String to = selectedTargetCode();
        if (!core.routeMessage("Server", to, text, null)) {
            onLog("! کاربر '" + to + "' آنلاین نیست.");
            return;
        }
        onLog("شما → " + to + ": " + text);
        txtMessage.setText("");
        txtMessage.requestFocusInWindow();
    }

    private void sendFile() {
        if (!core.isRunning()) return;
        JFileChooser fc = new JFileChooser();
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        final Path file = fc.getSelectedFile().toPath();
        final String to = selectedTargetCode();
        new Thread(() -> {
            try {
                long size = Files.size(file);
                if (size > Protocol.MAX_FILE_SIZE) {
                    onLog("! فایل بیش از حد بزرگ است (حداکثر ۱۰۰ میګابایټ).");
                    return;
                }
                String name = Protocol.safeName(file.getFileName().toString());
                if (core.routeFile("Server", to, name, file, null))
                    onLog("شما → " + to + ": فایل '" + name + "' (" + size + " بایت)");
                else
                    onLog("! کاربر '" + to + "' آنلاین نیست.");
            } catch (IOException e) {
                onLog("! ارسال فایل ناموفق بود: " + e.getMessage());
            }
        }).start();
    }

    // ---- Enter-to-send on a JTextArea -------------------------------
    private void installEnterToSend(JTextArea area, Runnable action) {
        InputMap im = area.getInputMap();
        ActionMap am = area.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send-message");
        am.put("send-message", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK),
               "insert-newline");
        am.put("insert-newline", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                area.replaceSelection("\n");
            }
        });
    }

    // ---- Resource helpers -------------------------------------------
    private URL firstResource(String... paths) {
        for (String p : paths) {
            URL url = getClass().getResource(p);
            if (url != null) return url;
        }
        return null;
    }

    private URL logoURL() {
        return firstResource("/logo.jpg", "/resources/logo.jpg", "/ImagePack/logo.jpg");
    }

    private URL iconURL() {
        URL u = firstResource("/icon.ico", "/resources/icon.ico");
        return u != null ? u : logoURL();
    }

    // ---- GUI --------------------------------------------------------
    private void initComponents() {
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setTitle("برنامه ارسال و دریافت پیام و فایل پوهنتون خصوصی غرجستان - بخش سرور");

        URL iconU = iconURL();
        if (iconU != null) setIconImage(new ImageIcon(iconU).getImage());

        Font base    = new Font("Segoe UI", Font.PLAIN, 13);
        Font baseBig = new Font("Segoe UI", Font.PLAIN, 14);
        Font btnFont = new Font("Segoe UI", Font.BOLD, 13);
        Font title1F = new Font("Segoe UI", Font.BOLD, 17);
        Font title2F = new Font("Segoe UI", Font.PLAIN, 13);

        // Header
        URL logoU = logoURL();
        lblLogo = new JLabel();
        if (logoU != null) {
            ImageIcon raw = new ImageIcon(logoU);
            Image scaled = raw.getImage().getScaledInstance(64, 64, Image.SCALE_SMOOTH);
            lblLogo.setIcon(new ImageIcon(scaled));
            lblLogo.setBorder(new EmptyBorder(0, 0, 0, 12));
        }

        JLabel title1 = new JLabel("برنامه ارسال و دریافت پیام و فایل");
        title1.setFont(title1F);
        title1.setForeground(new Color(0x1F, 0x3A, 0x5F));
        title1.setHorizontalAlignment(SwingConstants.RIGHT);

        JLabel title2 = new JLabel("پوهنتون خصوصی غرجستان — بخش سرور");
        title2.setFont(title2F);
        title2.setForeground(new Color(0x55, 0x55, 0x55));
        title2.setHorizontalAlignment(SwingConstants.RIGHT);

        JPanel titlePanel = new JPanel(new GridLayout(2, 1, 0, 2));
        titlePanel.setOpaque(false);
        titlePanel.add(title1);
        titlePanel.add(title2);

        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setBorder(new EmptyBorder(0, 0, 4, 0));
        if (logoU != null) header.add(lblLogo, BorderLayout.WEST);
        header.add(titlePanel, BorderLayout.CENTER);

        // Start / Close buttons
        btnStart = new JButton("شروع سرور");
        btnStart.setFont(btnFont);
        btnStart.addActionListener(e -> startServer());

        btnClose = new JButton("بستن سرور");
        btnClose.setFont(btnFont);
        btnClose.addActionListener(e -> closeServer());

        JPanel controlBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controlBar.add(btnStart);
        controlBar.add(btnClose);

        JPanel north = new JPanel(new BorderLayout(0, 6));
        north.add(header, BorderLayout.NORTH);
        north.add(controlBar, BorderLayout.SOUTH);

        // Chat area
        txtChat = new JTextArea(10, 40);
        txtChat.setEditable(false);
        txtChat.setLineWrap(true);
        txtChat.setWrapStyleWord(true);
        txtChat.setFont(base);
        txtChat.setBackground(new Color(0xFA, 0xFA, 0xFA));
        JScrollPane chatScroll = new JScrollPane(txtChat);
        chatScroll.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(new Color(0xBF, 0xBF, 0xBF)),
            "گفتگو",
            TitledBorder.RIGHT, TitledBorder.TOP,
            new Font("Segoe UI", Font.BOLD, 12),
            new Color(0x1F, 0x3A, 0x5F)));
        chatScroll.setPreferredSize(new Dimension(580, 260));

        // Target selector
        cmbTarget = new JComboBox<>(new String[]{TARGET_ALL_DISPLAY});
        cmbTarget.setFont(baseBig);
        cmbTarget.setPrototypeDisplayValue("MMMMMMMMMMMMMMMMMMMM");

        JLabel lblTarget = new JLabel("هدف:");
        lblTarget.setFont(base);

        JPanel targetRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        targetRow.add(lblTarget);
        targetRow.add(cmbTarget);

        JLabel msgHint = new JLabel("پیام خود را بنویسید — Enter ارسال، Shift+Enter خط جدید");
        msgHint.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        msgHint.setForeground(new Color(0x80, 0x80, 0x80));

        JPanel topOfInput = new JPanel(new BorderLayout(0, 2));
        topOfInput.add(targetRow, BorderLayout.NORTH);
        topOfInput.add(msgHint, BorderLayout.SOUTH);

        // Message field (bigger, multi-line)
        txtMessage = new JTextArea(3, 40);
        txtMessage.setFont(baseBig);
        txtMessage.setLineWrap(true);
        txtMessage.setWrapStyleWord(true);
        txtMessage.setToolTipText(
            "پیام خود را بنویسید و Enter را بزنید. برای خط جدید Shift+Enter.");
        installEnterToSend(txtMessage, this::sendMessage);
        JScrollPane msgScroll = new JScrollPane(txtMessage);
        msgScroll.setPreferredSize(new Dimension(580, 90));

        // Send buttons
        btnSend = new JButton("ارسال");
        btnSend.setFont(btnFont);
        btnSend.addActionListener(e -> sendMessage());

        btnSendFile = new JButton("ارسال فایل");
        btnSendFile.setFont(btnFont);
        btnSendFile.addActionListener(e -> sendFile());

        JPanel buttonsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttonsRow.add(btnSend);
        buttonsRow.add(btnSendFile);

        JPanel inputArea = new JPanel(new BorderLayout(0, 6));
        inputArea.add(topOfInput, BorderLayout.NORTH);
        inputArea.add(msgScroll, BorderLayout.CENTER);
        inputArea.add(buttonsRow, BorderLayout.SOUTH);

        // Root
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBorder(new EmptyBorder(14, 16, 14, 16));
        root.add(north, BorderLayout.NORTH);
        root.add(chatScroll, BorderLayout.CENTER);
        root.add(inputArea, BorderLayout.SOUTH);

        setContentPane(root);
        applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        pack();
        setMinimumSize(getSize());
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.forLanguageTag("fa-AF"));
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels())
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName()); break;
                }
        } catch (Exception ex) { ex.printStackTrace(); }
        java.awt.EventQueue.invokeLater(() -> new ServerForm().setVisible(true));
    }
}