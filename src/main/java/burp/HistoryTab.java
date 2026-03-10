package burp;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.logging.Logging;
import burp.api.montoya.ui.editor.HttpRequestEditor;
import burp.api.montoya.ui.editor.HttpResponseEditor;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import burp.api.montoya.http.HttpService;

import static burp.api.montoya.http.message.requests.HttpRequest.httpRequest;
import static burp.api.montoya.http.message.responses.HttpResponse.httpResponse;

public class HistoryTab extends JPanel {

    private final MontoyaApi api;
    private HistoryDatabase db;
    private final Logging logging;
    private final HistoryTableModel tableModel;
    private final JTable table;
    private final HttpRequestEditor requestEditor;
    private final HttpResponseEditor responseEditor;
    private final List<HistoryEntry> entries;
    private final JTextField searchField;
    private final JLabel projectLabel;
    private final JButton closeProjectButton;

    public HistoryTab(MontoyaApi api) {
        this.api = api;
        this.db = null;
        this.logging = api.logging();
        this.entries = new ArrayList<>();

        setLayout(new BorderLayout());

        // --- Project toolbar (top) ---
        JPanel projectBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton newProjectButton = new JButton("New Project");
        JButton openProjectButton = new JButton("Open Project");
        closeProjectButton = new JButton("Close Project");
        closeProjectButton.setEnabled(false);
        projectLabel = new JLabel("No project open");

        projectBar.add(newProjectButton);
        projectBar.add(openProjectButton);
        projectBar.add(closeProjectButton);
        projectBar.add(Box.createHorizontalStrut(10));
        projectBar.add(projectLabel);

        // --- Filter toolbar ---
        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        searchField = new JTextField(30);
        JButton searchButton = new JButton("Search");
        JButton clearSearchButton = new JButton("Show All");
        JButton clearDbButton = new JButton("Clear DB");
        JButton exportButton = new JButton("Export JSON");
        JButton importButton = new JButton("Import Burp History");

        filterBar.add(new JLabel("Filter:"));
        filterBar.add(searchField);
        filterBar.add(searchButton);
        filterBar.add(clearSearchButton);
        filterBar.add(Box.createHorizontalStrut(20));
        filterBar.add(importButton);
        filterBar.add(exportButton);
        filterBar.add(clearDbButton);

        // Stack both toolbars
        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.add(projectBar);
        topPanel.add(filterBar);
        add(topPanel, BorderLayout.NORTH);

        // Table
        tableModel = new HistoryTableModel();
        table = new JTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);

        // Column widths
        table.getColumnModel().getColumn(0).setPreferredWidth(50);   // #
        table.getColumnModel().getColumn(1).setPreferredWidth(150);  // Time
        table.getColumnModel().getColumn(2).setPreferredWidth(60);   // Method
        table.getColumnModel().getColumn(3).setPreferredWidth(500);  // URL
        table.getColumnModel().getColumn(4).setPreferredWidth(60);   // Status
        table.getColumnModel().getColumn(5).setPreferredWidth(80);   // MIME
        table.getColumnModel().getColumn(6).setPreferredWidth(70);   // Length
        table.getColumnModel().getColumn(7).setPreferredWidth(60);   // Tool

        JScrollPane tableScroll = new JScrollPane(table);

        // Request/Response editors
        requestEditor = api.userInterface().createHttpRequestEditor();
        responseEditor = api.userInterface().createHttpResponseEditor();

        JTabbedPane editorTabs = new JTabbedPane();
        editorTabs.addTab("Request", requestEditor.uiComponent());
        editorTabs.addTab("Response", responseEditor.uiComponent());

