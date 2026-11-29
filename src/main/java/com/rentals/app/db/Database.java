package com.rentals.app.db;

import com.rentals.app.service.Passwords;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles SQLite connections, schema setup, migrations, and common queries.
 */
public final class Database {
    private static final String URL = "jdbc:sqlite:rental_management.db";

    private Database() {
    }

    public static Connection connect() throws SQLException {
        Connection connection = DriverManager.getConnection(URL);

        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }

        return connection;
    }

    public static void initialize() {
        String[] tables = {
                """
                CREATE TABLE IF NOT EXISTS users (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    username TEXT UNIQUE NOT NULL,
                    password_hash TEXT NOT NULL,
                    full_name TEXT NOT NULL,
                    email TEXT,
                    role TEXT NOT NULL DEFAULT 'OWNER',
                    status TEXT NOT NULL DEFAULT 'Pending',
                    created_at TEXT DEFAULT CURRENT_TIMESTAMP
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS properties (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    owner_id INTEGER,
                    name TEXT NOT NULL,
                    address TEXT,
                    description TEXT,
                    latitude REAL,
                    longitude REAL,
                    status TEXT DEFAULT 'Active',
                    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (owner_id) REFERENCES users(id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS rooms (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    property_id INTEGER NOT NULL,
                    room_number TEXT NOT NULL,
                    rate REAL NOT NULL DEFAULT 0,
                    description TEXT,
                    status TEXT DEFAULT 'Available',
                    FOREIGN KEY (property_id) REFERENCES properties(id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS tenants (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id INTEGER,
                    full_name TEXT NOT NULL,
                    phone TEXT,
                    email TEXT,
                    address TEXT,
                    document_ref TEXT,
                    status TEXT DEFAULT 'Active',
                    notes TEXT,
                    FOREIGN KEY (user_id) REFERENCES users(id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS leases (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    tenant_id INTEGER NOT NULL,
                    room_id INTEGER NOT NULL,
                    start_date TEXT NOT NULL,
                    end_date TEXT,
                    monthly_rent REAL NOT NULL,
                    deposit REAL DEFAULT 0,
                    status TEXT DEFAULT 'Active',
                    FOREIGN KEY (tenant_id) REFERENCES tenants(id),
                    FOREIGN KEY (room_id) REFERENCES rooms(id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS bills (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    lease_id INTEGER NOT NULL,
                    billing_month TEXT NOT NULL,
                    issue_date TEXT NOT NULL,
                    due_date TEXT NOT NULL,
                    rent REAL DEFAULT 0,
                    utilities REAL DEFAULT 0,
                    other_charges REAL DEFAULT 0,
                    total REAL DEFAULT 0,
                    amount_paid REAL DEFAULT 0,
                    status TEXT DEFAULT 'Unpaid',
                    notes TEXT,
                    FOREIGN KEY (lease_id) REFERENCES leases(id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS payments (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    bill_id INTEGER NOT NULL,
                    payment_date TEXT NOT NULL,
                    amount REAL NOT NULL,
                    method TEXT,
                    reference TEXT,
                    received_by TEXT,
                    FOREIGN KEY (bill_id) REFERENCES bills(id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS utilities (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    room_id INTEGER NOT NULL,
                    utility_type TEXT NOT NULL,
                    billing_month TEXT NOT NULL,
                    previous_reading REAL DEFAULT 0,
                    current_reading REAL DEFAULT 0,
                    rate_per_unit REAL DEFAULT 0,
                    amount REAL DEFAULT 0,
                    status TEXT DEFAULT 'Pending',
                    FOREIGN KEY (room_id) REFERENCES rooms(id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS maintenance (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    property_id INTEGER NOT NULL,
                    room_id INTEGER,
                    title TEXT NOT NULL,
                    description TEXT,
                    priority TEXT DEFAULT 'Normal',
                    status TEXT DEFAULT 'Pending',
                    reported_date TEXT NOT NULL,
                    assigned_to TEXT,
                    cost REAL DEFAULT 0,
                    FOREIGN KEY (property_id) REFERENCES properties(id),
                    FOREIGN KEY (room_id) REFERENCES rooms(id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS activity_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    username TEXT,
                    action TEXT NOT NULL,
                    details TEXT,
                    created_at TEXT DEFAULT CURRENT_TIMESTAMP
                )
                """
        };

        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            for (String table : tables) {
                statement.execute(table);
            }

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS room_types (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        property_id INTEGER NOT NULL,
                        name TEXT NOT NULL COLLATE NOCASE,
                        rate REAL NOT NULL,
                        UNIQUE (property_id, name),
                        FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE CASCADE
                    )
                    """);

            // Add columns introduced by newer versions of the application.
            ensureColumn(connection, "properties", "owner_id", "INTEGER");
            ensureColumn(connection, "properties", "latitude", "REAL");
            ensureColumn(connection, "properties", "longitude", "REAL");
            ensureColumn(connection, "tenants", "user_id", "INTEGER");
            ensureColumn(connection, "bills", "manual_other_charges", "REAL NOT NULL DEFAULT 0");

            boolean hadResolvedDate = hasColumn(connection, "maintenance", "resolved_date");
            ensureColumn(connection, "maintenance", "resolved_date", "TEXT");

            if (!hadResolvedDate) {
                statement.executeUpdate("""
                        UPDATE maintenance
                        SET resolved_date = reported_date
                        WHERE status = 'Resolved'
                        """);
            }

            // A room's occupancy is determined by whether it has an active lease.
            statement.executeUpdate("""
                    UPDATE rooms
                    SET status = CASE
                        WHEN EXISTS (
                            SELECT 1 FROM leases
                            WHERE leases.room_id = rooms.id
                              AND leases.status = 'Active'
                        ) THEN 'Occupied'
                        ELSE 'Vacant'
                    END
                    """);

            seed(connection);
        } catch (SQLException exception) {
            throw new RuntimeException("Could not initialize database", exception);
        }
    }

    private static boolean hasColumn(Connection connection, String table, String column)
            throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet columns = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (columns.next()) {
                if (column.equalsIgnoreCase(columns.getString("name"))) {
                    return true;
                }
            }
        }

        return false;
    }

    private static void ensureColumn(
            Connection connection,
            String table,
            String column,
            String type
    ) throws SQLException {
        if (hasColumn(connection, table, column)) {
            return;
        }

        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
        }
    }

    private static void seed(Connection connection) throws SQLException {
        long ownerId = findOwnerId(connection);
        boolean firstAccount = ownerId < 0;

        if (firstAccount) {
            ownerId = createDefaultOwner(connection);
        }

        // Keep the primary owner's credentials and attach the existing properties to that account.
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE properties SET owner_id = ?")) {
            statement.setLong(1, ownerId);
            statement.executeUpdate();
        }

        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE tenants SET user_id = NULL")) {
            statement.executeUpdate();
        }

        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE users SET role = 'OWNER', status = 'Active' WHERE id = ?")) {
            statement.setLong(1, ownerId);
            statement.executeUpdate();
        }

        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM users WHERE id <> ?")) {
            statement.setLong(1, ownerId);
            statement.executeUpdate();
        }

        if (!firstAccount || hasProperties(connection)) {
            return;
        }

        long propertyId;
        try (PreparedStatement statement = connection.prepareStatement(
                """
                INSERT INTO properties(owner_id, name, address, description, latitude, longitude, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setLong(1, ownerId);
            statement.setString(2, "Cedar Residences");
            statement.setString(3, "12 Cedar Street, Cebu City");
            statement.setString(4, "Sample multi-unit residential property");
            statement.setDouble(5, 10.3157);
            statement.setDouble(6, 123.8854);
            statement.setString(7, "Active");
            statement.executeUpdate();
        }

        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT id FROM properties ORDER BY id LIMIT 1")) {
            result.next();
            propertyId = result.getLong(1);
        }

        try (PreparedStatement statement = connection.prepareStatement(
                """
                INSERT INTO rooms(property_id, room_number, rate, description, status)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setLong(1, propertyId);
            statement.setString(2, "101");
            statement.setDouble(3, 8500);
            statement.setString(4, "Studio room");
            statement.setString(5, "Vacant");
            statement.executeUpdate();
        }
    }

    private static long findOwnerId(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     SELECT id
                     FROM users
                     ORDER BY CASE role
                         WHEN 'OWNER' THEN 0
                         WHEN 'ADMIN' THEN 1
                         ELSE 2
                     END, id
                     LIMIT 1
                     """)) {
            return result.next() ? result.getLong(1) : -1;
        }
    }

    private static long createDefaultOwner(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                """
                INSERT INTO users(username, password_hash, full_name, email, role, status)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, "owner");
            statement.setString(2, Passwords.hash("owner123"));
            statement.setString(3, "Property Owner");
            statement.setString(4, "owner@rental.local");
            statement.setString(5, "OWNER");
            statement.setString(6, "Active");
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }

        throw new SQLException("Could not create the default owner account.");
    }

    private static boolean hasProperties(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM properties")) {
            return result.next() && result.getInt(1) > 0;
        }
    }

    public static void deleteProperty(int propertyId, int ownerId) {
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);

            try {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT id FROM properties WHERE id = ? AND owner_id = ?")) {
                    bind(statement, propertyId, ownerId);

                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) {
                            throw new SQLException("Property not found or inaccessible.");
                        }
                    }
                }

                String rooms = "SELECT id FROM rooms WHERE property_id = ?";
                String leases = "SELECT id FROM leases WHERE room_id IN (" + rooms + ")";
                String bills = "SELECT id FROM bills WHERE lease_id IN (" + leases + ")";

                String[] deletes = {
                        "DELETE FROM payments WHERE bill_id IN (" + bills + ")",
                        "DELETE FROM bills WHERE lease_id IN (" + leases + ")",
                        "DELETE FROM leases WHERE room_id IN (" + rooms + ")",
                        "DELETE FROM utilities WHERE room_id IN (" + rooms + ")",
                        "DELETE FROM maintenance WHERE property_id = ? OR room_id IN (" + rooms + ")",
                        "DELETE FROM rooms WHERE property_id = ?",
                        "DELETE FROM room_types WHERE property_id = ?",
                        "DELETE FROM properties WHERE id = ? AND owner_id = ?"
                };

                for (int i = 0; i < deletes.length; i++) {
                    try (PreparedStatement statement = connection.prepareStatement(deletes[i])) {
                        statement.setInt(1, propertyId);

                        if (i == 4 || i == 7) {
                            if (i == 4) {
                                statement.setInt(2, propertyId);
                            } else {
                                statement.setInt(2, ownerId);
                            }
                        }

                        statement.executeUpdate();
                    }
                }

                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        } catch (SQLException exception) {
            throw new RuntimeException(exception.getMessage(), exception);
        }
    }

    public static List<Map<String, Object>> query(String sql, Object... arguments) {
        List<Map<String, Object>> rows = new ArrayList<>();

        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, arguments);

            try (ResultSet result = statement.executeQuery()) {
                ResultSetMetaData metadata = result.getMetaData();

                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();

                    for (int column = 1; column <= metadata.getColumnCount(); column++) {
                        row.put(metadata.getColumnLabel(column), result.getObject(column));
                    }

                    rows.add(row);
                }
            }
        } catch (SQLException exception) {
            throw new RuntimeException(exception.getMessage(), exception);
        }

        return rows;
    }

    public static int update(String sql, Object... arguments) {
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, arguments);
            return statement.executeUpdate();
        } catch (SQLException exception) {
            throw new RuntimeException(exception.getMessage(), exception);
        }
    }

    public static long insert(String sql, Object... arguments) {
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(
                     sql,
                     Statement.RETURN_GENERATED_KEYS
             )) {
            bind(statement, arguments);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : -1;
            }
        } catch (SQLException exception) {
            throw new RuntimeException(exception.getMessage(), exception);
        }
    }

    private static void bind(PreparedStatement statement, Object... arguments) throws SQLException {
        for (int i = 0; i < arguments.length; i++) {
            statement.setObject(i + 1, arguments[i]);
        }
    }

    public static void log(String username, String action, String details) {
        update(
                "INSERT INTO activity_logs(username, action, details) VALUES (?, ?, ?)",
                username,
                action,
                details
        );
    }
}
