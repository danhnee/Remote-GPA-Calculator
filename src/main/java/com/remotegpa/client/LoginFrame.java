package com.remotegpa.client;

import com.remotegpa.common.ProtocolConstants;
import com.remotegpa.common.Response;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Modern Java Swing Login & Registration screen using SwingWorker so TCP calls never freeze the UI.
 */
public class LoginFrame extends JFrame {

    private static final Color PRIMARY = new Color(30, 86, 160);
    private static final Color BG_LIGHT = new Color(245, 247, 251);
    private static final Color TEXT_MUTED = new Color(100, 110, 130);

    private final JTextField hostField = new JTextField(ProtocolConstants.DEFAULT_HOST, 14);
    private final JTextField portField = new JTextField(String.valueOf(ProtocolConstants.DEFAULT_PORT), 6);

    // Login inputs (pre-filled with seeded demo account for convenience)
    private final JTextField loginIdField = new JTextField("2180600001", 20);
    private final JPasswordField loginPassField = new JPasswordField("123456", 20);
    private final JButton loginButton = new JButton("Đăng nhập");

    // Register inputs
    private final JTextField regIdField = new JTextField(20);
    private final JTextField regNameField = new JTextField(20);
    private final JPasswordField regPassField = new JPasswordField(20);
    private final JButton registerButton = new JButton("Tạo tài khoản");

    private final JLabel statusLabel = new JLabel("Sẵn sàng kết nối TCP Server (Demo: 2180600001 / 123456)");

    public LoginFrame() {
        super("Remote GPA Calculator — Đăng nhập hệ thống");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(490, 440);
        setResizable(false);
        setLocationRelativeTo(null);
        initComponents();
    }

