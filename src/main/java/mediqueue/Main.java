package mediqueue;

import mediqueue.cli.HospitalCLI;
import mediqueue.database.DatabaseConnection;
import mediqueue.gui.HospitalDashboard;
import mediqueue.service.HospitalService;

import javax.swing.*;
import java.io.File;
import java.io.IOException;

/**
 * Main — Unified Application Entry Point for MediQueue V1.0.
 *
 * Supports both:
 *   1. Interactive Terminal CLI Mode (Default — No GUI needed, runs directly in terminal!)
 *   2. Swing GUI Mode (Pass "--gui" flag or launch via run-gui.bat)
 */
public class Main {

    public static void main(String[] args) {
        boolean launchGUI = false;
        for (String arg : args) {
            if ("--gui".equalsIgnoreCase(arg) || "-g".equalsIgnoreCase(arg)) {
                launchGUI = true;
                break;
            }
        }

        // Check for config.properties file; load if present
        boolean dbConnected = false;
        File configFile = new File("config.properties");

        if (configFile.exists()) {
            try {
                DatabaseConnection.loadConfig();
                dbConnected = DatabaseConnection.testConnection();
            } catch (IOException ignored) {}
        }

        // Initialize Hospital Service
        HospitalService service = new HospitalService();

        // JVM Shutdown Hook for clean thread termination
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            service.shutdown();
        }, "Shutdown-Hook-Thread"));

        if (launchGUI) {
            // Launch Java Swing GUI
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}

            final boolean finalDbConnected = dbConnected;
            SwingUtilities.invokeLater(() -> {
                HospitalDashboard dashboard = new HospitalDashboard(service, finalDbConnected);
                dashboard.setVisible(true);
                service.start();
            });
        } else {
            // Launch Interactive Terminal CLI (Default)
            HospitalCLI cli = new HospitalCLI(service, dbConnected);
            cli.start();
        }
    }
}
