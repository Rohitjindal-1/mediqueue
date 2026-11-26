package mediqueue.gui;

import mediqueue.exception.InvalidPatientException;
import mediqueue.model.Doctor;
import mediqueue.model.Patient;
import mediqueue.model.PatientStatus;
import mediqueue.model.Urgency;
import mediqueue.service.HospitalService;
import mediqueue.util.CSVExporter;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * HospitalDashboard — Main Swing Graphical User Interface for MediQueue V1.0.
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
 * Demonstrates:
 *   - Swing components (JFrame, JPanel, JTable, JScrollPane, JTextField, JComboBox, JButton, JLabel)
 *   - Layout Managers (BorderLayout, GridLayout, GridBagLayout, BoxLayout, FlowLayout)
 *   - SwingUtilities.invokeLater() for safe UI updates across worker threads
 *   - SwingWorker for non-blocking asynchronous database actions
 *   - Custom table cell renderers for color coding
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

    private static final Font FONT_HEADER_TITLE  = new Font("Segoe UI", Font.BOLD, 22);
    private static final Font FONT_TAGLINE       = new Font("Segoe UI", Font.PLAIN, 12);
    private static final Font FONT_CARD_VALUE    = new Font("Segoe UI", Font.BOLD, 24);
    private static final Font FONT_CARD_LABEL    = new Font("Segoe UI", Font.PLAIN, 12);
    private static final Font FONT_SECTION_TITLE = new Font("Segoe UI", Font.BOLD, 14);
    private static final Font FONT_BODY          = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font FONT_BOLD          = new Font("Segoe UI", Font.BOLD, 13);

    private final HospitalService service;
    private final boolean dbConnected;

    // --- Dashboard Summary Card Value Labels ---
    private JLabel lblEmergencyCount;
    private JLabel lblPriorityCount;
    private JLabel lblNormalCount;
    private JLabel lblCompletedCount;

    // --- Registration Form Components ---
    private JTextField txtName;
    private JTextField txtAge;
    private JTextField txtSymptoms;
    private JComboBox<Urgency> cmbUrgency;
    private JButton btnRegister;
    private JButton btnClear;

    // --- Doctor Cards Container ---
    private JPanel pnlDoctors;

    // --- Patient Table Components ---
    private JTable tblPatients;
    private DefaultTableModel tableModel;
    private JTextField txtSearch;
    private JButton btnSearch;
    private JButton btnRefresh;
    private JButton btnExport;

    // --- Live Console/Activity Area ---
    private JTextArea txtConsole;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public HospitalDashboard(HospitalService service, boolean dbConnected) {
        this.service = service;
        this.dbConnected = dbConnected;

        setTitle("MediQueue V1.0 — Hospital Queue Management System");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1280, 820);
        setMinimumSize(new Dimension(1050, 700));
        setLocationRelativeTo(null);

        // Window closing confirmation & graceful shutdown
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

        // 2. Center Workspace (Split into Left Controls + Right Table & Status)
        JPanel pnlCenter = new JPanel(new BorderLayout(12, 12));
        pnlCenter.setOpaque(false);

        // Summary Cards on Top of Center Area
        pnlCenter.add(createSummaryCardsPanel(), BorderLayout.NORTH);

        // Main Split Pane: Left (Registration + Doctors) & Right (Table + Activity Log)
        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        mainSplit.setResizeWeight(0.38);
        mainSplit.setDividerSize(6);
        mainSplit.setOpaque(false);
        mainSplit.setBorder(null);

        // Left Side: Registration form on top, Doctor status cards below
        JPanel pnlLeft = new JPanel(new BorderLayout(10, 10));
        pnlLeft.setOpaque(false);
        pnlLeft.add(createRegistrationPanel(), BorderLayout.NORTH);
        pnlLeft.add(createDoctorStatusPanel(), BorderLayout.CENTER);
        mainSplit.setLeftComponent(pnlLeft);

        // Right Side: Records Table on top, Activity console below
        JPanel pnlRight = new JPanel(new BorderLayout(10, 10));
        pnlRight.setOpaque(false);
        pnlRight.add(createTablePanel(), BorderLayout.CENTER);
        pnlRight.add(createConsolePanel(), BorderLayout.SOUTH);
        mainSplit.setRightComponent(pnlRight);

        pnlCenter.add(mainSplit, BorderLayout.CENTER);
        root.add(pnlCenter, BorderLayout.CENTER);

        setContentPane(root);
    }

    // =========================================================================
    // HEADER PANEL
    // =========================================================================
    private JPanel createHeaderPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 5));
        panel.setBackground(COLOR_NAVY_BLUE);
        panel.setBorder(new EmptyBorder(12, 20, 12, 20));

        // Left Branding
        JPanel pnlBrand = new JPanel();
        pnlBrand.setLayout(new BoxLayout(pnlBrand, BoxLayout.Y_AXIS));
        pnlBrand.setOpaque(false);

        JLabel lblTitle = new JLabel("MediQueue V1.0");
        lblTitle.setFont(FONT_HEADER_TITLE);
        lblTitle.setForeground(COLOR_WHITE);

        JLabel lblTagline = new JLabel("Prioritize Care. Optimize Queues. — Smart Emergency & Multi-Queue Management");
        lblTagline.setFont(FONT_TAGLINE);
        lblTagline.setForeground(new Color(220, 235, 245));

        pnlBrand.add(lblTitle);
        pnlBrand.add(Box.createVerticalStrut(3));
        pnlBrand.add(lblTagline);

        // Right Indicators (DB status + Version badge)
        JPanel pnlStatus = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        pnlStatus.setOpaque(false);

        JLabel lblDb = new JLabel(dbConnected ? "● Database: Connected (MySQL)" : "● Database: Offline");
        lblDb.setFont(FONT_BOLD);
        lblDb.setForeground(dbConnected ? Color.decode("#4ADE80") : Color.decode("#F87171"));

        JLabel lblVersion = new JLabel("Ver 1.0");
        lblVersion.setOpaque(true);
        lblVersion.setBackground(COLOR_MEDICAL_TEAL);
        lblVersion.setForeground(COLOR_WHITE);
        lblVersion.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblVersion.setBorder(new EmptyBorder(4, 10, 4, 10));

        pnlStatus.add(lblDb);
        pnlStatus.add(lblVersion);

        panel.add(pnlBrand, BorderLayout.WEST);
        panel.add(pnlStatus, BorderLayout.EAST);

        return panel;
    }

    // =========================================================================
    // SUMMARY CARDS
    // =========================================================================
    private JPanel createSummaryCardsPanel() {
        JPanel panel = new JPanel(new GridLayout(1, 4, 12, 0));
        panel.setOpaque(false);

        lblEmergencyCount = new JLabel("0", SwingConstants.CENTER);
        lblPriorityCount  = new JLabel("0", SwingConstants.CENTER);
        lblNormalCount    = new JLabel("0", SwingConstants.CENTER);
        lblCompletedCount = new JLabel("0", SwingConstants.CENTER);

        panel.add(createCard("Emergency Waiting", lblEmergencyCount, COLOR_EMERGENCY));
        panel.add(createCard("Priority Waiting", lblPriorityCount, COLOR_PRIORITY));
        panel.add(createCard("Normal Waiting", lblNormalCount, COLOR_NORMAL));
        panel.add(createCard("Total Completed", lblCompletedCount, COLOR_MEDICAL_TEAL));

        return panel;
    }

    private JPanel createCard(String title, JLabel valueLabel, Color accentColor) {
        JPanel card = new JPanel(new BorderLayout(5, 5));
        card.setBackground(COLOR_CARD_BG);
        card.setBorder(new CompoundBorder(
                new LineBorder(COLOR_BORDER, 1, true),
                new EmptyBorder(10, 15, 10, 15)
        ));

        // Top accent line
        JPanel accent = new JPanel();
        accent.setBackground(accentColor);
        accent.setPreferredSize(new Dimension(100, 4));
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
                new EmptyBorder(12, 14, 12, 14)
        ));

        JLabel lblSection = new JLabel("Patient Registration Form");
        lblSection.setFont(FONT_SECTION_TITLE);
        lblSection.setForeground(COLOR_NAVY_BLUE);
        panel.add(lblSection, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        form.setBorder(new EmptyBorder(10, 0, 10, 0));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 2, 4, 2);

        // Row 1: Name
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.3;
        form.add(new JLabel("Patient Name:"), gbc);
        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 0.7;
        txtName = new JTextField();
        txtName.setFont(FONT_BODY);
        form.add(txtName, gbc);

        // Row 2: Age
        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.3;
        form.add(new JLabel("Age (Years):"), gbc);
        gbc.gridx = 1; gbc.gridy = 1; gbc.weightx = 0.7;
        txtAge = new JTextField();
        txtAge.setFont(FONT_BODY);
        form.add(txtAge, gbc);

        // Row 3: Symptoms
        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0.3;
        form.add(new JLabel("Symptoms:"), gbc);
        gbc.gridx = 1; gbc.gridy = 2; gbc.weightx = 0.7;
        txtSymptoms = new JTextField();
        txtSymptoms.setFont(FONT_BODY);
        form.add(txtSymptoms, gbc);

        // Row 4: Urgency
        gbc.gridx = 0; gbc.gridy = 3; gbc.weightx = 0.3;
        form.add(new JLabel("Urgency Category:"), gbc);
        gbc.gridx = 1; gbc.gridy = 3; gbc.weightx = 0.7;
        cmbUrgency = new JComboBox<>(Urgency.values());
        cmbUrgency.setSelectedItem(Urgency.NORMAL);
        cmbUrgency.setFont(FONT_BODY);
        form.add(cmbUrgency, gbc);

        panel.add(form, BorderLayout.CENTER);

        // Buttons
        JPanel pnlBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        pnlBtns.setOpaque(false);

        btnClear = new JButton("Clear");
        btnClear.setFont(FONT_BODY);
        btnClear.addActionListener(e -> clearForm());

        btnRegister = new JButton("Register Patient");
        btnRegister.setFont(FONT_BOLD);
        btnRegister.setBackground(COLOR_MEDICAL_TEAL);
        btnRegister.setForeground(COLOR_WHITE);
        btnRegister.setFocusPainted(false);
        btnRegister.addActionListener(e -> handleRegistration());

        pnlBtns.add(btnClear);
        pnlBtns.add(btnRegister);

        panel.add(pnlBtns, BorderLayout.SOUTH);

        return panel;
    }

    private void clearForm() {
        txtName.setText("");
        txtAge.setText("");
        txtSymptoms.setText("");
        cmbUrgency.setSelectedItem(Urgency.NORMAL);
        txtName.requestFocus();
    }

    private void handleRegistration() {
        String name = txtName.getText();
        String ageStr = txtAge.getText();
        String symptoms = txtSymptoms.getText();
        Urgency urgency = (Urgency) cmbUrgency.getSelectedItem();

        btnRegister.setEnabled(false);

        // Non-blocking SwingWorker for database write & registration
        SwingWorker<Patient, Void> worker = new SwingWorker<>() {
            @Override
            protected Patient doInBackground() throws Exception {
                return service.registerPatient(name, ageStr, symptoms, urgency);
            }

            @Override
            protected void done() {
                btnRegister.setEnabled(true);
                try {
                    Patient registered = get();
                    JOptionPane.showMessageDialog(HospitalDashboard.this,
                            "Patient '" + registered.getName() + "' successfully registered!\n" +
                            "Generated Patient ID: #" + registered.getPatientId() + "\n" +
                            "Enqueued to: " + registered.getUrgency() + " Queue",
                            "Registration Success",
                            JOptionPane.INFORMATION_MESSAGE);
                    clearForm();
                    refreshAllDataAsync();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    if (cause instanceof InvalidPatientException) {
                        JOptionPane.showMessageDialog(HospitalDashboard.this,
                                cause.getMessage(),
                                "Validation Error",
                                JOptionPane.WARNING_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(HospitalDashboard.this,
                                "Failed to register patient: " + cause.getMessage(),
                                "Database / System Error",
                                JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        };
        worker.execute();
    }

    // =========================================================================
    // DOCTOR STATUS PANEL
    // =========================================================================
    private JPanel createDoctorStatusPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(COLOR_CARD_BG);
        panel.setBorder(new CompoundBorder(
                new LineBorder(COLOR_BORDER, 1, true),
                new EmptyBorder(12, 14, 12, 14)
        ));

        JLabel lblTitle = new JLabel("Live Doctor Simulation (3 Concurrent Threads)");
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
        JPanel card = new JPanel(new BorderLayout(8, 4));
        card.setBackground(doctor.isAvailable() ? Color.decode("#F8FAFC") : Color.decode("#FEF3C7"));
        card.setBorder(new CompoundBorder(
                new LineBorder(doctor.isAvailable() ? COLOR_BORDER : COLOR_PRIORITY, 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));

        // Left info: Doctor name & status badge
        JPanel pnlLeft = new JPanel();
        pnlLeft.setLayout(new BoxLayout(pnlLeft, BoxLayout.Y_AXIS));
        pnlLeft.setOpaque(false);

        JLabel lblName = new JLabel(doctor.getName());
        lblName.setFont(FONT_BOLD);
        lblName.setForeground(COLOR_NAVY_BLUE);

        JLabel lblStatus = new JLabel(doctor.isAvailable() ? "● AVAILABLE (Waiting)" : "● TREATING PATIENT");
        lblStatus.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblStatus.setForeground(doctor.isAvailable() ? COLOR_NORMAL : Color.decode("#B45309"));

        pnlLeft.add(lblName);
        pnlLeft.add(Box.createVerticalStrut(2));
        pnlLeft.add(lblStatus);

        // Right info: Current patient
        JPanel pnlRight = new JPanel();
        pnlRight.setLayout(new BoxLayout(pnlRight, BoxLayout.Y_AXIS));
        pnlRight.setOpaque(false);

        Patient current = doctor.getCurrentPatient();
        if (current != null) {
            JLabel lblPat = new JLabel("Patient: #" + current.getPatientId() + " " + current.getName());
            lblPat.setFont(FONT_BODY);
            lblPat.setForeground(COLOR_NAVY_BLUE);

            JLabel lblUrg = new JLabel("Urgency: " + current.getUrgency());
            lblUrg.setFont(new Font("Segoe UI", Font.BOLD, 11));
            lblUrg.setForeground(getUrgencyColor(current.getUrgency()));

            pnlRight.add(lblPat);
            pnlRight.add(lblUrg);
        } else {
            JLabel lblIdle = new JLabel("Idle");
            lblIdle.setFont(FONT_BODY);
            lblIdle.setForeground(COLOR_TEXT_MUTED);
            pnlRight.add(lblIdle);
        }

        card.add(pnlLeft, BorderLayout.WEST);
        card.add(pnlRight, BorderLayout.EAST);
        return card;
    }

    // =========================================================================
    // PATIENT RECORDS TABLE PANEL
    // =========================================================================
    private JPanel createTablePanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBackground(COLOR_CARD_BG);
        panel.setBorder(new CompoundBorder(
                new LineBorder(COLOR_BORDER, 1, true),
                new EmptyBorder(12, 14, 12, 14)
        ));

        // Top Toolbar: Search + Refresh + Export
        JPanel pnlToolbar = new JPanel(new BorderLayout(8, 0));
        pnlToolbar.setOpaque(false);

        JPanel pnlSearch = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        pnlSearch.setOpaque(false);

        JLabel lblSearch = new JLabel("Search:");
        lblSearch.setFont(FONT_BOLD);
        txtSearch = new JTextField(15);
        txtSearch.setFont(FONT_BODY);
        txtSearch.setToolTipText("Enter Patient Name or ID");
        txtSearch.addActionListener(e -> executeSearch());

        btnSearch = new JButton("Find");
        btnSearch.setFont(FONT_BODY);
        btnSearch.addActionListener(e -> executeSearch());

        pnlSearch.add(lblSearch);
        pnlSearch.add(txtSearch);
        pnlSearch.add(btnSearch);

        JPanel pnlActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        pnlActions.setOpaque(false);

        btnRefresh = new JButton("Refresh");
        btnRefresh.setFont(FONT_BODY);
        btnRefresh.addActionListener(e -> refreshAllDataAsync());

        btnExport = new JButton("Export CSV");
        btnExport.setFont(FONT_BOLD);
        btnExport.setBackground(COLOR_NAVY_BLUE);
        btnExport.setForeground(COLOR_WHITE);
        btnExport.setFocusPainted(false);
        btnExport.addActionListener(e -> handleExportCSV());

        pnlActions.add(btnRefresh);
        pnlActions.add(btnExport);

        pnlToolbar.add(pnlSearch, BorderLayout.WEST);
        pnlToolbar.add(pnlActions, BorderLayout.EAST);

        panel.add(pnlToolbar, BorderLayout.NORTH);

        // Table setup
        String[] columns = {"ID", "Patient Name", "Age", "Urgency", "Status", "Assigned Doctor", "Registered At"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Read-only table
            }
        };

        tblPatients = new JTable(tableModel);
        tblPatients.setFont(FONT_BODY);
        tblPatients.setRowHeight(26);
        tblPatients.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblPatients.setShowGrid(true);
        tblPatients.setGridColor(Color.decode("#E2E8F0"));

        JTableHeader header = tblPatients.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(COLOR_NAVY_BLUE);
        header.setForeground(COLOR_WHITE);
        header.setReorderingAllowed(false);

        // Column widths
        tblPatients.getColumnModel().getColumn(0).setPreferredWidth(50);
        tblPatients.getColumnModel().getColumn(1).setPreferredWidth(140);
        tblPatients.getColumnModel().getColumn(2).setPreferredWidth(50);
        tblPatients.getColumnModel().getColumn(3).setPreferredWidth(100);
        tblPatients.getColumnModel().getColumn(4).setPreferredWidth(110);
        tblPatients.getColumnModel().getColumn(5).setPreferredWidth(140);
        tblPatients.getColumnModel().getColumn(6).setPreferredWidth(150);

        // Custom Cell Renderers for Colors
        tblPatients.getColumnModel().getColumn(3).setCellRenderer(new UrgencyCellRenderer());
        tblPatients.getColumnModel().getColumn(4).setCellRenderer(new StatusCellRenderer());

        JScrollPane scroll = new JScrollPane(tblPatients);
        scroll.setBorder(new LineBorder(COLOR_BORDER, 1));
        panel.add(scroll, BorderLayout.CENTER);

        return panel;
    }

    private void executeSearch() {
        String query = txtSearch.getText();
        SwingWorker<List<Patient>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<Patient> doInBackground() {
                return service.searchPatients(query);
            }

            @Override
            protected void done() {
                try {
                    populateTable(get());
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(HospitalDashboard.this, "Search failed: " + ex.getMessage());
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
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            private int emCount;
            private int prCount;
            private int nrCount;
            private int cmCount;
            private List<Patient> patients;

            @Override
            protected Void doInBackground() {
                emCount = service.getEmergencyWaitingCount();
                prCount = service.getPriorityWaitingCount();
                nrCount = service.getNormalWaitingCount();
                cmCount = service.getCompletedCount();
                patients = service.getAllPatients();
                return null;
            }

            @Override
            protected void done() {
                lblEmergencyCount.setText(String.valueOf(emCount));
                lblPriorityCount.setText(String.valueOf(prCount));
                lblNormalCount.setText(String.valueOf(nrCount));
                lblCompletedCount.setText(String.valueOf(cmCount));

                populateTable(patients);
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
                    p.getUrgency(),
                    p.getStatus() != null ? p.getStatus().getDisplayName() : "N/A",
                    p.getAssignedDoctor() != null ? p.getAssignedDoctor() : "—",
                    p.getRegisteredAt() != null ? TIME_FORMAT.format(p.getRegisteredAt()) : "—"
            });
        }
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
    // SERVICE LISTENER CALLBACKS (CALLED FROM BACKGROUND THREADS)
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
                setForeground(Color.decode("#B45309"));
            } else if ("Completed".equalsIgnoreCase(str)) {
                setForeground(COLOR_NORMAL);
            } else {
                setForeground(COLOR_TEXT_MUTED);
            }
            return c;
        }
    }
}