    private void initComponents() {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(BG_LIGHT);
        root.setBorder(BorderFactory.createEmptyBorder(16, 20, 14, 20));

        // Header banner
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBackground(PRIMARY);
        header.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JLabel title = new JLabel("REMOTE GPA CALCULATOR");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 19));

        JLabel subtitle = new JLabel("Dịch vụ tính điểm trung bình từ xa qua TCP Socket");
        subtitle.setForeground(new Color(215, 230, 250));
        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 12));

        header.add(title);
        header.add(Box.createVerticalStrut(4));
        header.add(subtitle);
        root.add(header, BorderLayout.NORTH);

        // Center: Server bar + Tabs
        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);

        JPanel serverPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        serverPanel.setBackground(Color.WHITE);
        serverPanel.setBorder(BorderFactory.createTitledBorder("Cấu hình kết nối Server (TCP)"));
        serverPanel.add(new JLabel("Host:"));
        serverPanel.add(hostField);
        serverPanel.add(new JLabel("Port:"));
        serverPanel.add(portField);
        center.add(serverPanel, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("SansSerif", Font.BOLD, 13));
        tabs.addTab("Đăng nhập", buildLoginTab());
        tabs.addTab("Đăng ký sinh viên", buildRegisterTab());
        center.add(tabs, BorderLayout.CENTER);

        root.add(center, BorderLayout.CENTER);

        // Status footer
        statusLabel.setForeground(TEXT_MUTED);
        statusLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));
        root.add(statusLabel, BorderLayout.SOUTH);

        setContentPane(root);
        getRootPane().setDefaultButton(loginButton);
    }

    private JPanel buildLoginTab() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        panel.add(new JLabel("MSSV:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(loginIdField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        panel.add(new JLabel("Mật khẩu:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(loginPassField, gbc);

        stylePrimaryButton(loginButton);
        loginButton.addActionListener(e -> performLogin());

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(14, 6, 4, 6);
        panel.add(loginButton, gbc);

        return panel;
    }

    private JPanel buildRegisterTab() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        panel.add(new JLabel("MSSV:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(regIdField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        panel.add(new JLabel("Họ và tên:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(regNameField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.weightx = 0;
        panel.add(new JLabel("Mật khẩu:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(regPassField, gbc);

        stylePrimaryButton(registerButton);
        registerButton.addActionListener(e -> performRegister());

        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(12, 6, 4, 6);
        panel.add(registerButton, gbc);

        return panel;
    }

    private void stylePrimaryButton(JButton btn) {
        btn.setBackground(PRIMARY);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setFont(new Font("SansSerif", Font.BOLD, 13));
        btn.setPreferredSize(new Dimension(180, 36));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private int parsePort() {
        try {
            int p = Integer.parseInt(portField.getText().trim());
            if (p <= 0 || p > 65535) {
                throw new NumberFormatException();
            }
            return p;
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Cổng kết nối (Port) phải là số từ 1 đến 65535.", "Lỗi cấu hình", JOptionPane.ERROR_MESSAGE);
            return -1;
        }
    }

    private void performLogin() {
        String host = hostField.getText().trim();
        int port = parsePort();
        if (port < 0) {
            return;
        }
        String mssv = loginIdField.getText().trim();
        String pass = new String(loginPassField.getPassword());
        if (mssv.isEmpty() || pass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập đầy đủ MSSV và mật khẩu.", "Thiếu thông tin", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setBusy(true, "Đang kết nối TCP Server " + host + ":" + port + "...");

        new SwingWorker<Response, Void>() {
            private NetworkClient client;

            @Override
            protected Response doInBackground() throws Exception {
                client = new NetworkClient(host, port);
                client.connect();
                return client.login(mssv, pass);
            }

            @Override
            protected void done() {
                setBusy(false, "Sẵn sàng");
                try {
                    Response resp = get();
                    if (resp != null && resp.isSuccess()) {
                        MainDashboardFrame dashboard = new MainDashboardFrame(client);
                        dashboard.setVisible(true);
                        dispose();
                    } else {
                        if (client != null) {
                            client.close();
                        }
                        String msg = resp != null ? resp.getMessage() : "Không nhận được phản hồi từ Server.";
                        statusLabel.setText("Đăng nhập thất bại: " + msg);
                        JOptionPane.showMessageDialog(LoginFrame.this, msg, "Đăng nhập thất bại", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    if (client != null) {
                        client.close();
                    }
                    String err = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
                    statusLabel.setText("Lỗi kết nối: " + err);
                    JOptionPane.showMessageDialog(LoginFrame.this,
                        "Không thể kết nối tới Server (" + host + ":" + port + "):\n" + err,
                        "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void performRegister() {
        String host = hostField.getText().trim();
        int port = parsePort();
        if (port < 0) {
            return;
        }
        String mssv = regIdField.getText().trim();
        String fullName = regNameField.getText().trim();
        String pass = new String(regPassField.getPassword());
        if (mssv.isEmpty() || fullName.isEmpty() || pass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập đầy đủ MSSV, Họ tên và Mật khẩu.", "Thiếu thông tin", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setBusy(true, "Đang gửi yêu cầu đăng ký tới Server...");

        new SwingWorker<Response, Void>() {
            @Override
            protected Response doInBackground() throws Exception {
                try (NetworkClient client = new NetworkClient(host, port)) {
                    client.connect();
                    return client.register(mssv, fullName, pass);
                }
            }

            @Override
            protected void done() {
                setBusy(false, "Sẵn sàng");
                try {
                    Response resp = get();
                    if (resp != null && resp.isSuccess()) {
                        loginIdField.setText(mssv);
                        loginPassField.setText(pass);
                        statusLabel.setText("Đăng ký thành công! Bạn có thể đăng nhập ngay.");
                        JOptionPane.showMessageDialog(LoginFrame.this,
                            resp.getMessage() + "\nMSSV: " + mssv,
                            "Thành công", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        String msg = resp != null ? resp.getMessage() : "Đăng ký thất bại.";
                        statusLabel.setText("Đăng ký thất bại: " + msg);
                        JOptionPane.showMessageDialog(LoginFrame.this, msg, "Lỗi đăng ký", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    String err = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
                    statusLabel.setText("Lỗi kết nối: " + err);
                    JOptionPane.showMessageDialog(LoginFrame.this, "Lỗi mạng: " + err, "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void setBusy(boolean busy, String status) {
        loginButton.setEnabled(!busy);
        registerButton.setEnabled(!busy);
        statusLabel.setText(status);
        setCursor(busy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                    if ("Nimbus".equals(info.getName())) {
                        UIManager.setLookAndFeel(info.getClassName());
                        break;
                    }
                }
            } catch (Exception ignored) {
            }
            new LoginFrame().setVisible(true);
        });
    }
}
