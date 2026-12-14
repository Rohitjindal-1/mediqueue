package mediqueue.gui;

import mediqueue.exception.DuplicatePatientException;
import mediqueue.exception.InvalidPatientException;
import mediqueue.exception.PatientOperationException;
import mediqueue.model.Doctor;
import mediqueue.model.Patient;
import mediqueue.model.PatientReport;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;
import mediqueue.service.AnalyticsService;
import mediqueue.service.HospitalService;
import mediqueue.util.CSVExporter;
import mediqueue.util.CSVImportResult;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * HospitalDashboard — Main Swing Graphical User Interface for MediQueue.
 *
 * Healthcare Color Palette:
 *   - Navy Blue:       #18364D
 *   - Medical Teal:    #087F8C
 *   - White:           #FFFFFF
 *   - Light BG:        #F0F8FA
 *   - Emergency Red:   #DC2626
 *   - Priority Amber:  #F59E0B
 *   - Normal Green:    #16A34A
 *
 * Features:
 *   - Patient Registration (auto-ID or optional manual ID with duplicate validation)
 *   - Patient Records table with Search, Urgency/Status filters, Sort, Edit, Delete
 *   - Live Emergency, Priority & General FIFO Queue Monitor tab
 *   - Concurrent 3-Doctor Status Cards with Manual Treatment Completion buttons
 *   - Stream API Analytics & Reports tab (including Category x Status matrix)
 *   - CSV Import (with validation summary) & CSV Export
 */
public class HospitalDashboard extends JFrame implements HospitalService.ServiceUpdateListener {

    private static final long serialVersionUID = 1L;

    // --- Color Theme Constants ---
    public static final Color COLOR_NAVY_BLUE    = Color.decode("#18364D");
    public static final Color COLOR_MEDICAL_TEAL = Color.decode("#087F8C");
    public static final Color COLOR_WHITE        = Color.decode("#FFFFFF");
    public static final Color COLOR_LIGHT_BG     = Color.decode("#F0F8FA");
    public static final Color COLOR_CARD_BG      = Color.decode("#FFFFFF");
    public static final Color COLOR_EMERGENCY    = Color.decode("#DC2626");
    public static final Color COLOR_PRIORITY     = Color.decode("#F59E0B");
    public static final Color COLOR_NORMAL       = Color.decode("#16A34A");
    public static final Color COLOR_TEXT_MUTED   = Color.decode("#64748B");
    public static final Color COLOR_BORDER       = Color.decode("#CBD5E1");
    public static final Color COLOR_IN_TREATMENT = Color.decode("#B45309");

    private static final Font FONT_HEADER_TITLE  = new Font("Segoe UI", Font.BOLD, 22);
    private static final Font FONT_TAGLINE       = new Font("Segoe UI", Font.PLAIN, 12);
    private static final Font FONT_CARD_VALUE    = new Font("Segoe UI", Font.BOLD, 22);
    private static final Font FONT_CARD_LABEL    = new Font("Segoe UI", Font.PLAIN, 12);
    private static final Font FONT_SECTION_TITLE = new Font("Segoe UI", Font.BOLD, 14);
    private static final Font FONT_BODY          = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font FONT_BOLD          = new Font("Segoe UI", Font.BOLD, 13);

    private static final String[] LOGO_PATHS = {
            "assets/mediqueue-logo.png",
            "resources/images/mediqueue-logo.png"
    };

    private final HospitalService service;
    private final boolean dbConnected;

    // --- Dashboard Summary Card Value Labels ---
    private JLabel lblTotalCount;
    private JLabel lblEmergencyCount;
    private JLabel lblPriorityCount;
    private JLabel lblNormalCount;
    private JLabel lblInTreatmentCount;
    private JLabel lblCompletedCount;

    // --- Registration Form Components ---
    private JTextField txtPatientId;
    private JTextField txtName;
    private JTextField txtAge;
    private JTextField txtSymptoms;
    private JComboBox<Urgency> cmbUrgency;
    private JButton btnRegister;
    private JButton btnClear;
    private JButton btnSimulate;

    // --- Doctor Cards Container ---
    private JPanel pnlDoctors;

    // --- Patient Table & Filter Components ---
    private JTable tblPatients;
    private DefaultTableModel tableModel;
    private JTextField txtSearch;
    private JComboBox<String> cmbFilterUrgency;
    private JComboBox<String> cmbFilterStatus;
    private JComboBox<AnalyticsService.SortOption> cmbSort;
    private JButton btnSearch;
    private JButton btnResetFilter;
    private JButton btnEdit;
    private JButton btnDelete;
    private JButton btnImport;
    private JButton btnExport;
    private JButton btnRefresh;

    // --- Queue Monitor Tables ---
    private DefaultTableModel emergencyQueueModel;
    private DefaultTableModel priorityQueueModel;
    private DefaultTableModel normalQueueModel;

    // --- Analytics & Reports Components ---
    private JLabel lblAvgAge;
    private JLabel lblDoctorsInvolved;
    private DefaultTableModel analyticsMatrixModel;
    private JTextArea txtAnalyticsReport;

