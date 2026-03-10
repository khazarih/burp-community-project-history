package burp;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class HistoryDatabase {

    private Connection connection;

    public HistoryDatabase(String dbFilePath) throws SQLException {
        File dbFile = new File(dbFilePath);
        File parentDir = dbFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("SQLite JDBC driver not found", e);
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + dbFilePath);
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA journal_mode=WAL");
            stmt.execute("PRAGMA synchronous=NORMAL");
            stmt.execute("PRAGMA case_sensitive_like=OFF");
        }
        createTables();
    }

    private void createTables() throws SQLException {
        String historySql = """
            CREATE TABLE IF NOT EXISTS history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp INTEGER NOT NULL,
                tool_source TEXT,
                method TEXT,
                url TEXT,
                host TEXT,
                port INTEGER,
                is_https INTEGER,
                status_code INTEGER,
                request_headers TEXT,
                request_body BLOB,
                response_headers TEXT,
                response_body BLOB,
                mime_type TEXT,
                content_length INTEGER,
                notes TEXT
            )
            """;
        String repeaterSql = """
            CREATE TABLE IF NOT EXISTS repeater_tabs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT,
                host TEXT,
                port INTEGER,
                is_https INTEGER,
                request TEXT
            )
            """;
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(historySql);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_history_url ON history(url)");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_history_timestamp ON history(timestamp)");
            stmt.execute(repeaterSql);
        }
    }

    public long insert(HistoryEntry entry) throws SQLException {
        String sql = """
            INSERT INTO history (timestamp, tool_source, method, url, host, port, is_https,
                status_code, request_headers, request_body, response_headers, response_body,
                mime_type, content_length, notes)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, entry.getTimestamp());
            ps.setString(2, entry.getToolSource());
            ps.setString(3, entry.getMethod());
            ps.setString(4, entry.getUrl());
            ps.setString(5, entry.getHost());
            ps.setInt(6, entry.getPort());
            ps.setInt(7, entry.isHttps() ? 1 : 0);
            ps.setInt(8, entry.getStatusCode());
            ps.setString(9, entry.getRequestHeaders());
            ps.setBytes(10, entry.getRequestBody());
            ps.setString(11, entry.getResponseHeaders());
            ps.setBytes(12, entry.getResponseBody());
            ps.setString(13, entry.getMimeType());
            ps.setInt(14, entry.getContentLength());
            ps.setString(15, entry.getNotes());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        return -1;
    }

    public List<HistoryEntry> getAll() throws SQLException {
        String sql = """
            SELECT id, timestamp, tool_source, method, url, host, port, is_https,
                status_code, mime_type, content_length, notes
            FROM history ORDER BY id ASC
            """;
        List<HistoryEntry> entries = new ArrayList<>();
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                entries.add(mapRowLight(rs));
            }
        }
        return entries;
    }

    public HistoryEntry getById(long id) throws SQLException {
        String sql = "SELECT * FROM history WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRowFull(rs);
                }
            }
        }
        return null;
    }

    public List<HistoryEntry> search(String query) throws SQLException {
        String sql = """
            SELECT id, timestamp, tool_source, method, url, host, port, is_https,
                status_code, mime_type, content_length, notes
            FROM history
            WHERE url LIKE ? OR method LIKE ? OR host LIKE ? OR notes LIKE ?
                OR CAST(status_code AS TEXT) LIKE ?
                OR request_headers LIKE ? OR response_headers LIKE ?
            ORDER BY id ASC
            """;
        List<HistoryEntry> entries = new ArrayList<>();
        String pattern = "%" + query + "%";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int i = 1; i <= 7; i++) {
                ps.setString(i, pattern);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(mapRowLight(rs));
                }
            }
        }
        return entries;
    }

    public void delete(long id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM history WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    public void clear() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("DELETE FROM history");
            stmt.execute("VACUUM");
        }
    }

    public void updateNotes(long id, String notes) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE history SET notes = ? WHERE id = ?")) {
            ps.setString(1, notes);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    // --- Repeater tabs ---

    public long insertRepeaterTab(RepeaterTabEntry tab) throws SQLException {
        String sql = "INSERT INTO repeater_tabs (name, host, port, is_https, request) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, tab.getName());
            ps.setString(2, tab.getHost());
            ps.setInt(3, tab.getPort());
            ps.setInt(4, tab.isHttps() ? 1 : 0);
            ps.setString(5, tab.getRequest());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        return -1;
    }

    public List<RepeaterTabEntry> getAllRepeaterTabs() throws SQLException {
        String sql = "SELECT * FROM repeater_tabs ORDER BY id ASC";
        List<RepeaterTabEntry> tabs = new ArrayList<>();
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                RepeaterTabEntry tab = new RepeaterTabEntry();
                tab.setId(rs.getLong("id"));
                tab.setName(rs.getString("name"));
                tab.setHost(rs.getString("host"));
                tab.setPort(rs.getInt("port"));
                tab.setHttps(rs.getInt("is_https") == 1);
                tab.setRequest(rs.getString("request"));
                tabs.add(tab);
            }
        }
        return tabs;
    }

    public void clearRepeaterTabs() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("DELETE FROM repeater_tabs");
        }
    }

    // --- Export ---

    public void exportToJson(File file) throws SQLException, IOException {
        List<HistoryEntry> entries = getAll();
        try (FileWriter writer = new FileWriter(file)) {
            writer.write("[\n");
            for (int i = 0; i < entries.size(); i++) {
                HistoryEntry e = entries.get(i);
                HistoryEntry full = getById(e.getId());
                writer.write("  {\n");
                writer.write("    \"id\": " + full.getId() + ",\n");
                writer.write("    \"timestamp\": " + full.getTimestamp() + ",\n");
                writer.write("    \"tool_source\": " + jsonString(full.getToolSource()) + ",\n");
                writer.write("    \"method\": " + jsonString(full.getMethod()) + ",\n");
                writer.write("    \"url\": " + jsonString(full.getUrl()) + ",\n");
                writer.write("    \"host\": " + jsonString(full.getHost()) + ",\n");
                writer.write("    \"port\": " + full.getPort() + ",\n");
                writer.write("    \"is_https\": " + full.isHttps() + ",\n");
                writer.write("    \"status_code\": " + full.getStatusCode() + ",\n");
                writer.write("    \"request_headers\": " + jsonString(full.getRequestHeaders()) + ",\n");
                writer.write("    \"request_body\": " + jsonString(full.getRequestBody() != null ? new String(full.getRequestBody()) : null) + ",\n");
                writer.write("    \"response_headers\": " + jsonString(full.getResponseHeaders()) + ",\n");
                writer.write("    \"response_body_length\": " + (full.getResponseBody() != null ? full.getResponseBody().length : 0) + ",\n");
                writer.write("    \"mime_type\": " + jsonString(full.getMimeType()) + ",\n");
                writer.write("    \"content_length\": " + full.getContentLength() + ",\n");
                writer.write("    \"notes\": " + jsonString(full.getNotes()) + "\n");
                writer.write("  }" + (i < entries.size() - 1 ? "," : "") + "\n");
            }
            writer.write("]\n");
        }
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException ignored) {}
    }

    private HistoryEntry mapRowLight(ResultSet rs) throws SQLException {
        HistoryEntry e = new HistoryEntry();
        e.setId(rs.getLong("id"));
        e.setTimestamp(rs.getLong("timestamp"));
        e.setToolSource(rs.getString("tool_source"));
        e.setMethod(rs.getString("method"));
        e.setUrl(rs.getString("url"));
        e.setHost(rs.getString("host"));
        e.setPort(rs.getInt("port"));
        e.setHttps(rs.getInt("is_https") == 1);
        e.setStatusCode(rs.getInt("status_code"));
        e.setMimeType(rs.getString("mime_type"));
        e.setContentLength(rs.getInt("content_length"));
        e.setNotes(rs.getString("notes"));
        return e;
    }

    private HistoryEntry mapRowFull(ResultSet rs) throws SQLException {
        HistoryEntry e = mapRowLight(rs);
        e.setRequestHeaders(rs.getString("request_headers"));
        e.setRequestBody(rs.getBytes("request_body"));
        e.setResponseHeaders(rs.getString("response_headers"));
        e.setResponseBody(rs.getBytes("response_body"));
        return e;
    }

    private static String jsonString(String s) {
        if (s == null) return "null";
        return "\"" + s.replace("\\", "\\\\")
                       .replace("\"", "\\\"")
                       .replace("\n", "\\n")
                       .replace("\r", "\\r")
                       .replace("\t", "\\t") + "\"";
    }
}
