package com.remotegpa.client;

import com.google.gson.JsonObject;
import com.remotegpa.common.CourseDTO;
import com.remotegpa.common.GpaResultDTO;
import com.remotegpa.common.Response;
import com.remotegpa.common.SemesterRecordDTO;
import com.remotegpa.common.SimulationResultDTO;
import com.remotegpa.common.TranscriptDTO;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Main Student Dashboard (Java Swing).
 * Strictly delegates ALL GPA/CPA calculations, target simulations, and CSV exports to the TCP Server via SwingWorker.
 */
public class MainDashboardFrame extends JFrame {

    private static final Color PRIMARY = new Color(30, 86, 160);
    private static final Color ACCENT_GREEN = new Color(26, 127, 75);
    private static final Color ACCENT_RED = new Color(192, 46, 46);
    private static final Color BG_LIGHT = new Color(245, 247, 251);

    private final NetworkClient client;

    // Tab 1: Semester GPA calculation & save
    private final JTextField semesterNameField = new JTextField("HK1 2025-2026", 18);
    private final DefaultTableModel courseInputModel;
    private final JTable courseInputTable;
    private final JLabel lblGpa10 = createMetricValueLabel("--");
    private final JLabel lblGpa4 = createMetricValueLabel("--");
    private final JLabel lblCountedCredits = createMetricValueLabel("--");
    private final JLabel lblEarnedCredits = createMetricValueLabel("--");
    private final JLabel lblClassification = createMetricValueLabel("--");

    // Tab 2: Transcript & CPA + Export CSV
    private final JLabel lblCpa10 = createMetricValueLabel("--");
    private final JLabel lblCpa4 = createMetricValueLabel("--");
    private final JLabel lblTotalEarned = createMetricValueLabel("--");
    private final JLabel lblCpaClass = createMetricValueLabel("--");
    private final DefaultTableModel semesterTableModel;
    private final JTable semesterTable;
    private final DefaultTableModel detailCourseModel;
    private List<SemesterRecordDTO> cachedSemesters = new ArrayList<>();

    // Tab 3: Target CPA Simulation
    private final JTextField simCurrentCpaField = new JTextField("3.20", 10);
    private final JTextField simEarnedCreditsField = new JTextField("60", 10);
    private final JTextField simRemainingCreditsField = new JTextField("30", 10);
    private final JTextField simTargetCpaField = new JTextField("3.60", 10);
    private final JTextArea simResultArea = new JTextArea(7, 45);

    private final JLabel statusBar = new JLabel("Đã kết nối tới Server.");

