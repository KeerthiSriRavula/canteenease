package com.canteenease.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Utility class for managing JDBC connections.
 * Defaults to password-free embedded H2 (in MySQL compatibility mode)
 * and seamlessly supports external MySQL 8+ via db.properties / db.local.properties
 * or environment variables (CANTEENEASE_DB_URL, CANTEENEASE_DB_USER, CANTEENEASE_DB_PASSWORD).
 */
public final class DBUtil {

    private static final String DEFAULT_PROPS_FILE = "db.properties";
    private static final String LOCAL_PROPS_FILE = "db.local.properties";
    private static final String H2_INIT_SQL = "h2-init.sql";
    private static final String MYSQL_INIT_SQL = "mysql-init.sql";

    private static String url;
    private static String username;
    private static String password;
    private static volatile boolean initialized = false;

    static {
        loadConfig();
        loadDrivers();
    }

    private DBUtil() {
    }

    private static void loadDrivers() {
        try {
            if (url.startsWith("jdbc:h2:")) {
                Class.forName("org.h2.Driver");
            } else {
                Class.forName("com.mysql.cj.jdbc.Driver");
            }
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Required JDBC Driver not found on classpath for: " + url, e);
        }
    }

    private static void loadConfig() {
        Properties props = new Properties();
        loadFromClasspath(props, DEFAULT_PROPS_FILE);
        loadFromClasspath(props, LOCAL_PROPS_FILE);

        url = firstNonEmpty(
                System.getenv("CANTEENEASE_DB_URL"),
                System.getProperty("canteenease.db.url"),
                props.getProperty("db.url")
        );
        username = firstNonEmpty(
                System.getenv("CANTEENEASE_DB_USER"),
                System.getProperty("canteenease.db.user"),
                props.getProperty("db.username")
        );
        password = firstNonNull(
                System.getenv("CANTEENEASE_DB_PASSWORD"),
                System.getProperty("canteenease.db.password"),
                props.getProperty("db.password", "")
        );
    }

    private static void loadFromClasspath(Properties props, String filename) {
        try (InputStream in = DBUtil.class.getClassLoader().getResourceAsStream(filename)) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load database configuration: " + filename, e);
        }
    }

    private static String firstNonEmpty(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.trim().isEmpty()) {
                return candidate.trim();
            }
        }
        return "";
    }

    private static String firstNonNull(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null) {
                return candidate;
            }
        }
        return "";
    }

    /**
     * Automatically creates tables and seeds sample data on first run for both
     * embedded H2 mode and newly provisioned MySQL databases.
     */
    public static synchronized void initializeIfNeeded() {
        if (initialized) {
            return;
        }
        if (url.startsWith("jdbc:h2:")) {
            executeSqlScript(H2_INIT_SQL);
        } else if (url.startsWith("jdbc:mysql:")) {
            executeSqlScript(MYSQL_INIT_SQL);
        }
        initialized = true;
    }

    private static void executeSqlScript(String resourceName) {
        StringBuilder script = new StringBuilder();
        try (InputStream in = DBUtil.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (in == null) {
                throw new IllegalStateException("Missing SQL initialization script: " + resourceName);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (!trimmed.startsWith("--")) {
                        script.append(line).append('\n');
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read SQL script: " + resourceName, e);
        }

        String[] statements = script.toString().split(";");
        try (Connection conn = DriverManager.getConnection(url, username, password);
             Statement stmt = conn.createStatement()) {
            for (String rawSql : statements) {
                String sql = rawSql.trim();
                if (!sql.isEmpty()) {
                    stmt.execute(sql);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialize embedded database: " + e.getMessage(), e);
        }
    }

    /**
     * Opens a new JDBC connection to the configured database.
     */
    public static Connection getConnection() throws SQLException {
        if (!initialized) {
            initializeIfNeeded();
        }
        return DriverManager.getConnection(url, username, password);
    }

    /**
     * Standalone connectivity test.
     */
    public static void main(String[] args) {
        System.out.println("Testing database connection to: " + url);
        try (Connection conn = getConnection()) {
            System.out.println("SUCCESS: Connected to database (" + conn.getMetaData().getDatabaseProductName() + ")");
        } catch (SQLException e) {
            System.err.println("FAILED: Could not connect to database: " + e.getMessage());
            System.exit(1);
        }
    }
}