    // --- Live Console/Activity Area ---
    private JTextArea txtConsole;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public HospitalDashboard(HospitalService service, boolean dbConnected) {
        this.service = service;
        this.dbConnected = dbConnected;

        setTitle("MediQueue — Smart Hospital Emergency & Multi-Queue Management System");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1340, 860);
        setMinimumSize(new Dimension(1080, 720));
        setLocationRelativeTo(null);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleExit();
            }
        });

        service.addUpdateListener(this);

        initUI();
        refreshAllDataAsync();
    }

    private void initUI() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(COLOR_LIGHT_BG);
        root.setBorder(new EmptyBorder(12, 16, 12, 16));

        // 1. Header (Top)
        root.add(createHeaderPanel(), BorderLayout.NORTH);

        // 2. Center Workspace
        JPanel pnlCenter = new JPanel(new BorderLayout(12, 12));
        pnlCenter.setOpaque(false);

        pnlCenter.add(createSummaryCardsPanel(), BorderLayout.NORTH);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        mainSplit.setResizeWeight(0.34);
        mainSplit.setDividerSize(6);
        mainSplit.setOpaque(false);
        mainSplit.setBorder(null);

        // Left Side: Registration form + Doctor status cards
        JPanel pnlLeft = new JPanel(new BorderLayout(10, 10));
        pnlLeft.setOpaque(false);
        pnlLeft.add(createRegistrationPanel(), BorderLayout.NORTH);
        pnlLeft.add(createDoctorStatusPanel(), BorderLayout.CENTER);
        mainSplit.setLeftComponent(pnlLeft);

        // Right Side: Tabbed Workspace (Records, Queues, Analytics) + Activity Console
        JPanel pnlRight = new JPanel(new BorderLayout(10, 10));
        pnlRight.setOpaque(false);
        pnlRight.add(createRightTabsPanel(), BorderLayout.CENTER);
        pnlRight.add(createConsolePanel(), BorderLayout.SOUTH);
        mainSplit.setRightComponent(pnlRight);

        pnlCenter.add(mainSplit, BorderLayout.CENTER);
        root.add(pnlCenter, BorderLayout.CENTER);

        setContentPane(root);
    }

    // =========================================================================
    // HEADER PANEL & OPTIONAL LOGO
    // =========================================================================
    private BufferedImage loadLogoImage() {
        for (String path : LOGO_PATHS) {
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                try {
                    return ImageIO.read(f);
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private JPanel createHeaderPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 5));
        panel.setBackground(COLOR_NAVY_BLUE);
        panel.setBorder(new EmptyBorder(12, 20, 12, 20));

        JPanel pnlLeftBrand = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        pnlLeftBrand.setOpaque(false);

        BufferedImage logo = loadLogoImage();
        if (logo != null) {
            setIconImage(logo);
            Image scaled = logo.getScaledInstance(42, 42, Image.SCALE_SMOOTH);
            pnlLeftBrand.add(new JLabel(new ImageIcon(scaled)));
        }

        JPanel pnlBrand = new JPanel();
        pnlBrand.setLayout(new BoxLayout(pnlBrand, BoxLayout.Y_AXIS));
        pnlBrand.setOpaque(false);

        JLabel lblTitle = new JLabel("MediQueue");
        lblTitle.setFont(FONT_HEADER_TITLE);
        lblTitle.setForeground(COLOR_WHITE);

        JLabel lblTagline = new JLabel("Prioritize Care. Optimize Queues. — Smart Hospital Emergency & Multi-Queue Management");
        lblTagline.setFont(FONT_TAGLINE);
        lblTagline.setForeground(new Color(220, 235, 245));

        pnlBrand.add(lblTitle);
        pnlBrand.add(Box.createVerticalStrut(2));
        pnlBrand.add(lblTagline);
        pnlLeftBrand.add(pnlBrand);

        // Right Indicators
        JPanel pnlStatus = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        pnlStatus.setOpaque(false);

        JLabel lblDb = new JLabel(dbConnected ? "● Database: Connected (MySQL)" : "● Database: In-Memory Mode");
        lblDb.setFont(FONT_BOLD);
        lblDb.setForeground(dbConnected ? Color.decode("#4ADE80") : Color.decode("#FBBF24"));

        JLabel lblVersion = new JLabel("Ver 2.0");
        lblVersion.setOpaque(true);
        lblVersion.setBackground(COLOR_MEDICAL_TEAL);
        lblVersion.setForeground(COLOR_WHITE);
        lblVersion.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblVersion.setBorder(new EmptyBorder(4, 10, 4, 10));

        pnlStatus.add(lblDb);
        pnlStatus.add(lblVersion);

        panel.add(pnlLeftBrand, BorderLayout.WEST);
        panel.add(pnlStatus, BorderLayout.EAST);

        return panel;
    }

    // =========================================================================
    // SUMMARY CARDS
    // =========================================================================
    private JPanel createSummaryCardsPanel() {
        JPanel panel = new JPanel(new GridLayout(1, 6, 10, 0));
        panel.setOpaque(false);

        lblTotalCount       = new JLabel("0", SwingConstants.CENTER);
        lblEmergencyCount   = new JLabel("0", SwingConstants.CENTER);
        lblPriorityCount    = new JLabel("0", SwingConstants.CENTER);
        lblNormalCount      = new JLabel("0", SwingConstants.CENTER);
        lblInTreatmentCount = new JLabel("0", SwingConstants.CENTER);
        lblCompletedCount   = new JLabel("0", SwingConstants.CENTER);

        panel.add(createCard("Total Registered", lblTotalCount, COLOR_NAVY_BLUE));
        panel.add(createCard("Emergency Waiting", lblEmergencyCount, COLOR_EMERGENCY));
        panel.add(createCard("Priority Waiting", lblPriorityCount, COLOR_PRIORITY));
        panel.add(createCard("General Waiting", lblNormalCount, COLOR_NORMAL));
        panel.add(createCard("In Treatment", lblInTreatmentCount, COLOR_IN_TREATMENT));
        panel.add(createCard("Completed", lblCompletedCount, COLOR_MEDICAL_TEAL));

        return panel;
    }

    private JPanel createCard(String title, JLabel valueLabel, Color accentColor) {
        JPanel card = new JPanel(new BorderLayout(5, 4));
        card.setBackground(COLOR_CARD_BG);
        card.setBorder(new CompoundBorder(
                new LineBorder(COLOR_BORDER, 1, true),
                new EmptyBorder(8, 10, 8, 10)
        ));

        JPanel accent = new JPanel();
        accent.setBackground(accentColor);
        accent.setPreferredSize(new Dimension(80, 4));
        card.add(accent, BorderLayout.NORTH);

        valueLabel.setFont(FONT_CARD_VALUE);
        valueLabel.setForeground(accentColor);

        JLabel lblTitle = new JLabel(title, SwingConstants.CENTER);
        lblTitle.setFont(FONT_CARD_LABEL);
        lblTitle.setForeground(COLOR_TEXT_MUTED);

        JPanel content = new JPanel(new GridLayout(2, 1, 0, 2));
        content.setOpaque(false);
        content.add(valueLabel);
        content.add(lblTitle);

        card.add(content, BorderLayout.CENTER);
        return card;
    }

    // =========================================================================
    // PATIENT REGISTRATION PANEL
    // =========================================================================
    private JPanel createRegistrationPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(COLOR_CARD_BG);
        panel.setBorder(new CompoundBorder(
                new LineBorder(COLOR_BORDER, 1, true),
                new EmptyBorder(12, 14, 10, 14)
        ));

        JLabel lblSection = new JLabel("Patient Registration");
        lblSection.setFont(FONT_SECTION_TITLE);
        lblSection.setForeground(COLOR_NAVY_BLUE);
        panel.add(lblSection, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        form.setBorder(new EmptyBorder(8, 0, 8, 0));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 2, 4, 2);

        // Row 0: Optional ID
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.35;
        form.add(new JLabel("Patient ID (Opt.):"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 0.65;
        txtPatientId = new JTextField();
        txtPatientId.setFont(FONT_BODY);
        txtPatientId.setToolTipText("Leave blank for auto-ID, or enter a positive integer ID");
        form.add(txtPatientId, gbc);

        // Row 1: Name
        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.35;
        form.add(new JLabel("Patient Name:*"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; gbc.weightx = 0.65;
        txtName = new JTextField();
        txtName.setFont(FONT_BODY);
        form.add(txtName, gbc);

        // Row 2: Age
        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0.35;
        form.add(new JLabel("Age (1-150):*"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; gbc.weightx = 0.65;
        txtAge = new JTextField();
        txtAge.setFont(FONT_BODY);
        form.add(txtAge, gbc);

        // Row 3: Symptoms
        gbc.gridx = 0; gbc.gridy = 3; gbc.weightx = 0.35;
        form.add(new JLabel("Symptoms:*"), gbc);
        gbc.gridx = 1; gbc.gridy = 3; gbc.weightx = 0.65;
        txtSymptoms = new JTextField();
        txtSymptoms.setFont(FONT_BODY);
        form.add(txtSymptoms, gbc);

        // Row 4: Urgency
        gbc.gridx = 0; gbc.gridy = 4; gbc.weightx = 0.35;
        form.add(new JLabel("Category:*"), gbc);
        gbc.gridx = 1; gbc.gridy = 4; gbc.weightx = 0.65;
        cmbUrgency = new JComboBox<>(Urgency.values());
        cmbUrgency.setSelectedItem(Urgency.NORMAL);
        cmbUrgency.setFont(FONT_BODY);
        form.add(cmbUrgency, gbc);

        panel.add(form, BorderLayout.CENTER);

        // Buttons
        JPanel pnlBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        pnlBtns.setOpaque(false);

        btnSimulate = new JButton("Simulate Surge");
        btnSimulate.setFont(FONT_BODY);
        btnSimulate.setToolTipText("Register a sample batch of Emergency, Priority, and General patients");
        btnSimulate.addActionListener(e -> handleSimulateSurge());

        btnClear = new JButton("Clear");
        btnClear.setFont(FONT_BODY);
        btnClear.addActionListener(e -> clearForm());

        btnRegister = new JButton("Register");
        btnRegister.setFont(FONT_BOLD);
        btnRegister.setBackground(COLOR_MEDICAL_TEAL);
        btnRegister.setForeground(COLOR_WHITE);
        btnRegister.setFocusPainted(false);
        btnRegister.addActionListener(e -> handleRegistration());

        pnlBtns.add(btnSimulate);
        pnlBtns.add(btnClear);
        pnlBtns.add(btnRegister);

        panel.add(pnlBtns, BorderLayout.SOUTH);
        return panel;
    }

    private void clearForm() {
        txtPatientId.setText("");
        txtName.setText("");
        txtAge.setText("");
        txtSymptoms.setText("");
        cmbUrgency.setSelectedItem(Urgency.NORMAL);
        txtName.requestFocus();
    }

    private void handleRegistration() {
        String idText = txtPatientId.getText();
        String name = txtName.getText();
        String ageStr = txtAge.getText();
        String symptoms = txtSymptoms.getText();
        Urgency urgency = (Urgency) cmbUrgency.getSelectedItem();

        btnRegister.setEnabled(false);

        SwingWorker<Patient, Void> worker = new SwingWorker<>() {
            @Override
            protected Patient doInBackground() throws Exception {
                return service.registerPatientWithOptionalId(idText, name, ageStr, symptoms, urgency);
            }

            @Override
            protected void done() {
                btnRegister.setEnabled(true);
                try {
                    Patient registered = get();
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            "Patient '" + registered.getName() + "' registered successfully!\n" +
                            "Patient ID: #" + registered.getPatientId() + "\n" +
                            "Queue: " + registered.getUrgency().getDisplayName(),
                            "Registration Success",
                            JOptionPane.INFORMATION_MESSAGE);
                    clearForm();
                    refreshAllDataAsync();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    if (cause instanceof DuplicatePatientException) {
                        JOptionPane.showMessageDialog(HospitalDashboard.this,
                                cause.getMessage(),
                                "Duplicate Patient ID",
                                JOptionPane.WARNING_MESSAGE);
                    } else if (cause instanceof InvalidPatientException) {
                        JOptionPane.showMessageDialog(HospitalDashboard.this,
                                cause.getMessage(),
                                "Validation Error",
                                JOptionPane.WARNING_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(HospitalDashboard.this,
                                "Failed to register patient: " + cause.getMessage(),
                                "System Error",
                                JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        };
        worker.execute();
    }

    private void handleSimulateSurge() {
        btnSimulate.setEnabled(false);
        SwingWorker<Integer, Void> worker = new SwingWorker<>() {
            @Override
            protected Integer doInBackground() throws Exception {
                Object[][] batch = {
                        {"Rajesh Kumar", "52", "Acute Chest Tightness", Urgency.EMERGENCY},
                        {"Sunita Sharma", "41", "Severe Abdominal Pain", Urgency.PRIORITY},
                        {"Amit Patel", "29", "Seasonal Viral Fever", Urgency.NORMAL},
                        {"Priya Verma", "34", "Sudden Asthma Attack", Urgency.EMERGENCY},
                        {"Vikas Malhotra", "63", "Deep Hand Laceration", Urgency.PRIORITY},
                        {"Ananya Iyer", "22", "Sprained Ankle", Urgency.NORMAL}
                };
                int count = 0;
                for (Object[] entry : batch) {
                    service.registerPatient((String) entry[0], (String) entry[1], (String) entry[2], (Urgency) entry[3]);
                    count++;
                }
                return count;
            }

            @Override
            protected void done() {
                btnSimulate.setEnabled(true);
                try {
                    int count = get();
                    refreshAllDataAsync();
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            "Simulated incoming surge of " + count + " patients across Emergency, Priority, and General queues.",
                            "Simulation Complete",
                            JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            "Simulation error: " + ex.getMessage(),
                            "Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    // =========================================================================
    // DOCTOR STATUS PANEL (WITH MANUAL COMPLETION BUTTONS)
    // =========================================================================
    private JPanel createDoctorStatusPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(COLOR_CARD_BG);
        panel.setBorder(new CompoundBorder(
                new LineBorder(COLOR_BORDER, 1, true),
                new EmptyBorder(12, 14, 12, 14)
        ));

        JLabel lblTitle = new JLabel("Live Doctor Threads (Concurrent Treatment)");
        lblTitle.setFont(FONT_SECTION_TITLE);
        lblTitle.setForeground(COLOR_NAVY_BLUE);
        panel.add(lblTitle, BorderLayout.NORTH);

        pnlDoctors = new JPanel(new GridLayout(3, 1, 0, 8));
        pnlDoctors.setOpaque(false);
        pnlDoctors.setBorder(new EmptyBorder(8, 0, 4, 0));

        renderDoctorCards();

        panel.add(pnlDoctors, BorderLayout.CENTER);
        return panel;
    }

    private void renderDoctorCards() {
        pnlDoctors.removeAll();
        List<Doctor> docs = service.getDoctors();
        for (Doctor doc : docs) {
            pnlDoctors.add(createSingleDoctorCard(doc));
        }
        pnlDoctors.revalidate();
        pnlDoctors.repaint();
    }

    private JPanel createSingleDoctorCard(Doctor doctor) {
        boolean busy = !doctor.isAvailable() && doctor.getCurrentPatient() != null;

        JPanel card = new JPanel(new BorderLayout(8, 4));
        card.setBackground(busy ? Color.decode("#FEF3C7") : Color.decode("#F8FAFC"));
        card.setBorder(new CompoundBorder(
                new LineBorder(busy ? COLOR_PRIORITY : COLOR_BORDER, 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));

        JPanel pnlLeft = new JPanel();
        pnlLeft.setLayout(new BoxLayout(pnlLeft, BoxLayout.Y_AXIS));
        pnlLeft.setOpaque(false);

        JLabel lblName = new JLabel(doctor.getName());
        lblName.setFont(FONT_BOLD);
        lblName.setForeground(COLOR_NAVY_BLUE);

        JLabel lblStatus = new JLabel(busy ? "● TREATING PATIENT" : "● AVAILABLE (Waiting)");
        lblStatus.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblStatus.setForeground(busy ? COLOR_IN_TREATMENT : COLOR_NORMAL);

        pnlLeft.add(lblName);
        pnlLeft.add(Box.createVerticalStrut(2));
        pnlLeft.add(lblStatus);

        JPanel pnlRight = new JPanel(new BorderLayout(8, 2));
        pnlRight.setOpaque(false);

        Patient current = doctor.getCurrentPatient();
        JPanel pnlPatientInfo = new JPanel();
        pnlPatientInfo.setLayout(new BoxLayout(pnlPatientInfo, BoxLayout.Y_AXIS));
        pnlPatientInfo.setOpaque(false);

        if (current != null) {
            JLabel lblPat = new JLabel("#" + current.getPatientId() + " " + current.getName());
            lblPat.setFont(FONT_BODY);
            lblPat.setForeground(COLOR_NAVY_BLUE);

            JLabel lblUrg = new JLabel("Category: " + current.getUrgency().getDisplayName());
            lblUrg.setFont(new Font("Segoe UI", Font.BOLD, 11));
            lblUrg.setForeground(getUrgencyColor(current.getUrgency()));

            pnlPatientInfo.add(lblPat);
            pnlPatientInfo.add(lblUrg);
        } else {
            JLabel lblIdle = new JLabel("Idle");
            lblIdle.setFont(FONT_BODY);
            lblIdle.setForeground(COLOR_TEXT_MUTED);
            pnlPatientInfo.add(lblIdle);
        }

        JButton btnComplete = new JButton("Complete");
        btnComplete.setFont(new Font("Segoe UI", Font.BOLD, 11));
        btnComplete.setEnabled(busy);
        btnComplete.setFocusPainted(false);
        if (busy) {
            btnComplete.setBackground(COLOR_MEDICAL_TEAL);
            btnComplete.setForeground(COLOR_WHITE);
        }
        btnComplete.addActionListener(e -> handleCompleteDoctorTreatment(doctor));

        pnlRight.add(pnlPatientInfo, BorderLayout.CENTER);
        pnlRight.add(btnComplete, BorderLayout.EAST);

        card.add(pnlLeft, BorderLayout.WEST);
        card.add(pnlRight, BorderLayout.EAST);
        return card;
    }

    private void handleCompleteDoctorTreatment(Doctor doctor) {
        Patient current = doctor.getCurrentPatient();
        if (doctor.isAvailable() || current == null) {
            JOptionPane.showMessageDialog(this,
                    doctor.getName() + " is not currently treating any patient.",
                    "Doctor Idle",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                "Complete treatment for Patient #" + current.getPatientId() + " (" + current.getName() + ")\n"
                        + "assigned to " + doctor.getName() + "?",
                "Confirm Treatment Completion",
                JOptionPane.YES_NO_OPTION);

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() {
                return service.completeDoctorTreatmentManually(doctor.getDoctorId());
            }

            @Override
            protected void done() {
                try {
                    String summary = get();
                    if (summary == null) {
                        JOptionPane.showMessageDialog(HospitalDashboard.this,
                                "Treatment was already completed or doctor became idle.",
                                "Notice",
                                JOptionPane.INFORMATION_MESSAGE);
                    }
                    refreshAllDataAsync();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            "Failed to complete treatment: " + ex.getMessage(),
                            "Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    // =========================================================================
    // RIGHT TABBED WORKSPACE (RECORDS, QUEUES, ANALYTICS)
    // =========================================================================
    private JTabbedPane createRightTabsPanel() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(FONT_BOLD);
        tabs.addTab("Patient Records", createTablePanel());
        tabs.addTab("Emergency / Priority / General Queues", createQueuesTabPanel());
        tabs.addTab("Analytics & Reports", createAnalyticsTabPanel());
        return tabs;
    }

    private JPanel createTablePanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBackground(COLOR_CARD_BG);
        panel.setBorder(new EmptyBorder(10, 12, 10, 12));

        // Responsive two-row toolbar
        JPanel pnlToolbarContainer = new JPanel();
        pnlToolbarContainer.setLayout(new BoxLayout(pnlToolbarContainer, BoxLayout.Y_AXIS));
        pnlToolbarContainer.setOpaque(false);

        // Row 1: Search, Urgency filter, Status filter, Sort
        JPanel pnlFilterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        pnlFilterRow.setOpaque(false);

        JLabel lblSearch = new JLabel("Search:");
        lblSearch.setFont(FONT_BOLD);
        txtSearch = new JTextField(12);
        txtSearch.setFont(FONT_BODY);
        txtSearch.setToolTipText("Search by ID, Name, or Symptoms");
        txtSearch.addActionListener(e -> executeSearchAndFilter());

        cmbFilterUrgency = new JComboBox<>(new String[]{"All Urgencies", "EMERGENCY", "PRIORITY", "NORMAL"});
        cmbFilterUrgency.setFont(FONT_BODY);
        cmbFilterUrgency.addActionListener(e -> executeSearchAndFilter());

        cmbFilterStatus = new JComboBox<>(new String[]{"All Statuses", "WAITING", "IN_TREATMENT", "COMPLETED"});
        cmbFilterStatus.setFont(FONT_BODY);
        cmbFilterStatus.addActionListener(e -> executeSearchAndFilter());

        cmbSort = new JComboBox<>(AnalyticsService.SortOption.values());
        cmbSort.setFont(FONT_BODY);
        cmbSort.addActionListener(e -> executeSearchAndFilter());

        btnSearch = new JButton("Find");
        btnSearch.setFont(FONT_BODY);
        btnSearch.addActionListener(e -> executeSearchAndFilter());

        btnResetFilter = new JButton("Reset");
        btnResetFilter.setFont(FONT_BODY);
        btnResetFilter.addActionListener(e -> {
            txtSearch.setText("");
            cmbFilterUrgency.setSelectedIndex(0);
            cmbFilterStatus.setSelectedIndex(0);
            cmbSort.setSelectedIndex(0);
            refreshAllDataAsync();
        });

        pnlFilterRow.add(lblSearch);
        pnlFilterRow.add(txtSearch);
        pnlFilterRow.add(cmbFilterUrgency);
        pnlFilterRow.add(cmbFilterStatus);
        pnlFilterRow.add(new JLabel("Sort:"));
        pnlFilterRow.add(cmbSort);
        pnlFilterRow.add(btnSearch);
        pnlFilterRow.add(btnResetFilter);

        // Row 2: CRUD + CSV Actions
        JPanel pnlActionRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        pnlActionRow.setOpaque(false);

        btnEdit = new JButton("Edit Selected");
        btnEdit.setFont(FONT_BODY);
        btnEdit.addActionListener(e -> handleEditSelectedPatient());

        btnDelete = new JButton("Delete Selected");
        btnDelete.setFont(FONT_BODY);
        btnDelete.setForeground(COLOR_EMERGENCY);
        btnDelete.addActionListener(e -> handleDeleteSelectedPatient());

        btnImport = new JButton("Import CSV");
        btnImport.setFont(FONT_BOLD);
        btnImport.setBackground(COLOR_MEDICAL_TEAL);
        btnImport.setForeground(COLOR_WHITE);
        btnImport.setFocusPainted(false);
        btnImport.addActionListener(e -> handleImportCSV());

        btnExport = new JButton("Export CSV");
        btnExport.setFont(FONT_BOLD);
        btnExport.setBackground(COLOR_NAVY_BLUE);
        btnExport.setForeground(COLOR_WHITE);
        btnExport.setFocusPainted(false);
        btnExport.addActionListener(e -> handleExportCSV());

        btnRefresh = new JButton("Refresh");
        btnRefresh.setFont(FONT_BODY);
        btnRefresh.addActionListener(e -> refreshAllDataAsync());

        pnlActionRow.add(btnEdit);
        pnlActionRow.add(btnDelete);
        pnlActionRow.add(btnImport);
        pnlActionRow.add(btnExport);
        pnlActionRow.add(btnRefresh);

        pnlToolbarContainer.add(pnlFilterRow);
        pnlToolbarContainer.add(pnlActionRow);
        panel.add(pnlToolbarContainer, BorderLayout.NORTH);

        // Table setup
        String[] columns = {"ID", "Patient Name", "Age", "Symptoms", "Urgency", "Status", "Assigned Doctor", "Registered At"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tblPatients = new JTable(tableModel);
        tblPatients.setFont(FONT_BODY);
        tblPatients.setRowHeight(26);
        tblPatients.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblPatients.setShowGrid(true);
        tblPatients.setGridColor(Color.decode("#E2E8F0"));
        tblPatients.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && tblPatients.getSelectedRow() != -1) {
                    handleEditSelectedPatient();
                }
            }
        });

        JTableHeader header = tblPatients.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(COLOR_NAVY_BLUE);
        header.setForeground(COLOR_WHITE);
        header.setReorderingAllowed(false);

        tblPatients.getColumnModel().getColumn(0).setPreferredWidth(45);
        tblPatients.getColumnModel().getColumn(1).setPreferredWidth(130);
        tblPatients.getColumnModel().getColumn(2).setPreferredWidth(45);
        tblPatients.getColumnModel().getColumn(3).setPreferredWidth(160);
        tblPatients.getColumnModel().getColumn(4).setPreferredWidth(95);
        tblPatients.getColumnModel().getColumn(5).setPreferredWidth(100);
        tblPatients.getColumnModel().getColumn(6).setPreferredWidth(140);
        tblPatients.getColumnModel().getColumn(7).setPreferredWidth(140);

        tblPatients.getColumnModel().getColumn(4).setCellRenderer(new UrgencyCellRenderer());
        tblPatients.getColumnModel().getColumn(5).setCellRenderer(new StatusCellRenderer());

        JScrollPane scroll = new JScrollPane(tblPatients);
        scroll.setBorder(new LineBorder(COLOR_BORDER, 1));
        panel.add(scroll, BorderLayout.CENTER);

        return panel;
    }

    private JPanel createQueuesTabPanel() {
        JPanel panel = new JPanel(new GridLayout(1, 3, 10, 0));
        panel.setBackground(COLOR_CARD_BG);
        panel.setBorder(new EmptyBorder(10, 12, 10, 12));

        emergencyQueueModel = createQueueTableModel();
        priorityQueueModel = createQueueTableModel();
        normalQueueModel = createQueueTableModel();

        panel.add(createSingleQueuePanel("Emergency Queue (Priority 1 - FIFO)", COLOR_EMERGENCY, emergencyQueueModel));
        panel.add(createSingleQueuePanel("Priority Queue (Priority 2 - FIFO)", COLOR_PRIORITY, priorityQueueModel));
        panel.add(createSingleQueuePanel("General Queue (Priority 3 - FIFO)", COLOR_NORMAL, normalQueueModel));

        return panel;
    }

    private DefaultTableModel createQueueTableModel() {
        return new DefaultTableModel(new String[]{"Pos", "ID", "Name", "Age"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JPanel createSingleQueuePanel(String title, Color accent, DefaultTableModel model) {
        JPanel card = new JPanel(new BorderLayout(4, 6));
        card.setBackground(COLOR_WHITE);
        card.setBorder(new CompoundBorder(
                new LineBorder(accent, 1, true),
                new EmptyBorder(8, 8, 8, 8)
        ));

        JLabel lbl = new JLabel(title);
        lbl.setFont(FONT_BOLD);
        lbl.setForeground(accent);
        card.add(lbl, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table.setFont(FONT_BODY);
        table.setRowHeight(24);
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        table.getColumnModel().getColumn(0).setPreferredWidth(45);
        table.getColumnModel().getColumn(1).setPreferredWidth(45);
        table.getColumnModel().getColumn(2).setPreferredWidth(120);
        table.getColumnModel().getColumn(3).setPreferredWidth(40);

        card.add(new JScrollPane(table), BorderLayout.CENTER);
        return card;
    }

    private JPanel createAnalyticsTabPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(COLOR_CARD_BG);
        panel.setBorder(new EmptyBorder(12, 14, 12, 14));

        // Top summary row
        JPanel pnlMeta = new JPanel(new BorderLayout(8, 4));
        pnlMeta.setOpaque(false);

        JPanel pnlInfo = new JPanel(new GridLayout(2, 1, 2, 2));
        pnlInfo.setOpaque(false);
        lblAvgAge = new JLabel("Average Patient Age: 0.0 years");
        lblAvgAge.setFont(FONT_BOLD);
        lblAvgAge.setForeground(COLOR_NAVY_BLUE);

        lblDoctorsInvolved = new JLabel("Distinct Physicians Assigned: None");
        lblDoctorsInvolved.setFont(FONT_BODY);
        lblDoctorsInvolved.setForeground(COLOR_TEXT_MUTED);

        pnlInfo.add(lblAvgAge);
        pnlInfo.add(lblDoctorsInvolved);

        JButton btnRefreshAnalytics = new JButton("Refresh Report");
        btnRefreshAnalytics.setFont(FONT_BOLD);
        btnRefreshAnalytics.setBackground(COLOR_MEDICAL_TEAL);
        btnRefreshAnalytics.setForeground(COLOR_WHITE);
        btnRefreshAnalytics.setFocusPainted(false);
        btnRefreshAnalytics.addActionListener(e -> refreshAllDataAsync());

        pnlMeta.add(pnlInfo, BorderLayout.CENTER);
        pnlMeta.add(btnRefreshAnalytics, BorderLayout.EAST);
        panel.add(pnlMeta, BorderLayout.NORTH);

        // Center: Category x Status matrix table + Stream API report preview
        analyticsMatrixModel = new DefaultTableModel(
                new String[]{"Category", "Waiting", "In Treatment", "Completed", "Total"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tblMatrix = new JTable(analyticsMatrixModel);
        tblMatrix.setFont(FONT_BODY);
        tblMatrix.setRowHeight(26);
        tblMatrix.getTableHeader().setFont(FONT_BOLD);
        tblMatrix.getTableHeader().setBackground(COLOR_NAVY_BLUE);
        tblMatrix.getTableHeader().setForeground(COLOR_WHITE);

        JScrollPane matrixScroll = new JScrollPane(tblMatrix);
        matrixScroll.setPreferredSize(new Dimension(400, 115));

        txtAnalyticsReport = new JTextArea();
        txtAnalyticsReport.setEditable(false);
        txtAnalyticsReport.setFont(new Font("Consolas", Font.PLAIN, 12));
        txtAnalyticsReport.setBackground(Color.decode("#F8FAFC"));
        txtAnalyticsReport.setForeground(COLOR_NAVY_BLUE);
        txtAnalyticsReport.setBorder(new EmptyBorder(8, 8, 8, 8));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, matrixScroll, new JScrollPane(txtAnalyticsReport));
        split.setResizeWeight(0.35);
        split.setBorder(null);
        panel.add(split, BorderLayout.CENTER);

        return panel;
    }

    // =========================================================================
    // SEARCH, FILTER, EDIT, DELETE, IMPORT, EXPORT HANDLERS
    // =========================================================================
    private Urgency getSelectedUrgencyFilter() {
        String sel = (String) cmbFilterUrgency.getSelectedItem();
        if (sel == null || sel.startsWith("All")) return null;
        return Urgency.valueOf(sel);
    }

    private PatientStatus getSelectedStatusFilter() {
        String sel = (String) cmbFilterStatus.getSelectedItem();
        if (sel == null || sel.startsWith("All")) return null;
        return PatientStatus.valueOf(sel);
    }

    private void executeSearchAndFilter() {
        String query = txtSearch.getText();
        Urgency urgencyFilter = getSelectedUrgencyFilter();
        PatientStatus statusFilter = getSelectedStatusFilter();
        AnalyticsService.SortOption sortOption = (AnalyticsService.SortOption) cmbSort.getSelectedItem();

        SwingWorker<List<Patient>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<Patient> doInBackground() {
                return service.searchAndFilterPatients(query, urgencyFilter, statusFilter, sortOption);
            }

            @Override
            protected void done() {
                try {
                    populateTable(get());
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            "Search/filter failed: " + ex.getMessage(),
                            "Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void handleEditSelectedPatient() {
        int row = tblPatients.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this,
                    "Please select a patient row from the table first.",
                    "No Selection",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        int patientId = (Integer) tableModel.getValueAt(row, 0);
        Patient patient = service.getPatientById(patientId);
        if (patient == null) {
            JOptionPane.showMessageDialog(this,
                    "Could not find Patient #" + patientId + ".",
                    "Not Found",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (patient.getStatus() == PatientStatus.IN_TREATMENT) {
            JOptionPane.showMessageDialog(this,
                    "Patient #" + patientId + " (" + patient.getName() + ") is currently undergoing treatment.\n"
                            + "Editing is disabled until treatment completes.",
                    "Edit Blocked",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        JTextField editName = new JTextField(patient.getName(), 20);
        JTextField editAge = new JTextField(String.valueOf(patient.getAge()), 20);
        JTextField editSymptoms = new JTextField(patient.getSymptoms(), 20);
        JComboBox<Urgency> editUrgency = new JComboBox<>(Urgency.values());
        editUrgency.setSelectedItem(patient.getUrgency());

        JPanel dialogPanel = new JPanel(new GridLayout(4, 2, 8, 8));
        dialogPanel.add(new JLabel("Patient Name:"));
        dialogPanel.add(editName);
        dialogPanel.add(new JLabel("Age (1-150):"));
        dialogPanel.add(editAge);
        dialogPanel.add(new JLabel("Symptoms:"));
        dialogPanel.add(editSymptoms);
        dialogPanel.add(new JLabel("Urgency Category:"));
        dialogPanel.add(editUrgency);

        int result = JOptionPane.showConfirmDialog(this, dialogPanel,
                "Edit Patient #" + patientId,
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        SwingWorker<Patient, Void> worker = new SwingWorker<>() {
            @Override
            protected Patient doInBackground() throws Exception {
                return service.editPatient(
                        patientId,
                        editName.getText(),
                        editAge.getText(),
                        editSymptoms.getText(),
                        (Urgency) editUrgency.getSelectedItem()
                );
            }

            @Override
            protected void done() {
                try {
                    Patient updated = get();
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            "Updated Patient #" + updated.getPatientId() + " (" + updated.getName() + ").",
                            "Update Success",
                            JOptionPane.INFORMATION_MESSAGE);
                    refreshAllDataAsync();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    int type = (cause instanceof InvalidPatientException || cause instanceof PatientOperationException)
                            ? JOptionPane.WARNING_MESSAGE : JOptionPane.ERROR_MESSAGE;
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            cause.getMessage(),
                            "Update Failed",
                            type);
                }
            }
        };
        worker.execute();
    }

    private void handleDeleteSelectedPatient() {
        int row = tblPatients.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this,
                    "Please select a patient row to delete.",
                    "No Selection",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        int patientId = (Integer) tableModel.getValueAt(row, 0);
        String patientName = String.valueOf(tableModel.getValueAt(row, 1));
        String statusText = String.valueOf(tableModel.getValueAt(row, 5));

        if (PatientStatus.IN_TREATMENT.getDisplayName().equalsIgnoreCase(statusText)) {
            JOptionPane.showMessageDialog(this,
                    "Cannot delete Patient #" + patientId + " (" + patientName + ") while undergoing treatment.",
                    "Delete Blocked",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to permanently delete Patient #" + patientId + " (" + patientName + ")?",
                "Confirm Patient Deletion",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return service.deletePatient(patientId);
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            "Deleted Patient #" + patientId + " (" + patientName + ").",
                            "Deleted",
                            JOptionPane.INFORMATION_MESSAGE);
                    refreshAllDataAsync();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    int type = (cause instanceof PatientOperationException)
                            ? JOptionPane.WARNING_MESSAGE : JOptionPane.ERROR_MESSAGE;
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            cause.getMessage(),
                            "Delete Failed",
                            type);
                }
            }
        };
        worker.execute();
    }

    private void handleImportCSV() {
        JFileChooser chooser = new JFileChooser(new File("."));
        chooser.setDialogTitle("Import Patient Records from CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV Files (*.csv)", "csv"));

        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File sourceFile = chooser.getSelectedFile();
        btnImport.setEnabled(false);

        SwingWorker<CSVImportResult, Void> worker = new SwingWorker<>() {
            @Override
            protected CSVImportResult doInBackground() throws Exception {
                return service.importPatientsFromCSV(sourceFile);
            }

            @Override
            protected void done() {
                btnImport.setEnabled(true);
                try {
                    CSVImportResult result = get();
                    JTextArea summaryArea = new JTextArea(result.formatSummary(), 12, 48);
                    summaryArea.setEditable(false);
                    summaryArea.setFont(new Font("Consolas", Font.PLAIN, 12));
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            new JScrollPane(summaryArea),
                            "CSV Import Summary",
                            JOptionPane.INFORMATION_MESSAGE);
                    refreshAllDataAsync();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            "CSV import failed: " + cause.getMessage(),
                            "Import Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    private void handleExportCSV() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Patient Records to CSV");
        chooser.setSelectedFile(new File("exports/patients_export.csv"));

        int userSelection = chooser.showSaveDialog(this);
        if (userSelection == JFileChooser.APPROVE_OPTION) {
            File targetFile = chooser.getSelectedFile();
            if (!targetFile.getName().toLowerCase().endsWith(".csv")) {
                targetFile = new File(targetFile.getParentFile(), targetFile.getName() + ".csv");
            }
            if (targetFile.getParentFile() != null) {
                targetFile.getParentFile().mkdirs();
            }

            File finalTarget = targetFile;
            SwingWorker<Integer, Void> worker = new SwingWorker<>() {
                @Override
                protected Integer doInBackground() throws Exception {
                    List<Patient> list = service.getAllPatients();
                    return CSVExporter.exportToCSV(list, finalTarget);
                }

                @Override
                protected void done() {
                    try {
                        int count = get();
                        JOptionPane.showMessageDialog(HospitalDashboard.this,
                                "Successfully exported " + count + " records to:\n" + finalTarget.getAbsolutePath(),
                                "Export Complete",
                                JOptionPane.INFORMATION_MESSAGE);
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(HospitalDashboard.this,
                                "Failed to export CSV: " + ex.getMessage(),
                                "Export Error",
                                JOptionPane.ERROR_MESSAGE);
                    }
                }
            };
            worker.execute();
        }
    }

    // =========================================================================
    // ACTIVITY CONSOLE / LOG PANEL
    // =========================================================================
    private JPanel createConsolePanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBackground(COLOR_CARD_BG);
        panel.setBorder(new CompoundBorder(
                new LineBorder(COLOR_BORDER, 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));

        JLabel lbl = new JLabel("Real-Time Multithread Event Stream");
        lbl.setFont(FONT_SECTION_TITLE);
        lbl.setForeground(COLOR_NAVY_BLUE);
        panel.add(lbl, BorderLayout.NORTH);

        txtConsole = new JTextArea(5, 40);
        txtConsole.setEditable(false);
        txtConsole.setFont(new Font("Consolas", Font.PLAIN, 12));
        txtConsole.setBackground(Color.decode("#1E293B"));
        txtConsole.setForeground(Color.decode("#E2E8F0"));
        txtConsole.setLineWrap(true);

        JScrollPane scroll = new JScrollPane(txtConsole);
        scroll.setBorder(new LineBorder(COLOR_BORDER, 1));
        panel.add(scroll, BorderLayout.CENTER);

        return panel;
    }

    // =========================================================================
    // ASYNC REFRESH AND DATA MAPPING
    // =========================================================================
    public void refreshAllDataAsync() {
        String query = txtSearch != null ? txtSearch.getText() : "";
        Urgency urgencyFilter = cmbFilterUrgency != null ? getSelectedUrgencyFilter() : null;
        PatientStatus statusFilter = cmbFilterStatus != null ? getSelectedStatusFilter() : null;
        AnalyticsService.SortOption sortOption = cmbSort != null
                ? (AnalyticsService.SortOption) cmbSort.getSelectedItem()
                : AnalyticsService.SortOption.NEWEST_FIRST;

        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            private int emCount;
            private int prCount;
            private int nrCount;
            private int inTreatCount;
            private PatientReport report;
            private List<Patient> filteredPatients;
            private List<Patient> emQueue;
            private List<Patient> prQueue;
            private List<Patient> nrQueue;

            @Override
            protected Void doInBackground() {
                emCount = service.getEmergencyWaitingCount();
                prCount = service.getPriorityWaitingCount();
                nrCount = service.getNormalWaitingCount();
                inTreatCount = service.getInTreatmentCount();
                report = service.generateAnalyticsReport();
                filteredPatients = service.searchAndFilterPatients(query, urgencyFilter, statusFilter, sortOption);
                emQueue = service.getEmergencyWaitingPatients();
                prQueue = service.getPriorityWaitingPatients();
                nrQueue = service.getNormalWaitingPatients();
                return null;
            }

            @Override
            protected void done() {
                if (report != null) {
                    lblTotalCount.setText(String.valueOf(report.getTotalPatients()));
                    lblCompletedCount.setText(String.valueOf(report.getCompletedCount()));
                    updateAnalyticsPanel(report);
                }
                lblEmergencyCount.setText(String.valueOf(emCount));
                lblPriorityCount.setText(String.valueOf(prCount));
                lblNormalCount.setText(String.valueOf(nrCount));
                lblInTreatmentCount.setText(String.valueOf(inTreatCount));

                populateTable(filteredPatients);
                populateQueueTable(emergencyQueueModel, emQueue);
                populateQueueTable(priorityQueueModel, prQueue);
                populateQueueTable(normalQueueModel, nrQueue);
                renderDoctorCards();
            }
        };
        worker.execute();
    }

    private void populateTable(List<Patient> patients) {
        tableModel.setRowCount(0);
        if (patients == null) return;

        for (Patient p : patients) {
            tableModel.addRow(new Object[]{
                    p.getPatientId(),
                    p.getName(),
                    p.getAge(),
                    p.getSymptoms(),
                    p.getUrgency(),
                    p.getStatus() != null ? p.getStatus().getDisplayName() : "N/A",
                    p.getAssignedDoctor() != null ? p.getAssignedDoctor() : "—",
                    p.getRegisteredAt() != null ? TIME_FORMAT.format(p.getRegisteredAt()) : "—"
            });
        }
    }

    private void populateQueueTable(DefaultTableModel model, List<Patient> queueList) {
        if (model == null) return;
        model.setRowCount(0);
        if (queueList == null) return;

        int pos = 1;
        for (Patient p : queueList) {
            String posLabel = (pos == 1) ? "#1 NEXT" : "#" + pos;
            model.addRow(new Object[]{posLabel, p.getPatientId(), p.getName(), p.getAge()});
            pos++;
        }
    }

    private void updateAnalyticsPanel(PatientReport report) {
        if (lblAvgAge == null || analyticsMatrixModel == null || txtAnalyticsReport == null) {
            return;
        }
        lblAvgAge.setText(String.format("Average Patient Age: %.1f years  |  Total: %d  |  Waiting: %d  |  In Treatment: %d  |  Completed: %d",
                report.getAverageAge(),
                report.getTotalPatients(),
                report.getWaitingCount(),
                report.getInTreatmentCount(),
                report.getCompletedCount()));

        List<String> docs = report.getActiveDoctors();
        lblDoctorsInvolved.setText("Distinct Physicians Involved: " + (docs.isEmpty() ? "None yet" : String.join(", ", docs)));

        analyticsMatrixModel.setRowCount(0);
        int[][] matrix = report.getCategoryStatusMatrix();
        Urgency[] urgencies = Urgency.values();
        for (int r = 0; r < urgencies.length; r++) {
            int w = matrix[r][0];
            int t = matrix[r][1];
            int c = matrix[r][2];
            analyticsMatrixModel.addRow(new Object[]{
                    urgencies[r].getDisplayName(), w, t, c, (w + t + c)
            });
        }

        txtAnalyticsReport.setText(report.formatTextReport());
        txtAnalyticsReport.setCaretPosition(0);
    }

    private Color getUrgencyColor(Urgency u) {
        if (u == null) return COLOR_TEXT_MUTED;
        switch (u) {
            case EMERGENCY: return COLOR_EMERGENCY;
            case PRIORITY:  return COLOR_PRIORITY;
            case NORMAL:    return COLOR_NORMAL;
            default:        return COLOR_TEXT_MUTED;
        }
    }

    private void handleExit() {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to exit MediQueue?\nDoctor threads will be safely shut down.",
                "Confirm Exit",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            service.shutdown();
            dispose();
            System.exit(0);
        }
    }

    // =========================================================================
    // SERVICE LISTENER CALLBACKS (CALLED FROM BACKGROUND THREADS -> EDT)
    // =========================================================================
    @Override
    public void onDataChanged() {
        SwingUtilities.invokeLater(this::refreshAllDataAsync);
    }

    @Override
    public void onDoctorUpdated(Doctor doctor) {
        SwingUtilities.invokeLater(this::renderDoctorCards);
    }

    @Override
    public void onLogMessage(String message) {
        SwingUtilities.invokeLater(() -> {
            if (txtConsole != null) {
                txtConsole.append(message + "\n");
                txtConsole.setCaretPosition(txtConsole.getDocument().getLength());
            }
        });
    }

    // =========================================================================
    // TABLE CELL RENDERERS
    // =========================================================================
    private static class UrgencyCellRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (value instanceof Urgency) {
                Urgency u = (Urgency) value;
                setFont(new Font("Segoe UI", Font.BOLD, 12));
                switch (u) {
                    case EMERGENCY:
                        setForeground(COLOR_EMERGENCY);
                        break;
                    case PRIORITY:
                        setForeground(COLOR_PRIORITY);
                        break;
                    case NORMAL:
                        setForeground(COLOR_NORMAL);
                        break;
                }
            }
            return c;
        }
    }

    private static class StatusCellRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            String str = String.valueOf(value);
            if ("In Treatment".equalsIgnoreCase(str)) {
                setForeground(COLOR_IN_TREATMENT);
            } else if ("Completed".equalsIgnoreCase(str)) {
                setForeground(COLOR_NORMAL);
            } else {
                setForeground(COLOR_TEXT_MUTED);
            }
            return c;
        }
    }
}