        // Split pane
        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, editorTabs);
        splitPane.setResizeWeight(0.5);
        add(splitPane, BorderLayout.CENTER);

        // Selection listener - lazy load bodies
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int viewRow = table.getSelectedRow();
                if (viewRow >= 0) {
                    int modelRow = table.convertRowIndexToModel(viewRow);
                    loadEntryDetails(modelRow);
                }
            }
        });

        // Context menu
        JPopupMenu contextMenu = new JPopupMenu();
        JMenuItem copyUrl = new JMenuItem("Copy URL");
        JMenuItem sendToRepeater = new JMenuItem("Send to Repeater");
        JMenuItem saveToProject = new JMenuItem("Save to Project (Repeater)");
        JMenuItem addNote = new JMenuItem("Add Note");
        JMenuItem deleteEntry = new JMenuItem("Delete Entry");

        contextMenu.add(copyUrl);
        contextMenu.add(sendToRepeater);
        contextMenu.add(saveToProject);
        contextMenu.addSeparator();
        contextMenu.add(addNote);
        contextMenu.addSeparator();
        contextMenu.add(deleteEntry);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) { showPopup(e); }
            @Override
            public void mouseReleased(MouseEvent e) { showPopup(e); }
            private void showPopup(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    int row = table.rowAtPoint(e.getPoint());
                    if (row >= 0) {
                        table.setRowSelectionInterval(row, row);
                        contextMenu.show(e.getComponent(), e.getX(), e.getY());
                    }
                }
            }
        });

        // Context menu actions
        copyUrl.addActionListener(e -> {
            int modelRow = getSelectedModelRow();
            if (modelRow >= 0) {
                String url = entries.get(modelRow).getUrl();
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
            }
        });

        sendToRepeater.addActionListener(e -> {
            int modelRow = getSelectedModelRow();
            if (modelRow >= 0) {
                sendEntryToRepeater(modelRow, true);
            }
        });

        saveToProject.addActionListener(e -> {
            int modelRow = getSelectedModelRow();
            if (modelRow >= 0 && db != null) {
                saveEntryAsRepeaterTab(modelRow);
            }
        });

        addNote.addActionListener(e -> {
            if (db == null) return;
            int modelRow = getSelectedModelRow();
            if (modelRow >= 0) {
                HistoryEntry entry = entries.get(modelRow);
                String note = JOptionPane.showInputDialog(this, "Enter note:", entry.getNotes());
                if (note != null) {
                    try {
                        db.updateNotes(entry.getId(), note);
                        entry.setNotes(note);
                    } catch (Exception ex) {
                        logging.logToError("Failed to update note: " + ex.getMessage());
                    }
                }
            }
        });

        deleteEntry.addActionListener(e -> {
            if (db == null) return;
            int modelRow = getSelectedModelRow();
            if (modelRow >= 0) {
                try {
                    db.delete(entries.get(modelRow).getId());
                    entries.remove(modelRow);
                    tableModel.fireTableRowsDeleted(modelRow, modelRow);
                } catch (Exception ex) {
                    logging.logToError("Failed to delete entry: " + ex.getMessage());
                }
            }
        });

        // Filter toolbar actions
        searchButton.addActionListener(e -> performSearch());
        searchField.addActionListener(e -> performSearch());

        clearSearchButton.addActionListener(e -> {
            searchField.setText("");
            reloadAll();
        });

        clearDbButton.addActionListener(e -> {
            if (db == null) return;
            int confirm = JOptionPane.showConfirmDialog(this,
                "Delete ALL history entries? This cannot be undone.",
                "Clear Database", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                try {
                    db.clear();
                    entries.clear();
                    tableModel.fireTableDataChanged();
                } catch (Exception ex) {
                    logging.logToError("Failed to clear DB: " + ex.getMessage());
                }
            }
        });

        exportButton.addActionListener(e -> {
            if (db == null) return;
            JFileChooser fc = new JFileChooser();
            fc.setSelectedFile(new File("burp-history-export.json"));
            if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                try {
                    db.exportToJson(fc.getSelectedFile());
                    JOptionPane.showMessageDialog(this, "Exported " + entries.size() + " entries.");
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        importButton.addActionListener(e -> {
            if (db == null) return;
            importFromBurpHistory();
        });

        // --- Project button actions ---
        newProjectButton.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setDialogTitle("Create New Project");
            fc.setFileFilter(new FileNameExtensionFilter("Burp History Project (*.burpdb)", "burpdb"));
            fc.setSelectedFile(new File("project.burpdb"));
            if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                File file = fc.getSelectedFile();
                String path = file.getAbsolutePath();
                if (!path.endsWith(".burpdb")) {
                    path += ".burpdb";
                    file = new File(path);
                }
                openProjectFile(file);
            }
        });

        openProjectButton.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setDialogTitle("Open Project");
            fc.setFileFilter(new FileNameExtensionFilter("Burp History Project (*.burpdb)", "burpdb"));
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                openProjectFile(fc.getSelectedFile());
            }
        });

        closeProjectButton.addActionListener(e -> closeProject());

        // No auto-load — table starts empty
    }

    private void openProjectFile(File file) {
        // Close any existing project first
        if (db != null) {
            closeProject();
        }
        try {
            db = new HistoryDatabase(file.getAbsolutePath());
            projectLabel.setText("Project: " + file.getName());
            closeProjectButton.setEnabled(true);
            reloadAll();
            restoreRepeaterTabs();
            logging.logToOutput("Opened project: " + file.getAbsolutePath());
        } catch (Exception ex) {
            logging.logToError("Failed to open project: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, "Failed to open project: " + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void closeProject() {
        if (db != null) {
            db.close();
            db = null;
        }
        entries.clear();
        tableModel.fireTableDataChanged();
        projectLabel.setText("No project open");
        closeProjectButton.setEnabled(false);
        logging.logToOutput("Project closed.");
    }

    public HistoryDatabase getDatabase() {
        return db;
    }

    private void sendEntryToRepeater(int modelRow, boolean alsoSaveToProject) {
        try {
            HistoryEntry full = db.getById(entries.get(modelRow).getId());
            if (full != null && full.getRequestHeaders() != null) {
                String rawRequest = full.getRequestHeaders();
                if (full.getRequestBody() != null && full.getRequestBody().length > 0) {
                    rawRequest += "\r\n" + new String(full.getRequestBody());
                }
                HttpService service = HttpService.httpService(full.getHost(), full.getPort(), full.isHttps());
                api.repeater().sendToRepeater(httpRequest(service, rawRequest));

                if (alsoSaveToProject && db != null) {
                    saveEntryAsRepeaterTab(modelRow);
                }
            }
        } catch (Exception ex) {
            logging.logToError("Send to Repeater failed: " + ex.getMessage());
        }
    }

    private void saveEntryAsRepeaterTab(int modelRow) {
        try {
            HistoryEntry full = db.getById(entries.get(modelRow).getId());
            if (full == null || full.getRequestHeaders() == null) return;

            String rawRequest = full.getRequestHeaders();
            if (full.getRequestBody() != null && full.getRequestBody().length > 0) {
                rawRequest += "\r\n" + new String(full.getRequestBody());
            }

            RepeaterTabEntry tab = new RepeaterTabEntry();
            tab.setName(full.getMethod() + " " + full.getUrl());
            tab.setHost(full.getHost());
            tab.setPort(full.getPort());
            tab.setHttps(full.isHttps());
            tab.setRequest(rawRequest);
            db.insertRepeaterTab(tab);
        } catch (Exception ex) {
            logging.logToError("Failed to save repeater tab: " + ex.getMessage());
        }
    }

    private void restoreRepeaterTabs() {
        if (db == null) return;
        try {
            List<RepeaterTabEntry> tabs = db.getAllRepeaterTabs();
            if (tabs.isEmpty()) return;
            // Send to repeater off EDT to avoid potential blocking
            new Thread(() -> {
                int count = 0;
                for (RepeaterTabEntry tab : tabs) {
                    try {
                        HttpService service = HttpService.httpService(tab.getHost(), tab.getPort(), tab.isHttps());
                        api.repeater().sendToRepeater(httpRequest(service, tab.getRequest()), tab.getName());
                        count++;
                    } catch (Exception ex) {
                        logging.logToError("Failed to restore repeater tab '" + tab.getName() + "': " + ex.getMessage());
                    }
                }
                logging.logToOutput("Restored " + count + " repeater tab(s) from project.");
            }).start();
        } catch (Exception ex) {
            logging.logToError("Failed to restore repeater tabs: " + ex.getMessage());
        }
    }

    private int getSelectedModelRow() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) return -1;
        return table.convertRowIndexToModel(viewRow);
    }

    private void loadEntryDetails(int modelRow) {
        if (db == null) return;
        try {
            HistoryEntry full = db.getById(entries.get(modelRow).getId());
            if (full == null) return;

            String rawRequest = full.getRequestHeaders() != null ? full.getRequestHeaders() : "";
            if (full.getRequestBody() != null && full.getRequestBody().length > 0) {
                rawRequest += "\r\n" + new String(full.getRequestBody());
            }
            HttpService service = HttpService.httpService(full.getHost(), full.getPort(), full.isHttps());
            requestEditor.setRequest(httpRequest(service, rawRequest));

            String rawResponse = full.getResponseHeaders() != null ? full.getResponseHeaders() : "";
            if (full.getResponseBody() != null && full.getResponseBody().length > 0) {
                rawResponse += "\r\n" + new String(full.getResponseBody());
            }
            responseEditor.setResponse(httpResponse(rawResponse));

        } catch (Exception ex) {
            logging.logToError("Failed to load entry details: " + ex.getMessage());
        }
    }

    public void addEntry(HistoryEntry entry) {
        if (db == null) return;
        entries.add(entry);
        int row = entries.size() - 1;
        tableModel.fireTableRowsInserted(row, row);
    }

    public void reloadAll() {
        if (db == null) return;
        try {
            entries.clear();
            entries.addAll(db.getAll());
            tableModel.fireTableDataChanged();
        } catch (Exception ex) {
            logging.logToError("Failed to reload entries: " + ex.getMessage());
        }
    }

    private void performSearch() {
        if (db == null) return;
        String query = searchField.getText().trim();
        if (query.isEmpty()) {
            reloadAll();
            return;
        }
        try {
            entries.clear();
            entries.addAll(db.search(query));
            tableModel.fireTableDataChanged();
        } catch (Exception ex) {
            logging.logToError("Search failed: " + ex.getMessage());
        }
    }

    private void importFromBurpHistory() {
        new Thread(() -> {
            try {
                var proxyEntries = api.proxy().history();
                int count = 0;
                for (var proxyEntry : proxyEntries) {
                    var request = proxyEntry.finalRequest();
                    var response = proxyEntry.response();

                    HistoryEntry entry = new HistoryEntry();
                    entry.setTimestamp(System.currentTimeMillis());
                    entry.setToolSource("Proxy");
                    entry.setMethod(request.method());
                    entry.setUrl(request.url());
                    entry.setHost(request.httpService().host());
                    entry.setPort(request.httpService().port());
                    entry.setHttps(request.httpService().secure());

                    StringBuilder reqHeaders = new StringBuilder();
                    reqHeaders.append(request.method()).append(" ").append(request.path()).append(" ").append(request.httpVersion()).append("\r\n");
                    request.headers().forEach(h -> reqHeaders.append(h.name()).append(": ").append(h.value()).append("\r\n"));
                    entry.setRequestHeaders(reqHeaders.toString());
                    entry.setRequestBody(request.body().getBytes());

                    if (response != null) {
                        entry.setStatusCode(response.statusCode());
                        StringBuilder respHeaders = new StringBuilder();
                        respHeaders.append(response.httpVersion()).append(" ").append(response.statusCode()).append(" ").append(response.reasonPhrase()).append("\r\n");
                        response.headers().forEach(h -> respHeaders.append(h.name()).append(": ").append(h.value()).append("\r\n"));
                        entry.setResponseHeaders(respHeaders.toString());
                        entry.setResponseBody(response.body().getBytes());
                        entry.setMimeType(response.statedMimeType().description());
                        entry.setContentLength(response.body().length());
                    }

                    long id = db.insert(entry);
                    entry.setId(id);
                    count++;
                }

                int finalCount = count;
                SwingUtilities.invokeLater(() -> {
                    reloadAll();
                    JOptionPane.showMessageDialog(this, "Imported " + finalCount + " entries from Burp proxy history.");
                });
            } catch (Exception ex) {
                logging.logToError("Import failed: " + ex.getMessage());
                SwingUtilities.invokeLater(() ->
                    JOptionPane.showMessageDialog(this, "Import failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE));
            }
        }).start();
    }

    private class HistoryTableModel extends AbstractTableModel {
        private final String[] COLUMNS = {"#", "Time", "Method", "URL", "Status", "MIME", "Length", "Tool"};

        @Override
        public int getRowCount() { return entries.size(); }

        @Override
        public int getColumnCount() { return COLUMNS.length; }

        @Override
        public String getColumnName(int column) { return COLUMNS[column]; }

        @Override
        public Class<?> getColumnClass(int column) {
            return switch (column) {
                case 0, 4, 6 -> Integer.class;
                default -> String.class;
            };
        }

        @Override
        public Object getValueAt(int row, int column) {
            HistoryEntry e = entries.get(row);
            return switch (column) {
                case 0 -> (int) e.getId();
                case 1 -> new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(e.getTimestamp()));
                case 2 -> e.getMethod();
                case 3 -> e.getUrl();
                case 4 -> e.getStatusCode();
                case 5 -> e.getMimeType();
                case 6 -> e.getContentLength();
                case 7 -> e.getToolSource();
                default -> "";
            };
        }
    }
}