    public MainDashboardFrame(NetworkClient client) {
        super("Remote GPA Calculator — Bảng điều khiển sinh viên");
        this.client = client;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(980, 680);
        setMinimumSize(new Dimension(860, 600));
        setLocationRelativeTo(null);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                client.close();
            }
        });

        // Table models
        courseInputModel = new DefaultTableModel(
            new Object[]{"Tên môn học", "Số tín chỉ", "Điểm hệ 10", "Không tính GPA (Excluded)", "Điểm hệ 4 (Server)", "Điểm chữ (Server)"},
            0
        ) {
            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return switch (columnIndex) {
                    case 1 -> Integer.class;
                    case 2 -> Double.class;
                    case 3 -> Boolean.class;
                    default -> String.class;
                };
            }

            @Override
            public boolean isCellEditable(int row, int column) {
                return column < 4; // Columns 4 & 5 are strictly populated by Server response
            }
        };
        courseInputTable = new JTable(courseInputModel);
        courseInputTable.setRowHeight(26);
        seedDefaultInputRows();

        semesterTableModel = new DefaultTableModel(
            new Object[]{"ID", "Học kỳ", "GPA (Hệ 10)", "GPA (Hệ 4)", "TC tính GPA", "TC tích lũy", "Xếp loại", "Ngày lưu"},
            0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        semesterTable = new JTable(semesterTableModel);
        semesterTable.setRowHeight(25);
        semesterTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        semesterTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelectedSemesterCourses();
            }
        });

        detailCourseModel = new DefaultTableModel(
            new Object[]{"Tên môn học", "Tín chỉ", "Điểm hệ 10", "Điểm hệ 4", "Điểm chữ", "Loại trừ GPA"},
            0
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        initLayout();
        loadTranscriptFromServer();
    }

    private void seedDefaultInputRows() {
        courseInputModel.addRow(new Object[]{"Lập trình mạng nâng cao", 3, 8.8, false, "--", "--"});
        courseInputModel.addRow(new Object[]{"An toàn thông tin", 3, 7.6, false, "--", "--"});
        courseInputModel.addRow(new Object[]{"Trí tuệ nhân tạo", 3, 6.5, false, "--", "--"});
        courseInputModel.addRow(new Object[]{"Kỹ năng mềm", 2, 9.0, true, "--", "--"});
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(0, 8));
        root.setBackground(BG_LIGHT);

        // Top Header Bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(PRIMARY);
        topBar.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));

        JLabel studentInfo = new JLabel(
            "Sinh viên: " + client.getFullName() + " (" + client.getStudentId() + ")  |  TCP Server: "
                + client.getHost() + ":" + client.getPort()
        );
        studentInfo.setForeground(Color.WHITE);
        studentInfo.setFont(new Font("SansSerif", Font.BOLD, 14));

        JButton logoutBtn = new JButton("Đăng xuất");
        logoutBtn.setFocusPainted(false);
        logoutBtn.addActionListener(e -> {
            client.clearSession();
            client.close();
            new LoginFrame().setVisible(true);
            dispose();
        });

        topBar.add(studentInfo, BorderLayout.WEST);
        topBar.add(logoutBtn, BorderLayout.EAST);
        root.add(topBar, BorderLayout.NORTH);

        // Tabs
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("SansSerif", Font.BOLD, 13));
        tabs.setBorder(BorderFactory.createEmptyBorder(6, 12, 4, 12));
        tabs.addTab("1. Tính & Lưu GPA học kỳ", buildCalcTab());
        tabs.addTab("2. Bảng điểm & CPA toàn khóa (CSV)", buildTranscriptTab());
        tabs.addTab("3. Mô phỏng điểm mục tiêu", buildSimulationTab());
        root.add(tabs, BorderLayout.CENTER);

        // Status bar
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT));
        footer.setBackground(Color.WHITE);
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(220, 224, 232)));
        statusBar.setFont(new Font("SansSerif", Font.PLAIN, 12));
        footer.add(statusBar);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private JPanel buildCalcTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(BG_LIGHT);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Top controls
        JPanel controlBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        controlBar.setBackground(Color.WHITE);
        controlBar.setBorder(BorderFactory.createLineBorder(new Color(220, 224, 232)));

        JButton addRowBtn = new JButton("+ Thêm môn");
        addRowBtn.addActionListener(e -> courseInputModel.addRow(new Object[]{"Môn học mới", 3, 7.5, false, "--", "--"}));

        JButton removeRowBtn = new JButton("- Xóa môn chọn");
        removeRowBtn.addActionListener(e -> {
            int row = courseInputTable.getSelectedRow();
            if (row >= 0) {
                courseInputModel.removeRow(row);
            }
        });

        JButton calcBtn = new JButton("Tính GPA (Server)");
        styleActionButton(calcBtn, PRIMARY);
        calcBtn.addActionListener(e -> sendCalcGpa());

        JButton saveBtn = new JButton("Lưu học kỳ vào CSDL");
        styleActionButton(saveBtn, ACCENT_GREEN);
        saveBtn.addActionListener(e -> sendSaveRecord());

        controlBar.add(new JLabel("Tên học kỳ:"));
        controlBar.add(semesterNameField);
        controlBar.add(addRowBtn);
        controlBar.add(removeRowBtn);
        controlBar.add(calcBtn);
        controlBar.add(saveBtn);
        panel.add(controlBar, BorderLayout.NORTH);

        // Course table
        JScrollPane scroll = new JScrollPane(courseInputTable);
        scroll.setBorder(BorderFactory.createTitledBorder("Danh sách môn học (chỉnh sửa trực tiếp trong bảng)"));
        panel.add(scroll, BorderLayout.CENTER);

        // Bottom metric cards (populated purely from Server)
        JPanel metrics = new JPanel(new GridLayout(1, 5, 10, 0));
        metrics.setOpaque(false);
        metrics.add(createMetricCard("GPA Hệ 10", lblGpa10));
        metrics.add(createMetricCard("GPA Hệ 4", lblGpa4));
        metrics.add(createMetricCard("Tín chỉ tính GPA", lblCountedCredits));
        metrics.add(createMetricCard("Tín chỉ tích lũy", lblEarnedCredits));
        metrics.add(createMetricCard("Xếp loại học kỳ", lblClassification));
        panel.add(metrics, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel buildTranscriptTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(BG_LIGHT);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Top summary + action buttons
        JPanel topWrapper = new JPanel(new BorderLayout(10, 8));
        topWrapper.setOpaque(false);

        JPanel cpaCards = new JPanel(new GridLayout(1, 4, 10, 0));
        cpaCards.setOpaque(false);
        cpaCards.add(createMetricCard("CPA Hệ 10 (Toàn khóa)", lblCpa10));
        cpaCards.add(createMetricCard("CPA Hệ 4 (Toàn khóa)", lblCpa4));
        cpaCards.add(createMetricCard("Tổng tín chỉ tích lũy", lblTotalEarned));
        cpaCards.add(createMetricCard("Xếp loại toàn khóa", lblCpaClass));
        topWrapper.add(cpaCards, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        actions.setOpaque(false);
        JButton refreshBtn = new JButton("Tải lại bảng điểm");
        styleActionButton(refreshBtn, PRIMARY);
        refreshBtn.addActionListener(e -> loadTranscriptFromServer());

        JButton exportBtn = new JButton("Xuất file CSV (từ Server)");
        styleActionButton(exportBtn, ACCENT_GREEN);
        exportBtn.addActionListener(e -> exportCsvFromServer());

        actions.add(refreshBtn);
        actions.add(exportBtn);
        topWrapper.add(actions, BorderLayout.SOUTH);
        panel.add(topWrapper, BorderLayout.NORTH);

        // Split pane: Semesters table (top) + Courses detail (bottom)
        JScrollPane semScroll = new JScrollPane(semesterTable);
        semScroll.setBorder(BorderFactory.createTitledBorder("Lịch sử các học kỳ đã lưu (nhấp 1 dòng để xem chi tiết môn)"));

        JTable detailTable = new JTable(detailCourseModel);
        detailTable.setRowHeight(24);
        JScrollPane detailScroll = new JScrollPane(detailTable);
        detailScroll.setBorder(BorderFactory.createTitledBorder("Chi tiết các môn học trong học kỳ được chọn"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, semScroll, detailScroll);
        split.setResizeWeight(0.5);
        panel.add(split, BorderLayout.CENTER);

        return panel;
    }

    private JPanel buildSimulationTab() {
        JPanel panel = new JPanel(new BorderLayout(12, 12));
        panel.setBackground(BG_LIGHT);
        panel.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createTitledBorder("Thông số mô phỏng điểm mục tiêu (SIMULATE_TARGET)"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 10, 8, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addFormRow(form, gbc, 0, "CPA hiện tại (hệ 4):", simCurrentCpaField);
        addFormRow(form, gbc, 1, "Số tín chỉ đã tích lũy:", simEarnedCreditsField);
        addFormRow(form, gbc, 2, "Số tín chỉ còn lại:", simRemainingCreditsField);
        addFormRow(form, gbc, 3, "CPA mục tiêu (hệ 4):", simTargetCpaField);

        JButton simBtn = new JButton("Chạy mô phỏng trên Server");
        styleActionButton(simBtn, PRIMARY);
        simBtn.addActionListener(e -> sendSimulateTarget());

        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(14, 10, 8, 10);
        form.add(simBtn, gbc);

        panel.add(form, BorderLayout.NORTH);

        simResultArea.setEditable(false);
        simResultArea.setLineWrap(true);
        simResultArea.setWrapStyleWord(true);
        simResultArea.setFont(new Font("SansSerif", Font.PLAIN, 14));
        simResultArea.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        simResultArea.setText("Nhập thông số phía trên và bấm 'Chạy mô phỏng trên Server' để nhận dự báo.");

        JScrollPane resultScroll = new JScrollPane(simResultArea);
        resultScroll.setBorder(BorderFactory.createTitledBorder("Kết quả phân tích từ Server"));
        panel.add(resultScroll, BorderLayout.CENTER);

        return panel;
    }

    private void addFormRow(JPanel form, GridBagConstraints gbc, int row, String label, JTextField field) {
        gbc.gridwidth = 1;
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.weightx = 0.35;
        form.add(new JLabel(label), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.65;
        form.add(field, gbc);
    }

    private JPanel createMetricCard(String title, JLabel valueLabel) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(215, 222, 234)),
            BorderFactory.createEmptyBorder(10, 12, 10, 12)
        ));

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setAlignmentX(CENTER_ALIGNMENT);
        titleLbl.setForeground(new Color(95, 105, 125));
        titleLbl.setFont(new Font("SansSerif", Font.PLAIN, 12));

        valueLabel.setAlignmentX(CENTER_ALIGNMENT);
        card.add(titleLbl);
        card.add(Box.createVerticalStrut(4));
        card.add(valueLabel);
        return card;
    }

    private JLabel createMetricValueLabel(String text) {
        JLabel lbl = new JLabel(text, SwingConstants.CENTER);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 18));
        lbl.setForeground(PRIMARY);
        return lbl;
    }

    private void styleActionButton(JButton btn, Color bg) {
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private List<CourseDTO> collectCoursesFromTable() {
        if (courseInputTable.isEditing()) {
            courseInputTable.getCellEditor().stopCellEditing();
        }
        List<CourseDTO> list = new ArrayList<>();
        for (int i = 0; i < courseInputModel.getRowCount(); i++) {
            String name = String.valueOf(courseInputModel.getValueAt(i, 0)).trim();
            int credits = Integer.parseInt(String.valueOf(courseInputModel.getValueAt(i, 1)).trim());
            double score10 = Double.parseDouble(String.valueOf(courseInputModel.getValueAt(i, 2)).trim());
            boolean excluded = Boolean.TRUE.equals(courseInputModel.getValueAt(i, 3));
            list.add(new CourseDTO(name, credits, score10, excluded));
        }
        return list;
    }

    private void sendCalcGpa() {
        List<CourseDTO> courses;
        try {
            courses = collectCoursesFromTable();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Dữ liệu bảng môn học không hợp lệ (kiểm tra số tín chỉ và điểm 0-10).",
                "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
            return;
        }

        statusBar.setText("Đang gửi yêu cầu CALC_GPA lên Server...");
        new SwingWorker<Response, Void>() {
            @Override
            protected Response doInBackground() throws Exception {
                return client.calcGpa(courses);
            }

            @Override
            protected void done() {
                try {
                    Response resp = get();
                    if (resp.isSuccess()) {
                        GpaResultDTO res = client.parseGpaResult(resp);
                        updateGpaMetrics(res);
                        statusBar.setText("Server đã tính GPA xong: " + res.getGpa4() + " / 4.0 (" + res.getClassification() + ")");
                    } else {
                        statusBar.setText("Lỗi từ Server: " + resp.getMessage());
                        JOptionPane.showMessageDialog(MainDashboardFrame.this, resp.getMessage(), "Lỗi tính điểm", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    handleNetworkException(ex);
                }
            }
        }.execute();
    }

    private void sendSaveRecord() {
        String semesterName = semesterNameField.getText().trim();
        if (semesterName.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập tên học kỳ trước khi lưu.", "Thiếu thông tin", JOptionPane.WARNING_MESSAGE);
            return;
        }
        List<CourseDTO> courses;
        try {
            courses = collectCoursesFromTable();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Dữ liệu bảng môn học không hợp lệ.", "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
            return;
        }

        statusBar.setText("Đang gửi SAVE_RECORD cho học kỳ '" + semesterName + "'...");
        new SwingWorker<Response, Void>() {
            @Override
            protected Response doInBackground() throws Exception {
                return client.saveRecord(semesterName, courses);
            }

            @Override
            protected void done() {
                try {
                    Response resp = get();
                    if (resp.isSuccess()) {
                        SemesterRecordDTO saved = client.parseSemesterRecord(resp);
                        updateGpaMetrics(new GpaResultDTO(
                            saved.getGpa10(), saved.getGpa4(),
                            saved.getCountedCredits(), saved.getEarnedCredits(),
                            saved.getCountedCredits(), saved.getClassification(), saved.getCourses()
                        ));
                        statusBar.setText(resp.getMessage());
                        JOptionPane.showMessageDialog(MainDashboardFrame.this, resp.getMessage(), "Lưu thành công", JOptionPane.INFORMATION_MESSAGE);
                        loadTranscriptFromServer();
                    } else {
                        statusBar.setText("Lỗi lưu học kỳ: " + resp.getMessage());
                        JOptionPane.showMessageDialog(MainDashboardFrame.this, resp.getMessage(), "Lỗi lưu dữ liệu", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    handleNetworkException(ex);
                }
            }
        }.execute();
    }

    private void updateGpaMetrics(GpaResultDTO res) {
        lblGpa10.setText(String.format(Locale.US, "%.2f", res.getGpa10()));
        lblGpa4.setText(String.format(Locale.US, "%.2f", res.getGpa4()));
        lblCountedCredits.setText(String.valueOf(res.getCountedCredits()));
        lblEarnedCredits.setText(String.valueOf(res.getEarnedCredits()));
        lblClassification.setText(res.getClassification());

        List<CourseDTO> returned = res.getCourses();
        if (returned != null && returned.size() == courseInputModel.getRowCount()) {
            for (int i = 0; i < returned.size(); i++) {
                courseInputModel.setValueAt(String.format(Locale.US, "%.1f", returned.get(i).getScore4()), i, 4);
                courseInputModel.setValueAt(returned.get(i).getLetterGrade(), i, 5);
            }
        }
    }

    private void loadTranscriptFromServer() {
        statusBar.setText("Đang tải bảng điểm toàn khóa (GET_TRANSCRIPT)...");
        new SwingWorker<Response, Void>() {
            @Override
            protected Response doInBackground() throws Exception {
                return client.getTranscript();
            }

            @Override
            protected void done() {
                try {
                    Response resp = get();
                    if (resp.isSuccess()) {
                        TranscriptDTO transcript = client.parseTranscript(resp);
                        lblCpa10.setText(String.format(Locale.US, "%.2f", transcript.getCpa10()));
                        lblCpa4.setText(String.format(Locale.US, "%.2f", transcript.getCpa4()));
                        lblTotalEarned.setText(String.valueOf(transcript.getTotalEarnedCredits()));
                        lblCpaClass.setText(transcript.getClassification());

                        // Auto-sync simulation tab defaults from server CPA
                        simCurrentCpaField.setText(String.format(Locale.US, "%.2f", transcript.getCpa4()));
                        simEarnedCreditsField.setText(String.valueOf(transcript.getTotalCountedCredits()));

                        cachedSemesters = transcript.getSemesters();
                        semesterTableModel.setRowCount(0);
                        for (SemesterRecordDTO sem : cachedSemesters) {
                            semesterTableModel.addRow(new Object[]{
                                sem.getRecordId(),
                                sem.getSemesterName(),
                                String.format(Locale.US, "%.2f", sem.getGpa10()),
                                String.format(Locale.US, "%.2f", sem.getGpa4()),
                                sem.getCountedCredits(),
                                sem.getEarnedCredits(),
                                sem.getClassification(),
                                sem.getCreatedAt()
                            });
                        }
                        if (!cachedSemesters.isEmpty()) {
                            semesterTable.setRowSelectionInterval(0, 0);
                            showSelectedSemesterCourses();
                        }
                        statusBar.setText("Đã tải bảng điểm (" + cachedSemesters.size() + " học kỳ, CPA hệ 4: "
                            + String.format(Locale.US, "%.2f", transcript.getCpa4()) + ").");
                    } else {
                        statusBar.setText("Lỗi tải bảng điểm: " + resp.getMessage());
                    }
                } catch (Exception ex) {
                    handleNetworkException(ex);
                }
            }
        }.execute();
    }

    private void showSelectedSemesterCourses() {
        int idx = semesterTable.getSelectedRow();
        detailCourseModel.setRowCount(0);
        if (idx < 0 || idx >= cachedSemesters.size()) {
            return;
        }
        for (CourseDTO c : cachedSemesters.get(idx).getCourses()) {
            detailCourseModel.addRow(new Object[]{
                c.getCourseName(),
                c.getCredits(),
                String.format(Locale.US, "%.2f", c.getScore10()),
                String.format(Locale.US, "%.1f", c.getScore4()),
                c.getLetterGrade(),
                c.isExcluded() ? "Có (không tính GPA)" : "Không"
            });
        }
    }

    private void sendSimulateTarget() {
        double currentCpa;
        int earnedCredits;
        int remainingCredits;
        double targetCpa;
        try {
            currentCpa = Double.parseDouble(simCurrentCpaField.getText().trim());
            earnedCredits = Integer.parseInt(simEarnedCreditsField.getText().trim());
            remainingCredits = Integer.parseInt(simRemainingCreditsField.getText().trim());
            targetCpa = Double.parseDouble(simTargetCpaField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập các giá trị số hợp lệ.", "Lỗi nhập liệu", JOptionPane.WARNING_MESSAGE);
            return;
        }

        statusBar.setText("Đang gửi yêu cầu SIMULATE_TARGET lên Server...");
        new SwingWorker<Response, Void>() {
            @Override
            protected Response doInBackground() throws Exception {
                return client.simulateTarget(currentCpa, earnedCredits, remainingCredits, targetCpa);
            }

            @Override
            protected void done() {
                try {
                    Response resp = get();
                    if (resp.isSuccess()) {
                        SimulationResultDTO sim = client.parseSimulationResult(resp);
                        StringBuilder sb = new StringBuilder();
                        sb.append(String.format(Locale.US, "CPA hiện tại: %.2f / 4.0 (%d tín chỉ)\n", sim.getCurrentCpa(), sim.getEarnedCredits()));
                        sb.append(String.format(Locale.US, "CPA mục tiêu: %.2f / 4.0 (còn lại %d tín chỉ)\n", sim.getTargetCpa(), sim.getRemainingCredits()));
                        sb.append("-------------------------------------------------------------\n");
                        sb.append(String.format(Locale.US, "Điểm TB hệ 4 tối thiểu cần đạt cho %d tín chỉ còn lại: %.2f / 4.0\n",
                            sim.getRemainingCredits(), sim.getRequiredGpa4()));
                        sb.append("Gợi ý mức điểm: ").append(sim.getSuggestedGrade()).append("\n");
                        sb.append(String.format(Locale.US, "CPA tối đa có thể đạt (nếu toàn bộ còn lại đều điểm A): %.2f / 4.0\n",
                            sim.getMaxPossibleCpa()));

                        if (!sim.isAchievable()) {
                            sb.append("\n").append(sim.getWarning());
                            simResultArea.setForeground(ACCENT_RED);
                        } else {
                            simResultArea.setForeground(ACCENT_GREEN);
                        }
                        simResultArea.setText(sb.toString());
                        statusBar.setText("Hoàn tất mô phỏng mục tiêu CPA.");
                    } else {
                        JOptionPane.showMessageDialog(MainDashboardFrame.this, resp.getMessage(), "Lỗi mô phỏng", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    handleNetworkException(ex);
                }
            }
        }.execute();
    }

    private void exportCsvFromServer() {
        statusBar.setText("Đang yêu cầu EXPORT_CSV từ Server...");
        new SwingWorker<Response, Void>() {
            @Override
            protected Response doInBackground() throws Exception {
                return client.exportCsv();
            }

            @Override
            protected void done() {
                try {
                    Response resp = get();
                    if (!resp.isSuccess()) {
                        JOptionPane.showMessageDialog(MainDashboardFrame.this, resp.getMessage(), "Lỗi xuất CSV", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    JsonObject data = resp.getData().getAsJsonObject();
                    String defaultName = data.get("fileName").getAsString();
                    String csvContent = data.get("csvContent").getAsString();

                    JFileChooser chooser = new JFileChooser();
                    chooser.setDialogTitle("Lưu bảng điểm CSV");
                    chooser.setSelectedFile(new File(defaultName));
                    if (chooser.showSaveDialog(MainDashboardFrame.this) == JFileChooser.APPROVE_OPTION) {
                        File file = chooser.getSelectedFile();
                        try (Writer w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                            // UTF-8 BOM for clean Vietnamese display in Excel/LibreOffice
                            w.write('\uFEFF');
                            w.write(csvContent);
                        }
                        statusBar.setText("Đã lưu file CSV tại: " + file.getAbsolutePath());
                        JOptionPane.showMessageDialog(MainDashboardFrame.this,
                            "Xuất bảng điểm CSV thành công!\nFile: " + file.getAbsolutePath(),
                            "Xuất CSV thành công", JOptionPane.INFORMATION_MESSAGE);
                    }
                } catch (Exception ex) {
                    handleNetworkException(ex);
                }
            }
        }.execute();
    }

    private void handleNetworkException(Exception ex) {
        String err = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
        statusBar.setText("Lỗi mạng: " + err);
        JOptionPane.showMessageDialog(this, "Lỗi giao tiếp với TCP Server:\n" + err, "Lỗi mạng", JOptionPane.ERROR_MESSAGE);
    }
}
