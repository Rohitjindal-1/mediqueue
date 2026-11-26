package mediqueue.database;

import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * DatabaseConnection — Manages MySQL JDBC connections.
 * 
 * Reads credentials from config.properties (which is .gitignored).
 * 
 * IMPORTANT: This class does NOT share a single connection across threads.
 * Each call to getConnection() returns a NEW short-lived connection.
 * This is safe for multithreaded doctor operations.
 * 
 * Demonstrates:
 *   - JDBC DriverManager
 *   - Properties file loading
 *   - SQLException handling
 *   - Try-with-resources (callers use it to auto-close connections)
 */
public class DatabaseConnection {

    private static String url;
    private static String user;
    private static String password;
    private static boolean configured = false;

    /**
     * Loads database credentials from config.properties file.
     * Must be called once before any getConnection() call.
     * 
     * @throws IOException if config.properties is missing or unreadable
     */
    public static void loadConfig() throws IOException {
        Properties props = new Properties();

        // Try loading from config.properties in the project root
        try (FileInputStream fis = new FileInputStream("config.properties")) {
            props.load(fis);
        }

        url = props.getProperty("db.url");
        user = props.getProperty("db.user");
        password = props.getProperty("db.password");

        if (url == null || user == null || password == null) {
            throw new IOException(
                "Missing database configuration. Check config.properties has db.url, db.user, db.password");
        }

        configured = true;
        System.out.println("[DATABASE] Configuration loaded successfully");
    }

    /**
     * Returns a NEW database connection.
     * 
     * Each call creates a fresh connection — do NOT cache or share it.
     * Always use try-with-resources to auto-close:
     * 
     *   try (Connection conn = DatabaseConnection.getConnection()) {
     *       // use conn
     *   }
     * 
     * @return a new JDBC Connection to mediqueue_db
     * @throws SQLException if connection fails
     */
    public static Connection getConnection() throws SQLException {
        if (!configured) {
            throw new SQLException(
                "Database not configured. Call DatabaseConnection.loadConfig() first.");
        }
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Tests whether the database is reachable.
     * 
     * @return true if connection succeeds, false otherwise
     */
    public static boolean testConnection() {
        if (!configured) {
            return false;
        }
        try (Connection conn = DriverManager.getConnection(url, user, password)) {
            boolean ok = conn != null && conn.isValid(5);  // 5-second timeout
            if (!ok) {
                configured = false;
            }
            return ok;
        } catch (SQLException e) {
            System.err.println("[DATABASE] Connection test failed: " + e.getMessage());
            configured = false;
            return false;
        }
    }

    /**
     * Returns whether config has been loaded.
     */
    public static boolean isConfigured() {
        return configured;
    }
}
