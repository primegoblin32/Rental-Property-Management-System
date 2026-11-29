package com.rentals.app;

import com.rentals.app.db.Database;
import com.rentals.app.model.Session;
import com.rentals.app.service.AuthService;
import com.rentals.app.service.Passwords;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.scene.web.WebView;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/** Main JavaFX client. UI controls call services/database methods rather than owning persistence logic. */
public class MainApp extends Application {
    private Stage stage;
    private Session session;
    private BorderPane shell;
    private StackPane content;

    private int selectedPropertyId = -1;
    private String selectedPropertyName = "";
    private int activeRoomId = -1;
    private final String BG = "#171923", PANEL = "#222532", PURPLE = "#7047ff", GREEN = "#2dd4a7", RED = "#ff6685";

    public static void main(String[] args) {
        // Avoid device-specific GPU compositing artifacts in JavaFX WebView.
        if (System.getProperty("prism.order") == null) {
            System.setProperty("prism.order", "sw");
        }
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Database.initialize();
        showLogin();
    }

    private void showLogin() {
        Label brand = new Label("◆  RENTALSPACE");
        brand.setStyle("-fx-text-fill:white;-fx-font-size:18px;-fx-font-weight:bold;");
        Label title = new Label("Welcome back");
        title.setStyle("-fx-text-fill:white;-fx-font-size:28px;-fx-font-weight:bold;");
        Label sub = new Label("Sign in to manage your rental portfolio");
        sub.setStyle("-fx-text-fill:white;-fx-font-size:13px;");
        TextField user = new TextField();
        user.setPromptText("Username");
        PasswordField pass = new PasswordField();
        pass.setPromptText("Password");
        styleInput(user);
        styleInput(pass);
        Label error = new Label();
        error.setStyle("-fx-text-fill:#ff6685;");
        Button login = primary("Sign In");
        login.setMaxWidth(Double.MAX_VALUE);

        Runnable attempt = () -> {
            var result = new AuthService().login(user.getText().trim(), pass.getText());
            if (result.isPresent()) {
                session = result.get();
                showShell();
            } else {
                error.setText("Invalid username or password, or account is not active.");
            }
        };
        login.setOnAction(e -> attempt.run());
        pass.setOnAction(e -> attempt.run());
        VBox form = new VBox(
                13, brand, new Region(), title, sub, new Label("USERNAME"), user, new Label("PASSWORD"), pass, error, login
        );
        form.setMaxWidth(360);
        form.setAlignment(Pos.CENTER_LEFT);
        ((Region) form.getChildren().get(1)).setMinHeight(24);
        form.getChildren().stream()
                .filter(n -> n instanceof Label l && (l.getText().equals("USERNAME") || l.getText().equals("PASSWORD")))
                .forEach(n -> ((Label) n).setStyle("-fx-text-fill:white;-fx-font-size:10px;-fx-font-weight:bold;"));
        StackPane root = new StackPane(form);
        root.setStyle("-fx-background-color:linear-gradient(to bottom right,#783c58,#242435 65%,#151721);");
        root.setPadding(new Insets(40));
        Scene scene = new Scene(root, 1050, 680);
        stage.setTitle("RentalSpace | Sign in");
        stage.setMinWidth(850);
        stage.setMinHeight(600);
        stage.setScene(scene);
        stage.show();
    }

    private void showShell() {
        shell = new BorderPane();
        shell.setStyle("-fx-background-color:" + BG + ";");
        shell.setLeft(sidebar());
        shell.setTop(topbar());
        content = new StackPane();
        content.setPadding(new Insets(26, 30, 28, 30));
        shell.setCenter(content);
        stage.setTitle("RentalSpace | Property Management");
        stage.setScene(new Scene(shell, 1440, 900));
        stage.setMinWidth(1100);
        stage.setMinHeight(720);
        showDashboard();
    }
    private VBox sidebar() {
        VBox side = new VBox(9);
        side.setPadding(new Insets(24, 15, 18, 15));
        side.setPrefWidth(238);
        side.setStyle("-fx-background-color:#1d202b;-fx-border-color:transparent #343746 transparent transparent;");
        Label logo = new Label("◆  RENTALSPACE");
        logo.setStyle("-fx-text-fill:white;-fx-font-size:16px;-fx-font-weight:bold;");
        Label caption = new Label("PROPERTY OPERATIONS");
        caption.setStyle("-fx-text-fill:white;-fx-font-size:9px;-fx-font-weight:bold;");
        side.getChildren().addAll(logo, caption, new Region());
        List<String> allowed = List.of(
                "Overview",
                "Properties",
                "Tenants",
                "Activity Logs",
                "My Profile"
        );
        for (String item : allowed) {
            Button b = new Button(item);
            Label glyph = new Label(item.equals("Overview") ? "⌂" : iconFor(item));
            glyph.setStyle("-fx-font-size:24px;-fx-text-fill:#b9bbca;");
            glyph.setMinWidth(28);
            b.setGraphic(glyph);
            b.setGraphicTextGap(10);
            b.setAlignment(Pos.CENTER_LEFT);
            b.setMaxWidth(Double.MAX_VALUE);
            b.setPrefHeight(54);
            b.setStyle(navStyle(false));
            b.setOnAction(e -> navigate(item));
            side.getChildren().add(b);
        }
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Label account = new Label(session.fullName() + "\n" + session.role());
        account.setStyle("-fx-text-fill:white;-fx-font-size:11px;");
        Button logout = new Button("⇥   Sign out");
        logout.setMaxWidth(Double.MAX_VALUE);
        logout.setStyle(navStyle(false));
        logout.setOnAction(e -> {
            Database.log(session.username(), "LOGOUT", "Signed out");
            session = null;
            showLogin();
        });
        side.getChildren().addAll(spacer, new Separator(), account, logout);
        return side;
    }

    private String iconFor(String s) {
        return switch (s) {
            case "Properties" -> "▦";
            case "Tenants" -> "♙";
            case "Activity Logs" -> "◷";
            default -> "◉";
        };
    }

    private String navStyle(boolean active) {
        return "-fx-background-color:" + (active ? "#6444df" : "transparent")
                + ";-fx-text-fill:" + (active ? "white" : "#b9bbca")
                + ";-fx-font-size:12px;-fx-background-radius:8;-fx-padding:10 12 10 12;-fx-cursor:hand;";
    }

    private HBox topbar() {
        Label title = new Label("PROPERTY MANAGEMENT WORKSPACE");
        title.setStyle("-fx-text-fill:white;-fx-font-size:10px;-fx-font-weight:bold;");
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        Label user = new Label("●  " + session.fullName() + "   ▾");
        user.setStyle("-fx-text-fill:white;-fx-font-size:12px;");
        HBox bar = new HBox(title, r, user);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(19, 30, 17, 30));
        bar.setStyle("-fx-background-color:#1b1e29;-fx-border-color:transparent transparent #343746 transparent;");
        return bar;
    }

    private void navigate(String item) {
        activeRoomId = -1;
        switch (item) {
            case "Overview" -> showDashboard();
            case "My Profile" -> showProfile();
            case "Properties" -> showModule(properties());
            case "Tenants" -> showModule(tenants());
            case "Activity Logs" -> showModule(logs());
        }
    }

    private void setContent(Node n) {
        content.getChildren().setAll(n);
    }

    private Label pageTitle(String t, String s) {
        Label a = new Label(t);
        a.setStyle("-fx-text-fill:white;-fx-font-size:25px;-fx-font-weight:bold;");
        Label b = new Label(s);
        b.setStyle("-fx-text-fill:white;-fx-font-size:12px;");
        return a;
    }

    private VBox pageHeader(String title, String subtitle, Node actions) {
        VBox v = new VBox(5, pageTitle(title, subtitle));
        if (actions != null) {
            HBox row = new HBox(actions);
            row.setAlignment(Pos.CENTER_RIGHT);
            v.getChildren().add(row);
        }
        return v;
    }

    private VBox metricCard(String label, String value, String note, String color) {
        Label a = new Label(label);
        a.setStyle("-fx-text-fill:white;-fx-font-size:12px;");
        Label b = new Label(value);
        b.setStyle("-fx-text-fill:white;-fx-font-size:26px;-fx-font-weight:bold;");
        Label c = new Label(note);
        c.setStyle("-fx-text-fill:" + color + ";-fx-font-size:10px;");
        VBox v = new VBox(9, a, b, c);
        v.setPadding(new Insets(18));
        v.setStyle("-fx-background-color:" + PANEL + ";-fx-background-radius:12;-fx-border-color:#343746;-fx-border-radius:12;");
        return v;
    }

    private void showDashboard() {
        int propertyCount = (int) scalar(
                "SELECT COUNT(*) FROM properties WHERE owner_id = ?",
                session.id()
        );

        int roomCount = (int) scalar(
                """
                SELECT COUNT(*)
                FROM rooms r
                JOIN properties p ON p.id = r.property_id
                WHERE p.owner_id = ?
                """,
                session.id()
        );

        int occupiedRooms = (int) scalar(
                """
                SELECT COUNT(*)
                FROM rooms r
                JOIN properties p ON p.id = r.property_id
                WHERE p.owner_id = ? AND r.status = 'Occupied'
                """,
                session.id()
        );

        int vacantRooms = (int) scalar(
                """
                SELECT COUNT(*)
                FROM rooms r
                JOIN properties p ON p.id = r.property_id
                WHERE p.owner_id = ? AND r.status = 'Available'
                """,
                session.id()
        );

        int activeTenants = (int) scalar(
                """
                SELECT COUNT(DISTINCT t.id)
                FROM tenants t
                JOIN leases l ON l.tenant_id = t.id
                JOIN rooms r ON r.id = l.room_id
                JOIN properties p ON p.id = r.property_id
                WHERE p.owner_id = ? AND l.status = 'Active'
                """,
                session.id()
        );

        double monthlyIncome = scalar(
                """
                SELECT COALESCE(SUM(pay.amount), 0)
                FROM payments pay
                JOIN bills b ON b.id = pay.bill_id
                JOIN leases l ON l.id = b.lease_id
                JOIN rooms r ON r.id = l.room_id
                JOIN properties p ON p.id = r.property_id
                WHERE strftime('%Y-%m', pay.payment_date) = ?
                  AND p.owner_id = ?
                """,
                YearMonth.now().toString(),
                session.id()
        );

        HBox metrics = new HBox(
                14,
                metricCard(
                        "MY PROPERTIES",
                        String.valueOf(propertyCount),
                        "Properties in your portfolio",
                        PURPLE
                ),
                metricCard(
                        "ROOMS",
                        occupiedRooms + " / " + roomCount,
                        vacantRooms + " available",
                        GREEN
                ),
                metricCard(
                        "LINKED TENANTS",
                        String.valueOf(activeTenants),
                        "Tenants with active leases",
                        PURPLE
                ),
                metricCard(
                        "MONTHLY COLLECTION",
                        "₱" + money(monthlyIncome),
                        "Payments recorded this month",
                        GREEN
                )
        );

        for (Node node : metrics.getChildren()) {
            HBox.setHgrow(node, Priority.ALWAYS);
        }

        VBox mapCard = new VBox(10);
        mapCard.setPadding(new Insets(17));
        mapCard.setStyle(cardStyle());

        Label mapTitle = new Label("Property locations");
        mapTitle.setStyle(labelTitle());

        WebView map = new WebView();
        map.setPrefHeight(390);
        map.setMinHeight(300);
        map.getEngine().loadContent(mapHtml(propertyMarkers()));

        mapCard.getChildren().addAll(mapTitle, map);

        VBox root = new VBox(
                18,
                pageHeader(
                        "Overview dashboard",
                        "Your rental portfolio at a glance",
                        null
                ),
                metrics,
                mapCard
        );

        setContent(root);
    }

    private String propertyMarkers() {
        List<Map<String, Object>> properties = Database.query(
                """
                SELECT name, address, latitude, longitude
                FROM properties
                WHERE owner_id = ?
                  AND latitude IS NOT NULL
                  AND longitude IS NOT NULL
                """,
                session.id()
        );

        StringBuilder markers = new StringBuilder("[");

        for (Map<String, Object> property : properties) {
            if (markers.length() > 1) {
                markers.append(',');
            }

            markers.append("{name:'")
                    .append(js(Objects.toString(property.get("name"), "Property")))
                    .append("',address:'")
                    .append(js(Objects.toString(property.get("address"), "")))
                    .append("',lat:")
                    .append(property.get("latitude"))
                    .append(",lng:")
                    .append(property.get("longitude"))
                    .append('}');
        }

        return markers.append(']').toString();
    }

    private String js(String s) {
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("<", "\\u003c")
                .replace("\r", " ")
                .replace("\n", " ");
    }

    private String mapHtml(String markers) {
        return """
            <!doctype html>
            <html>
            <head>
              <meta charset='utf-8'>
              <meta name='viewport' content='width=device-width, initial-scale=1'>
              <link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/>
              <script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>
              <style>
                html, body, #map { height: 100%; margin: 0; background: #e5e3df; }
                .leaflet-popup-content-wrapper { border-radius: 8px; }
              </style>
            </head>
            <body>
              <div id='map'></div>
              <script>
                L.Browser.any3d = false;
                L.Browser.webkit3d = false;
                const map = L.map('map', { zoomAnimation: false, fadeAnimation: false, markerZoomAnimation: false })
                    .setView([10.3157, 123.8854], 13);
                L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                  maxZoom: 19,
                  updateWhenZooming: false,
                  keepBuffer: 4,
                  attribution: '© OpenStreetMap'
                }).addTo(map);
                const points = MARKERS;
                const esc = s => String(s).replace(/[&<>\"']/g, c => ({
                  '&': '&amp;',
                  '<': '&lt;',
                  '>': '&gt;',
                  '\"': '&quot;',
                  "'": '&#39;'
                }[c]));
                points.forEach(p => {
                  L.marker([p.lat, p.lng]).addTo(map).bindPopup('<b>' + esc(p.name) + '</b><br>' + esc(p.address));
                });
                const fitPins = () => {
                  map.invalidateSize({ pan: false });
                  if (points.length === 1) {
                    map.setView([points[0].lat, points[0].lng], 15, { animate: false });
                  } else if (points.length > 1) {
                    map.fitBounds(L.latLngBounds(points.map(p => [p.lat, p.lng])), {
                      padding: [35, 35],
                      maxZoom: 16,
                      animate: false
                    });
                  }
                };
                fitPins();
                let initialFit = true;
                window.addEventListener('resize', () => {
                  if (initialFit) {
                    fitPins();
                  }
                });
                setTimeout(() => {
                  fitPins();
                  initialFit = false;
                }, 350);

                const repaintMap = () => {
                  map.invalidateSize({ pan: false });
                  map.panBy([1, 0], { animate: false });
                  map.panBy([-1, 0], { animate: false });
                };
                map.on('zoomend', () => {
                  setTimeout(repaintMap, 80);
                  setTimeout(repaintMap, 300);
                });
                window.addEventListener('resize', () => map.invalidateSize({ pan: false }));
                setTimeout(() => map.invalidateSize({ pan: false }), 150);
              </script>
            </body>
            </html>
            """.replace("MARKERS", markers);
    }

    private String cardStyle() {
        return "-fx-background-color:" + PANEL + ";-fx-background-radius:12;-fx-border-color:#343746;-fx-border-radius:12;";
    }

    private String labelTitle() {
        return "-fx-text-fill:white;-fx-font-size:14px;-fx-font-weight:bold;";
    }

    private double scalar(String sql, Object... args) {
        var r = Database.query(sql, args);
        return r.isEmpty() ? 0 : num(r.get(0).values().iterator().next());
    }

    private double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0;
    }

    private String money(double n) {
        return String.format(Locale.US, "%,.2f", n);
    }

    private record Field(String label, String key, String type) {}

    private record Module(String title, String table, String select, List<Field> fields) {}

    private Module properties() {
        return new Module(
                "Properties",
                "properties",
                """
                SELECT p.id, p.owner_id, p.name, p.address, p.description,
                       p.latitude, p.longitude, p.status, u.full_name AS owner
                FROM properties p
                LEFT JOIN users u ON u.id = p.owner_id
                ORDER BY p.id
                """,
                List.of(
                        f("Property name", "name"),
                        f("Address", "address"),
                        f("Description", "description"),
                        f("Status", "status")
                )
        );
    }

    private Module tenants() {
        return new Module(
                "Tenants",
                "tenants",
                """
                SELECT t.id, t.full_name, t.phone, t.email, t.address,
                       t.document_ref, t.status, t.notes,
                       p.name AS property, r.room_number
                FROM tenants t
                LEFT JOIN leases l ON l.id = (
                    SELECT MAX(lx.id)
                    FROM leases lx
                    WHERE lx.tenant_id = t.id AND lx.status = 'Active'
                )
                LEFT JOIN rooms r ON r.id = l.room_id
                LEFT JOIN properties p ON p.id = r.property_id
                ORDER BY t.id DESC
                """,
                List.of(
                        f("Full name", "full_name"),
                        f("Phone", "phone"),
                        f("Email", "email"),
                        f("Address", "address"),
                        f("Document reference", "document_ref"),
                        f("Status", "status"),
                        f("Notes", "notes")
                )
        );
    }

    private Module bills() {
        return new Module(
                "Billing & Invoices",
                "bills",
                """
                SELECT b.id, b.lease_id, t.full_name AS tenant,
                       r.room_number AS room, b.billing_month, b.issue_date,
                       b.due_date, b.rent, b.utilities, b.other_charges,
                       b.manual_other_charges, b.total, b.amount_paid, b.status
                FROM bills b
                JOIN leases l ON l.id = b.lease_id
                JOIN tenants t ON t.id = l.tenant_id
                JOIN rooms r ON r.id = l.room_id
                JOIN properties p ON p.id = r.property_id
                ORDER BY b.id DESC
                """,
                List.of(
                        f("Lease ID", "lease_id"),
                        f("Billing month (YYYY-MM)", "billing_month"),
                        f("Issue date", "issue_date"),
                        f("Due date", "due_date"),
                        f("Rent", "rent", "number"),
                        f("Utilities", "utilities", "number"),
                        f("Other charges", "other_charges", "number"),
                        f("Total", "total", "number"),
                        f("Amount paid", "amount_paid", "number"),
                        f("Status", "status"),
                        f("Notes", "notes")
                )
        );
    }

    private Module payments() {
        return new Module(
                "Payments",
                "payments",
                """
                SELECT p.id, p.bill_id, t.full_name AS tenant, b.billing_month,
                       p.payment_date, p.amount, p.method, p.reference, p.received_by
                FROM payments p
                JOIN bills b ON b.id = p.bill_id
                JOIN leases l ON l.id = b.lease_id
                JOIN tenants t ON t.id = l.tenant_id
                JOIN rooms r ON r.id = l.room_id
                JOIN properties prop ON prop.id = r.property_id
                ORDER BY p.id DESC
                """,
                List.of(
                        f("Bill ID", "bill_id"),
                        f("Payment date", "payment_date"),
                        f("Amount", "amount", "number"),
                        f("Method", "method"),
                        f("Reference", "reference"),
                        f("Received by", "received_by")
                )
        );
    }

    private Module utilities() {
        return new Module(
                "Utilities",
                "utilities",
                """
                SELECT u.id, u.room_id, r.room_number, u.utility_type,
                       u.billing_month, u.previous_reading, u.current_reading,
                       u.rate_per_unit, u.amount, u.status
                FROM utilities u
                JOIN rooms r ON r.id = u.room_id
                JOIN properties p ON p.id = r.property_id
                ORDER BY u.id DESC
                """,
                List.of(
                        f("Room ID", "room_id"),
                        f("Utility type", "utility_type"),
                        f("Billing month", "billing_month"),
                        f("Previous reading", "previous_reading", "number"),
                        f("Current reading", "current_reading", "number"),
                        f("Rate per unit", "rate_per_unit", "number"),
                        f("Amount", "amount", "number"),
                        f("Status", "status")
                )
        );
    }

    private Module maintenance() {
        return new Module(
                "Maintenance",
                "maintenance",
                """
                SELECT m.id, m.property_id, p.name AS property, m.room_id,
                       m.title, m.description, m.priority, m.status,
                       m.resolved_date, m.assigned_to, m.cost
                FROM maintenance m
                JOIN properties p ON p.id = m.property_id
                ORDER BY m.id DESC
                """,
                List.of(
                        f("Property ID", "property_id"),
                        f("Room ID (optional)", "room_id"),
                        f("Title", "title"),
                        f("Description", "description"),
                        f("Priority", "priority"),
                        f("Status", "status"),
                        f("Resolved Date", "resolved_date"),
                        f("Assigned to", "assigned_to"),
                        f("Cost", "cost", "number")
                )
        );
    }

    private Module logs() {
        return new Module(
                "Activity Logs",
                "activity_logs",
                """
                SELECT id, username, action, details, created_at
                FROM activity_logs
                WHERE username = '%s'
                ORDER BY id DESC
                """.formatted(session.username().replace("'", "''")),
                List.of()
        );
    }

    private Field f(String label, String key) {
        return new Field(label, key, "text");
    }

    private Field f(String label, String key, String type) {
        return new Field(label, key, type);
    }

    private void showModule(Module module) {
        if (module.table.equals("properties")) {
            showProperties();
            return;
        }

        if (module.table.equals("bills") && activeRoomId > 0) {
            syncMaintenance(activeRoomId);
        }

        TableView<Map<String, Object>> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("No records yet. Add a record to get started."));
        table.setStyle(
                "-fx-background-color:" + PANEL
                        + ";-fx-control-inner-background:" + PANEL
                        + ";-fx-text-fill:white;-fx-border-color:#343746;"
        );

        List<Map<String, Object>> rows = Database.query(
                activeRoomId > 0
                        ? roomScopedSelect(module, activeRoomId)
                        : scopedSelect(module)
        );

        Set<String> columns = new LinkedHashSet<>();
        if (!rows.isEmpty()) {
            columns.addAll(rows.get(0).keySet());
        }

        switch (module.table) {
            case "bills" -> columns.removeAll(
                    List.of("id", "lease_id", "room", "manual_other_charges")
            );
            case "payments" -> columns.removeAll(List.of("id", "bill_id"));
            case "utilities" -> columns.removeAll(
                    List.of("id", "room_id", "room_number", "status")
            );
            case "maintenance" -> columns.removeAll(
                    List.of("id", "property_id", "property", "room_id")
            );
            case "tenants" -> columns.removeAll(
                    List.of("id", "address", "status", "document_ref")
            );
            case "activity_logs" -> columns.remove("id");
            default -> {
            }
        }

        for (String key : columns) {
            TableColumn<Map<String, Object>, String> column =
                    new TableColumn<>(pretty(key));

            column.setCellValueFactory(cell ->
                    new javafx.beans.property.SimpleStringProperty(
                            Objects.toString(cell.getValue().get(key), "")
                    )
            );
            column.setMinWidth(90);
            table.getColumns().add(column);
        }

        table.setItems(FXCollections.observableArrayList(rows));

        Button refresh = secondary("↻  Refresh");
        refresh.setOnAction(event -> {
            try {
                refreshCalculations();
                showModule(module);
            } catch (Exception exception) {
                alert("Refresh failed", rootMessage(exception));
            }
        });

        HBox actions = new HBox(8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.getChildren().add(refresh);

        if (!module.table.equals("activity_logs") && !module.table.equals("tenants")) {
            Button add = primary("＋  Add Record");
            add.setOnAction(event -> editDialog(module, null));
            actions.getChildren().add(add);
        }

        if (module.table.equals("bills")) {
            Button payment = secondary("Record Payment");
            payment.setOnAction(event -> recordPayment());
            actions.getChildren().add(0, payment);
        }

        if (!module.table.equals("activity_logs")) {
            Button edit = secondary("Edit Selected");
            edit.setOnAction(event -> {
                Map<String, Object> selected = table.getSelectionModel().getSelectedItem();
                if (selected == null) {
                    alert("Select a record", "Choose a row to edit.");
                    return;
                }
                editDialog(module, selected);
            });

            Button delete = danger("Delete Selected");
            delete.setOnAction(event -> {
                Map<String, Object> selected = table.getSelectionModel().getSelectedItem();
                if (selected == null) {
                    alert("Select a record", "Choose a row to delete.");
                    return;
                }

                if (!confirm("Delete record", "This action cannot be undone. Continue?")) {
                    return;
                }

                Database.update(
                        "DELETE FROM " + module.table + " WHERE id = ?",
                        selected.get("id")
                );

                switch (module.table) {
                    case "utilities" -> {
                        syncUtilities(activeRoomId);
                        syncPayments(activeRoomId);
                    }
                    case "payments" -> syncPayments(activeRoomId);
                    case "maintenance" -> syncMaintenance(activeRoomId);
                    default -> {
                    }
                }

                Database.log(
                        session.username(),
                        "DELETE",
                        module.title + " #" + selected.get("id")
                );
                showModule(module);
            });

            actions.getChildren().addAll(edit, delete);
        }

        if (activeRoomId > 0) {
            Button backToRoom = secondary("← Back To Room");
            backToRoom.setOnAction(event -> openRoom(activeRoomId));
            actions.getChildren().add(0, backToRoom);
        }

        String title = activeRoomId > 0
                ? module.title + " of room " + roomNumber()
                : module.title;
        String subtitle = activeRoomId > 0
                ? roomSubtitle()
                : moduleSubtitle(module);

        VBox root = new VBox(
                17,
                pageHeader(title, subtitle, null),
                actions,
                table
        );

        VBox.setVgrow(table, Priority.ALWAYS);
        setContent(root);
    }

    private String scopedSelect(Module module) {
        return module.select;
    }

    private String moduleSubtitle(Module module) {
        return switch (module.table) {
            case "properties" -> "Register and monitor multiple rental properties.";
            case "tenants" -> "Maintain tenant profiles, contact details, documents, and status.";
            case "bills" -> "Generate invoices, manage charges, and monitor balances.";
            case "payments" -> "Review payment transactions and references.";
            case "utilities" -> "Record meter readings and calculate utility charges.";
            case "maintenance" -> "Track maintenance requests, priority, progress, and costs.";
            default -> "Review recorded system activities.";
        };
    }

    private String pretty(String s) {
        String out = s.replace('_', ' ');
        return out.substring(0, 1).toUpperCase() + out.substring(1);
    }

    private void propertyDialog(Map<String, Object> existing) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle(existing == null ? "Add property" : "Edit property");
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        TextField name = new TextField(existing == null ? "" : Objects.toString(existing.get("name"), ""));
        TextField address = new TextField(existing == null ? "" : Objects.toString(existing.get("address"), ""));
        TextField description = new TextField(existing == null ? "" : Objects.toString(existing.get("description"), ""));
        double[] selectedCoordinates = {
                existing == null || existing.get("latitude") == null ? 10.3157 : num(existing.get("latitude")),
                existing == null || existing.get("longitude") == null ? 123.8854 : num(existing.get("longitude"))
        };
        boolean[] hasSelectedCoordinates = {
                existing != null && existing.get("latitude") != null && existing.get("longitude") != null
        };
        int currentRoomCount = existing == null ? 1 : (int) scalar("SELECT COUNT(*) FROM rooms WHERE property_id=?", existing.get("id"));
        TextField roomCount = new TextField(String.valueOf(currentRoomCount));
        styleInput(roomCount);
        roomCount.setPromptText("Number of rooms");
        if (existing != null) {
            roomCount.setDisable(true);
        }
        for (TextField t : List.of(name, address, description)) {
            styleInput(t);
        }
        ComboBox<String> status = new ComboBox<>(FXCollections.observableArrayList("Active", "Inactive", "Maintenance"));
        status.setValue(existing == null ? "Active" : Objects.toString(existing.get("status"), "Active"));
        Button pin = secondary("Pick On Map");
        pin.setOnAction(e -> {
            double[] point = mapPicker(selectedCoordinates[0], selectedCoordinates[1]);
            if (point != null) {
                selectedCoordinates[0] = point[0];
                selectedCoordinates[1] = point[1];
                hasSelectedCoordinates[0] = true;
            }
        });
        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(9);
        g.setPadding(new Insets(18));
        int r = 0;
        g.add(new Label("Property name"), 0, r);
        g.add(name, 1, r++);
        g.add(new Label("Address"), 0, r);
        g.add(address, 1, r++);
        g.add(new Label("Description"), 0, r);
        g.add(description, 1, r++);
        g.add(new Label("Number of rooms"), 0, r);
        g.add(roomCount, 1, r++);
        g.add(pin, 1, r++);
        g.add(new Label("Status"), 0, r);
        g.add(status, 1, r++);
        d.getDialogPane().setContent(g);
        stylePopup(d);
        var result = d.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK) {
            return;
        }
        try {
            if (name.getText().isBlank()) {
                throw new IllegalArgumentException("Property name is required.");
            }
            int requestedRooms;
            try {
                requestedRooms = Integer.parseInt(roomCount.getText().trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Enter a whole number for the room count.");
            }
            if (existing == null && (requestedRooms < 1 || requestedRooms > 500)) {
                throw new IllegalArgumentException("A property must have between 1 and 500 rooms.");
            }
            Double latitude = hasSelectedCoordinates[0]
                    ? selectedCoordinates[0]
                    : (existing != null && existing.get("latitude") != null ? num(existing.get("latitude")) : null);
            Double longitude = hasSelectedCoordinates[0]
                    ? selectedCoordinates[1]
                    : (existing != null && existing.get("longitude") != null ? num(existing.get("longitude")) : null);
            if (latitude != null && (!Double.isFinite(latitude) || !Double.isFinite(longitude) || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)) {
                throw new IllegalArgumentException("The selected map location is invalid. Please pick a location again.");
            }
            long ownerId = session.id();
            if (existing == null) {
                long newPropertyId = Database.insert(
                        "INSERT INTO properties(owner_id,name,address,description,latitude,longitude,status) VALUES(?,?,?,?,?,?,?)",
                        ownerId, name.getText().trim(), address.getText().trim(), description.getText().trim(), latitude, longitude, status.getValue()
                );
                for (int roomNumber = 1; roomNumber <= requestedRooms; roomNumber++) {
                    String label = String.valueOf(roomNumber);
                    Database.insert(
                            "INSERT INTO rooms(property_id,room_number,rate,description,status) VALUES(?,?,0,?,'Vacant')",
                            newPropertyId, label, ""
                    );
                }
            } else {
                int changed = Database.update(
                        "UPDATE properties SET owner_id=?,name=?,address=?,description=?,latitude=?,longitude=?,status=? WHERE id=? AND owner_id=?",
                        ownerId, name.getText().trim(), address.getText().trim(), description.getText().trim(), latitude, longitude, status.getValue(), existing.get("id"), session.id()
                );
                if (changed == 0) {
                    throw new IllegalStateException("The property could not be found or is no longer accessible.");
                }
            }
            Database.log(session.username(), existing == null ? "PROPERTY_CREATED" : "PROPERTY_UPDATED", name.getText());
            if (existing != null && selectedPropertyId == (int) num(existing.get("id"))) {
                openProperty(selectedPropertyId);
            } else {
                showModule(properties());
            }
        } catch (Exception ex) {
            alert("Could not save property", rootMessage(ex));
        }
    }

    private double[] mapPicker(double latitude, double longitude) {
        Dialog<double[]> d = new Dialog<>();
        d.setTitle("Choose property location");
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        WebView view = new WebView();
        view.setPrefSize(760, 500);
        Button ok = (Button) d.getDialogPane().lookupButton(ButtonType.OK);
        ok.setDisable(true);
        String html = """
            <!doctype html>
            <html>
            <head>
              <meta charset='utf-8'>
              <meta name='viewport' content='width=device-width, initial-scale=1'>
              <link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'>
              <script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>
              <style>
                html, body, #map { height: 100%; margin: 0; background: #e5e3df; }
              </style>
            </head>
            <body>
              <div id='map'></div>
              <script>
                const initial = [LAT, LNG];
                L.Browser.any3d = false;
                L.Browser.webkit3d = false;
                const map = L.map('map', { zoomAnimation: false, fadeAnimation: false, markerZoomAnimation: false })
                    .setView(initial, 13);
                L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                  maxZoom: 19,
                  updateWhenZooming: false,
                  keepBuffer: 4,
                  attribution: '© OpenStreetMap'
                }).addTo(map);
                let selectedPoint = initial;
                const marker = L.marker(initial).addTo(map);
                map.on('click', e => {
                  selectedPoint = [e.latlng.lat, e.latlng.lng];
                  marker.setLatLng(e.latlng);
                });
                window.getSelectedPoint = () => selectedPoint;
                window.mapReady = true;

                const repaintMap = () => {
                  map.invalidateSize({ pan: false });
                  map.panBy([1, 0], { animate: false });
                  map.panBy([-1, 0], { animate: false });
                };
                map.on('zoomend', () => {
                  setTimeout(repaintMap, 80);
                  setTimeout(repaintMap, 300);
                });
                window.addEventListener('resize', () => map.invalidateSize({ pan: false }));
                setTimeout(() => map.invalidateSize({ pan: false }), 150);
              </script>
            </body>
            </html>
            """.replace("LAT", String.format(Locale.US, "%.7f", latitude))
                .replace("LNG", String.format(Locale.US, "%.7f", longitude));
        view.getEngine().getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == javafx.concurrent.Worker.State.SUCCEEDED) {
                try {
                    Object ready = view.getEngine().executeScript("window.mapReady === true");
                    ok.setDisable(!Boolean.TRUE.equals(ready));
                } catch (Exception ignored) {
                    ok.setDisable(true);
                }
            } else if (newState == javafx.concurrent.Worker.State.FAILED) {
                ok.setDisable(true);
            }
        });
        view.getEngine().loadContent(html);
        d.getDialogPane().setContent(view);
        stylePopup(d);
        d.setResultConverter(bt -> {
            if (bt != ButtonType.OK) {
                return null;
            }
            try {
                Object result = view.getEngine().executeScript("JSON.stringify(window.getSelectedPoint())");
                if (result == null) {
                    return null;
                }
                String[] xy = result.toString().replace("[", "").replace("]", "").split(",");
                if (xy.length != 2) {
                    return null;
                }
                double lat = Double.parseDouble(xy[0].trim()), lng = Double.parseDouble(xy[1].trim());
                if (!Double.isFinite(lat) || !Double.isFinite(lng) || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
                    return null;
                }
                return new double[]{lat, lng};
            } catch (Exception ex) {
                return null;
            }
        });
        return d.showAndWait().orElse(null);
    }

    private void showProperties() {
        selectedPropertyId = -1;
        selectedPropertyName = "";
        activeRoomId = -1;

        List<Map<String, Object>> properties = Database.query(
                scopedSelect(properties())
        );

        FlowPane cards = new FlowPane(14, 14);
        cards.setPrefWrapLength(1000);

        for (Map<String, Object> property : properties) {
            String name = Objects.toString(property.get("name"), "Property");

            Button card = new Button();
            card.setGraphic(null);
            card.setText("");

            VBox body = new VBox(9);
            body.setPadding(new Insets(16));
            body.setPrefWidth(285);
            body.setMinHeight(150);
            body.setStyle(cardStyle() + "-fx-cursor:hand;");

            Label title = new Label(name);
            title.setStyle(
                    "-fx-text-fill:white;"
                            + "-fx-font-size:16px;"
                            + "-fx-font-weight:bold;"
            );

            Label address = new Label(
                    Objects.toString(property.get("address"), "No address")
            );
            address.setWrapText(true);
            address.setStyle("-fx-text-fill:white;-fx-font-size:11px;");

            Label description = new Label(
                    Objects.toString(property.get("description"), "No description")
            );
            description.setWrapText(true);
            description.setStyle("-fx-text-fill:white;-fx-font-size:11px;");

            Label status = new Label(statusText(property));
            status.setStyle(
                    "-fx-text-fill:"
                            + (statusText(property).equalsIgnoreCase("Active") ? GREEN : RED)
                            + ";-fx-font-weight:bold;-fx-font-size:11px;"
            );

            body.getChildren().addAll(title, address, description, status);
            body.setStyle("-fx-cursor:hand;");

            card.setGraphic(body);
            card.setMaxWidth(Double.MAX_VALUE);
            card.setStyle(
                    "-fx-background-color:transparent;"
                            + "-fx-padding:0;"
                            + "-fx-cursor:hand;"
            );
            card.setOnAction(event ->
                    openProperty((int) num(property.get("id")))
            );

            Button edit = propertyIcon(false);
            edit.setOnAction(event -> propertyDialog(property));

            Button delete = propertyIcon(true);
            delete.setOnAction(event -> deleteProperty(property));

            HBox tools = new HBox(4, edit, delete);
            tools.setAlignment(Pos.CENTER_RIGHT);
            tools.setPadding(new Insets(0, 12, 10, 12));

            VBox tile = new VBox(0, card, tools);
            tile.setStyle(cardStyle());
            tile.setPrefWidth(285);

            cards.getChildren().add(tile);
        }

        Button addProperty = primary("＋ Add Property");
        addProperty.setOnAction(event -> propertyDialog(null));

        VBox root = new VBox(
                17,
                pageHeader(
                        "Properties",
                        "Select a property to manage its rooms and operations.",
                        null
                ),
                new HBox(addProperty),
                cards
        );

        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        scroll.setStyle(
                "-fx-background:transparent;-fx-background-color:transparent;"
        );
        setContent(scroll);
    }

    private Button propertyIcon(boolean trash) {
        Button button = trash ? danger("") : secondary("");
        javafx.scene.shape.SVGPath icon = new javafx.scene.shape.SVGPath();
        icon.setContent(
                trash
                        ? "M3 6 H21 M8 6 V3 H16 V6 M5 6 L6 21 H18 L19 6 M10 10 V17 M14 10 V17"
                        : "M4 16 L16 4 L20 8 L8 20 L3 21 Z M13 7 L17 11"
        );
        icon.setFill(Color.TRANSPARENT);
        icon.setStroke(Color.web(trash ? "#ff9db1" : "#ffffff"));
        icon.setStrokeWidth(1.8);
        icon.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        icon.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        icon.getTransforms().add(new javafx.scene.transform.Scale(0.5, 0.5));
        button.setStyle(button.getStyle().replace("-fx-padding:9 13;", "-fx-padding:4.5 6.5;"));
        button.setGraphic(new javafx.scene.Group(icon));
        String label = trash ? "Delete property" : "Edit property";
        button.setAccessibleText(label);
        button.setTooltip(new Tooltip(label));
        return button;
    }

    private void deleteProperty(Map<String, Object> property) {
        int id = (int) num(property.get("id"));
        String name = Objects.toString(property.get("name"), "Property");
        if (!confirm("Delete property", "Delete " + name + " and its rooms, leases, invoices, payments, utilities and maintenance records? Tenant profiles will be retained. This cannot be undone.")) {
            return;
        }
        try {
            Database.deleteProperty(id, session.id());
            Database.log(session.username(), "PROPERTY_DELETED", name);
            showProperties();
        } catch (Exception ex) {
            alert("Could not delete property", rootMessage(ex));
        }
    }

    private String statusText(Map<String, Object> row) {
        return Objects.toString(row.get("status"), "Active");
    }

    private void openProperty(int propertyId) {
        activeRoomId = -1;

        List<Map<String, Object>> properties = Database.query(
                "SELECT * FROM properties WHERE id = ? AND owner_id = ?",
                propertyId,
                session.id()
        );

        if (properties.isEmpty()) {
            alert(
                    "Property unavailable",
                    "You do not have access to this property."
            );
            return;
        }

        Map<String, Object> property = properties.get(0);
        selectedPropertyId = propertyId;
        selectedPropertyName = Objects.toString(property.get("name"), "Property");

        List<Map<String, Object>> rooms = Database.query(
                """
                SELECT r.id, r.room_number,
                       CASE
                           WHEN EXISTS (
                               SELECT 1
                               FROM leases l
                               WHERE l.room_id = r.id AND l.status = 'Active'
                           ) THEN 'Occupied'
                           ELSE 'Vacant'
                       END AS status,
                       COALESCE(
                           (
                               SELECT t.full_name
                               FROM leases l
                               JOIN tenants t ON t.id = l.tenant_id
                               WHERE l.room_id = r.id AND l.status = 'Active'
                               ORDER BY l.id DESC
                               LIMIT 1
                           ),
                           'Add Tenant'
                       ) AS tenant
                FROM rooms r
                WHERE r.property_id = ?
                ORDER BY CAST(r.room_number AS INTEGER), r.room_number
                """,
                propertyId
        );

        TableView<Map<String, Object>> table = new TableView<>();
        table.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN
        );
        table.setPlaceholder(new Label("No rooms in this property."));
        table.setStyle(
                "-fx-background-color:" + PANEL
                        + ";-fx-control-inner-background:" + PANEL
                        + ";-fx-text-fill:white;"
        );

        for (String key : List.of("room_number", "status", "tenant")) {
            String columnTitle = key.equals("tenant") ? "Tenant" : pretty(key);
            TableColumn<Map<String, Object>, String> column =
                    new TableColumn<>(columnTitle);

            column.setCellValueFactory(cell ->
                    new javafx.beans.property.SimpleStringProperty(
                            Objects.toString(cell.getValue().get(key), "")
                    )
            );

            if (key.equals("room_number")) {
                column.setComparator((first, second) -> {
                    try {
                        return new java.math.BigInteger(first.trim())
                                .compareTo(new java.math.BigInteger(second.trim()));
                    } catch (NumberFormatException exception) {
                        boolean firstIsNumber = first.trim().matches("[0-9]+");
                        boolean secondIsNumber = second.trim().matches("[0-9]+");

                        if (firstIsNumber != secondIsNumber) {
                            return firstIsNumber ? -1 : 1;
                        }

                        return first.compareToIgnoreCase(second);
                    }
                });

                column.setSortType(TableColumn.SortType.ASCENDING);
                table.getSortOrder().add(column);
            }

            table.getColumns().add(column);
        }

        table.setItems(FXCollections.observableArrayList(rooms));
        table.setRowFactory(view -> {
            TableRow<Map<String, Object>> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (!row.isEmpty() && event.getClickCount() == 2) {
                    openRoom((int) num(row.getItem().get("id")));
                }
            });
            return row;
        });

        Button back = secondary("← Properties");
        back.setOnAction(event -> showModule(properties()));

        Button openRoomButton = secondary("Open Room Info");
        openRoomButton.setOnAction(event -> {
            Map<String, Object> selected = table.getSelectionModel().getSelectedItem();

            if (selected == null) {
                alert("Select a room", "Choose a room first.");
                return;
            }

            openRoom((int) num(selected.get("id")));
        });

        Button deleteRoom = danger("Delete Room");
        deleteRoom.setOnAction(event -> {
            Map<String, Object> selected = table.getSelectionModel().getSelectedItem();

            if (selected == null) {
                alert(
                        "Select a room",
                        "Select a room in the table before deleting it."
                );
                return;
            }

            String roomNumber = Objects.toString(selected.get("room_number"), "");
            if (!confirm(
                    "Delete room",
                    "Delete room " + roomNumber + "? This cannot be undone."
            )) {
                return;
            }

            try {
                Object roomId = selected.get("id");
                int linkedRecords = (int) scalar(
                        """
                        SELECT
                            (SELECT COUNT(*) FROM leases WHERE room_id = ?)
                            + (SELECT COUNT(*) FROM utilities WHERE room_id = ?)
                            + (SELECT COUNT(*) FROM maintenance WHERE room_id = ?)
                        """,
                        roomId,
                        roomId,
                        roomId
                );

                if (linkedRecords > 0) {
                    alert(
                            "Room cannot be deleted",
                            "This room has " + linkedRecords
                                    + " linked lease, utility, or maintenance record(s). "
                                    + "Keep the room to preserve its history. End its lease "
                                    + "or update its status instead."
                    );
                    return;
                }

                int deleted = Database.update(
                        "DELETE FROM rooms WHERE id = ? AND property_id = ?",
                        roomId,
                        propertyId
                );

                if (deleted == 0) {
                    throw new IllegalStateException(
                            "The selected room was not found in this property."
                    );
                }

                Database.log(
                        session.username(),
                        "ROOM_DELETED",
                        "Property #" + propertyId + " · room " + roomNumber
                );
                openProperty(propertyId);
            } catch (Exception exception) {
                alert("Could not delete room", rootMessage(exception));
            }
        });

        Label mapTitle = new Label("Property location");
        mapTitle.setStyle(labelTitle());

        WebView map = new WebView();
        map.setPrefHeight(265);
        map.setMinHeight(220);
        map.getEngine().loadContent(
                propertyMapHtml(
                        num(property.get("latitude")),
                        num(property.get("longitude")),
                        property.get("latitude") != null
                )
        );

        int occupiedRooms = (int) scalar(
                """
                SELECT COUNT(*)
                FROM rooms r
                WHERE r.property_id = ?
                  AND EXISTS (
                      SELECT 1
                      FROM leases l
                      WHERE l.room_id = r.id AND l.status = 'Active'
                  )
                """,
                propertyId
        );

        int totalRooms = rooms.size();
        int vacantRooms = totalRooms - occupiedRooms;

        javafx.scene.chart.PieChart chart = new javafx.scene.chart.PieChart(
                FXCollections.observableArrayList(
                        new javafx.scene.chart.PieChart.Data(
                                "Occupied (" + occupiedRooms + ")",
                                occupiedRooms
                        ),
                        new javafx.scene.chart.PieChart.Data(
                                "Vacant (" + vacantRooms + ")",
                                vacantRooms
                        )
                )
        );

        chart.setTitle("Room occupancy");
        chart.setLegendVisible(true);
        chart.setLabelsVisible(true);
        chart.setPrefHeight(265);
        chart.setStyle(
                "-fx-background-color:transparent;-fx-text-fill:white;"
        );

        Platform.runLater(() -> {
            chart.applyCss();

            Node titleNode = chart.lookup(".chart-title");
            if (titleNode instanceof Label label) {
                label.setStyle("-fx-text-fill:white;");
            }

            for (Node node : chart.lookupAll(".chart-legend-item")) {
                if (node instanceof Label label) {
                    label.setStyle("-fx-text-fill:black;");
                }
            }

            for (Node node : chart.lookupAll(".chart-pie-label")) {
                if (node instanceof javafx.scene.text.Text text
                        && !text.fillProperty().isBound()) {
                    text.setFill(Color.WHITE);
                }
            }
        });

        VBox mapBox = new VBox(8, mapTitle, map);
        mapBox.setPadding(new Insets(14));
        mapBox.setStyle(cardStyle());
        HBox.setHgrow(mapBox, Priority.ALWAYS);

        VBox chartBox = new VBox(chart);
        chartBox.setPadding(new Insets(8));
        chartBox.setStyle(cardStyle());
        chartBox.setPrefWidth(330);

        HBox visualRow = new HBox(14, mapBox, chartBox);

        Label roomTitle = new Label("Rooms in " + selectedPropertyName);
        roomTitle.setStyle(labelTitle());

        FlowPane actions = new FlowPane(
                8,
                8,
                back,
                openRoomButton,
                deleteRoom
        );
        actions.setPrefWrapLength(1050);

        VBox root = new VBox(
                14,
                pageHeader(
                        selectedPropertyName,
                        Objects.toString(property.get("address"), ""),
                        null
                ),
                visualRow,
                roomTitle,
                actions,
                table
        );

        VBox.setVgrow(table, Priority.ALWAYS);
        setContent(root);
    }

    private String propertyMapHtml(double lat, double lng, boolean hasPin) {
        if (!hasPin) {
            lat = 10.3157;
            lng = 123.8854;
        }
        return """
            <!doctype html>
            <html>
            <head>
              <meta charset='utf-8'>
              <meta name='viewport' content='width=device-width, initial-scale=1'>
              <link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/>
              <script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>
              <style>
                html, body, #map { height: 100%; margin: 0; background: #e5e3df; }
              </style>
            </head>
            <body>
              <div id='map'></div>
              <script>
                L.Browser.any3d = false;
                L.Browser.webkit3d = false;
                const map = L.map('map', { zoomAnimation: false, fadeAnimation: false, markerZoomAnimation: false })
                    .setView([LAT, LNG], 15);
                L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                  maxZoom: 19,
                  updateWhenZooming: false,
                  keepBuffer: 4,
                  attribution: '© OpenStreetMap'
                }).addTo(map);
                L.marker([LAT, LNG]).addTo(map);

                const repaintMap = () => {
                  map.invalidateSize({ pan: false });
                  map.panBy([1, 0], { animate: false });
                  map.panBy([-1, 0], { animate: false });
                };
                map.on('zoomend', () => {
                  setTimeout(repaintMap, 80);
                  setTimeout(repaintMap, 300);
                });
                window.addEventListener('resize', () => map.invalidateSize({ pan: false }));
                setTimeout(() => map.invalidateSize({ pan: false }), 150);
              </script>
            </body>
            </html>
            """.replace("LAT", String.format(Locale.US, "%.7f", lat))
                .replace("LNG", String.format(Locale.US, "%.7f", lng));
    }

    private void openRoom(int roomId) {
        var rooms = Database.query(
                """
                SELECT r.id, r.property_id, r.room_number, r.rate, r.description, r.status,
                       p.name AS property_name,
                       CASE
                           WHEN EXISTS (
                               SELECT 1 FROM leases l
                               WHERE l.room_id = r.id AND l.status = 'Active'
                           ) THEN 'Occupied'
                           ELSE 'Vacant'
                       END AS occupancy,
                       (
                           SELECT t.id
                           FROM leases l
                           JOIN tenants t ON t.id = l.tenant_id
                           WHERE l.room_id = r.id AND l.status = 'Active'
                           ORDER BY l.id DESC
                           LIMIT 1
                       ) AS tenant_id,
                       (
                           SELECT t.full_name
                           FROM leases l
                           JOIN tenants t ON t.id = l.tenant_id
                           WHERE l.room_id = r.id AND l.status = 'Active'
                           ORDER BY l.id DESC
                           LIMIT 1
                       ) AS tenant_name
                FROM rooms r
                JOIN properties p ON p.id = r.property_id
                WHERE r.id = ? AND p.owner_id = ?
                """,
                roomId,
                session.id()
        );

        if (rooms.isEmpty()) {
            alert("Room unavailable", "This room could not be found.");
            return;
        }

        var room = rooms.get(0);
        activeRoomId = roomId;

        int propertyId = (int) num(room.get("property_id"));
        boolean hasTenant = room.get("tenant_id") != null;

        Button back = secondary("← " + Objects.toString(room.get("property_name"), "Property"));
        back.setOnAction(event -> openProperty(propertyId));

        Button edit = secondary("Edit Room");
        edit.setOnAction(event -> roomDialog(propertyId, room));

        Button tenantAction = primary(hasTenant ? "Change Tenant" : "＋ Add Tenant");
        tenantAction.setOnAction(event -> {
            if (hasTenant) {
                assignTenant(roomId);
            } else {
                addTenantToRoom(roomId);
            }
        });

        Button removeTenant = secondary("Remove Tenant");
        removeTenant.setDisable(!hasTenant);
        removeTenant.setOnAction(event -> {
            if (!confirm("Remove tenant", "End the active lease and mark this room vacant?")) {
                return;
            }

            Database.update(
                    "UPDATE leases SET status = 'Ended', end_date = ? WHERE room_id = ? AND status = 'Active'",
                    LocalDate.now().toString(),
                    roomId
            );
            Database.update("UPDATE rooms SET status = 'Vacant' WHERE id = ?", roomId);
            openRoom(roomId);
        });

        Label info = new Label(
                "Room " + room.get("room_number")
                        + "   ·   " + room.get("occupancy")
                        + "   ·   ₱" + money(num(room.get("rate"))) + "/month"
        );
        info.setStyle("-fx-text-fill:white;-fx-font-size:13px;");

        Label roomType = new Label(
                "Room type: " + Objects.toString(room.get("description"), "Not specified")
        );
        roomType.setStyle("-fx-text-fill:white;-fx-font-size:13px;");

        Label tenant = new Label(
                "Tenant: " + Objects.toString(room.get("tenant_name"), "None — add tenant")
        );
        tenant.setStyle("-fx-text-fill:white;-fx-font-size:12px;");

        HBox topActions = new HBox(8, back, edit, tenantAction, removeTenant);

        String[] serviceNames = {
                "Billing & Invoices",
                "Payments",
                "Utilities",
                "Maintenance"
        };

        GridPane services = new GridPane();
        services.setHgap(12);
        services.setVgap(12);

        for (int i = 0; i < serviceNames.length; i++) {
            String serviceName = serviceNames[i];
            Button button = primary(serviceName);
            button.setMaxWidth(Double.MAX_VALUE);
            button.setPrefHeight(64);
            button.setOnAction(event -> {
                Module module = switch (serviceName) {
                    case "Billing & Invoices" -> bills();
                    case "Payments" -> payments();
                    case "Utilities" -> utilities();
                    default -> maintenance();
                };
                showRoomModule(module, roomId);
            });

            services.add(button, i % 2, i / 2);
            GridPane.setHgrow(button, Priority.ALWAYS);
        }

        Label servicesTitle = new Label("Room services");
        servicesTitle.setStyle(labelTitle());

        VBox root = new VBox(
                16,
                pageHeader(
                        "Room " + room.get("room_number"),
                        Objects.toString(room.get("property_name"), "Property") + " · Room information",
                        null
                ),
                topActions,
                info,
                roomType,
                tenant,
                servicesTitle,
                services
        );

        setContent(root);
    }

    private void showRoomModule(Module module, int roomId) {
        activeRoomId = roomId;

        try {
            showModule(module);
        } catch (Exception e) {
            e.printStackTrace();

            alert(
                    "Unable to Open " + module.title,
                    "Something went wrong while loading this section:\n\n"
                            + Objects.toString(
                            e.getMessage(),
                            e.getClass().getSimpleName()
                    )
            );
        }
    }


    private String roomScopedSelect(Module module, int roomId) {
        String query = scopedSelect(module).trim();

        String condition = switch (module.table) {
            case "bills", "payments" ->
                    "l.room_id = " + roomId;
            case "utilities" ->
                    "u.room_id = " + roomId;
            case "maintenance" ->
                    "m.room_id = " + roomId;
            default -> "1 = 0";
        };

        // Separate ORDER BY from the rest of the query.
        String upperQuery = query.toUpperCase(Locale.ROOT);
        int orderIndex = upperQuery.lastIndexOf("ORDER BY");

        String baseQuery;
        String orderBy;

        if (orderIndex >= 0) {
            baseQuery = query.substring(0, orderIndex).trim();
            orderBy = " " + query.substring(orderIndex).trim();
        } else {
            baseQuery = query;
            orderBy = "";
        }

        // Add the room condition before ORDER BY.
        String upperBase = baseQuery.toUpperCase(Locale.ROOT);

        if (upperBase.contains(" WHERE ")) {
            baseQuery += " AND " + condition;
        } else {
            baseQuery += " WHERE " + condition;
        }

        return baseQuery + orderBy;
    }


    private void addTenantToRoom(int roomId) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Add tenant to this room");
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        TextField fullName = new TextField(), phone = new TextField(), email = new TextField(), start = new TextField(LocalDate.now().toString());
        fullName.setPromptText("Full name");
        phone.setPromptText("Phone");
        email.setPromptText("Email");
        for (TextField f : List.of(fullName, phone, email, start)) {
            styleInput(f);
        }
        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(9);
        g.setPadding(new Insets(18));
        g.addRow(0, new Label("Full name"), fullName);
        g.addRow(1, new Label("Phone"), phone);
        g.addRow(2, new Label("Email"), email);
        g.addRow(3, new Label("Lease start (YYYY-MM-DD)"), start);
        d.getDialogPane().setContent(g);
        stylePopup(d);
        if (d.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        try {
            if (fullName.getText().isBlank()) {
                throw new IllegalArgumentException("Tenant name is required.");
            }
            LocalDate.parse(start.getText().trim());
            var roomRows = Database.query("SELECT rate FROM rooms WHERE id=?", roomId);
            if (roomRows.isEmpty()) {
                throw new IllegalArgumentException("Room no longer exists.");
            }
            long tenantId = Database.insert(
                    "INSERT INTO tenants(full_name,phone,email,address,document_ref,status) VALUES(?,?,?,?,?,'Active')",
                    fullName.getText().trim(), phone.getText().trim(), email.getText().trim(), "", ""
            );
            Database.update("UPDATE leases SET status='Ended',end_date=? WHERE room_id=? AND status='Active'", LocalDate.now().toString(), roomId);
            Database.insert(
                    "INSERT INTO leases(tenant_id,room_id,start_date,monthly_rent,deposit,status) VALUES(?,?,?,?,0,'Active')",
                    tenantId, roomId, start.getText().trim(), roomRows.get(0).get("rate")
            );
            Database.update("UPDATE rooms SET status='Occupied' WHERE id=?", roomId);
            Database.log(session.username(), "TENANT_ASSIGNED", "Room #" + roomId + " assigned to " + fullName.getText().trim());
            openRoom(roomId);
        } catch (Exception ex) {
            alert("Could not add tenant", ex.getMessage());
        }
    }

    private void assignTenant(int roomId) {
        List<Map<String, Object>> tenants = Database.query(
                "SELECT id, full_name FROM tenants ORDER BY full_name"
        );

        if (tenants.isEmpty()) {
            addTenantToRoom(roomId);
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Assign tenant to room");
        dialog.getDialogPane().getButtonTypes().addAll(
                ButtonType.CANCEL,
                ButtonType.OK
        );

        ComboBox<Map<String, Object>> tenantChoice = new ComboBox<>(
                FXCollections.observableArrayList(tenants)
        );
        tenantChoice.setMaxWidth(Double.MAX_VALUE);
        tenantChoice.setCellFactory(view -> tenantCell());
        tenantChoice.setButtonCell(tenantCell());
        tenantChoice.setValue(tenants.get(0));

        TextField leaseStart = new TextField(LocalDate.now().toString());
        styleInput(leaseStart);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(18));
        grid.addRow(0, new Label("Tenant"), tenantChoice);
        grid.addRow(1, new Label("Lease start (YYYY-MM-DD)"), leaseStart);

        dialog.getDialogPane().setContent(grid);
        stylePopup(dialog);

        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }

        try {
            LocalDate.parse(leaseStart.getText().trim());

            List<Map<String, Object>> rooms = Database.query(
                    "SELECT rate FROM rooms WHERE id = ?",
                    roomId
            );

            if (rooms.isEmpty()) {
                throw new IllegalArgumentException("Room no longer exists.");
            }

            Map<String, Object> room = rooms.get(0);
            Map<String, Object> tenant = tenantChoice.getValue();

            if (tenant == null) {
                throw new IllegalArgumentException("Choose a tenant.");
            }

            Database.update(
                    """
                    UPDATE leases
                    SET status = 'Ended', end_date = ?
                    WHERE room_id = ? AND status = 'Active'
                    """,
                    LocalDate.now().toString(),
                    roomId
            );

            Database.insert(
                    """
                    INSERT INTO leases(
                        tenant_id, room_id, start_date, monthly_rent, deposit, status
                    )
                    VALUES (?, ?, ?, ?, 0, 'Active')
                    """,
                    tenant.get("id"),
                    roomId,
                    leaseStart.getText().trim(),
                    room.get("rate")
            );

            Database.update(
                    "UPDATE rooms SET status = 'Occupied' WHERE id = ?",
                    roomId
            );

            Database.log(
                    session.username(),
                    "TENANT_ASSIGNED",
                    "Room #" + roomId + " assigned to " + tenant.get("full_name")
            );

            openRoom(roomId);
        } catch (Exception exception) {
            alert("Could not assign tenant", rootMessage(exception));
        }
    }

    private ListCell<Map<String, Object>> tenantCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Map<String, Object> tenant, boolean empty) {
                super.updateItem(tenant, empty);

                setText(
                        empty || tenant == null
                                ? null
                                : Objects.toString(tenant.get("full_name"), "")
                );
            }
        };
    }

    private void roomDialog(int propertyId, Map<String, Object> existing) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit room");
        dialog.getDialogPane().getButtonTypes().addAll(
                ButtonType.CANCEL,
                ButtonType.OK
        );

        TextField roomNumber = new TextField(
                Objects.toString(existing.get("room_number"), "")
        );
        styleInput(roomNumber);

        Map<String, Double> roomTypes = new LinkedHashMap<>();
        List<Map<String, Object>> savedTypes = Database.query(
                """
                SELECT name, rate
                FROM room_types
                WHERE property_id = ?
                ORDER BY name
                """,
                propertyId
        );

        for (Map<String, Object> roomType : savedTypes) {
            roomTypes.put(
                    roomType.get("name").toString(),
                    num(roomType.get("rate"))
            );
        }

        String addTypeOption = "＋ Add room type";
        ComboBox<String> typeChoice = new ComboBox<>();
        typeChoice.getItems().addAll(roomTypes.keySet());
        typeChoice.getItems().add(addTypeOption);

        String oldType = Objects.toString(existing.get("description"), "");
        if (roomTypes.containsKey(oldType)) {
            typeChoice.setValue(oldType);
        }

        TextField newTypeName = new TextField();
        TextField monthlyRate = new TextField();
        styleInput(newTypeName);
        styleInput(monthlyRate);

        newTypeName.setPromptText("New room type");
        monthlyRate.setPromptText("Monthly rate");

        Label newTypeLabel = new Label("New room type");
        Label rateLabel = new Label("Monthly rate (applies to all rooms of this type)");

        VBox newTypeFields = new VBox(
                8,
                newTypeLabel,
                newTypeName,
                rateLabel,
                monthlyRate
        );

        newTypeName.visibleProperty().bind(
                typeChoice.valueProperty().isEqualTo(addTypeOption)
        );
        newTypeName.managedProperty().bind(newTypeName.visibleProperty());
        newTypeLabel.visibleProperty().bind(newTypeName.visibleProperty());
        newTypeLabel.managedProperty().bind(newTypeName.visibleProperty());

        monthlyRate.setText(
                roomTypes.containsKey(oldType)
                        ? String.valueOf(roomTypes.get(oldType))
                        : ""
        );
        monthlyRate.setDisable(typeChoice.getValue() == null);

        typeChoice.valueProperty().addListener((observable, previous, selected) -> {
            monthlyRate.setDisable(selected == null);
            monthlyRate.setText(
                    roomTypes.containsKey(selected)
                            ? String.valueOf(roomTypes.get(selected))
                            : ""
            );
        });

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(18));
        grid.addRow(0, new Label("Room number"), roomNumber);
        grid.addRow(1, new Label("Room type"), typeChoice);
        grid.add(newTypeFields, 1, 2);

        dialog.getDialogPane().setContent(grid);
        stylePopup(dialog);
        dialog.setResizable(true);
        dialog.getDialogPane().setMinSize(460, 340);
        dialog.getDialogPane().setPrefSize(480, 360);

        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(
                javafx.event.ActionEvent.ACTION,
                event -> {
                    try {
                        if (roomNumber.getText().isBlank()) {
                            throw new IllegalArgumentException(
                                    "Room number is required."
                            );
                        }

                        String selectedType = typeChoice.getValue();
                        double rate = num(existing.get("rate"));

                        if (addTypeOption.equals(selectedType)) {
                            selectedType = newTypeName.getText().trim();
                            rate = nonnegative(monthlyRate.getText());

                            String candidateType = selectedType;
                            boolean alreadyExists = roomTypes.keySet().stream()
                                    .anyMatch(name ->
                                            name.equalsIgnoreCase(candidateType)
                                    );

                            if (selectedType.isBlank()
                                    || selectedType.equals(addTypeOption)
                                    || alreadyExists) {
                                throw new IllegalArgumentException(
                                        "Enter a new, unique room type."
                                );
                            }

                            Database.insert(
                                    """
                                    INSERT INTO room_types(property_id, name, rate)
                                    VALUES (?, ?, ?)
                                    """,
                                    propertyId,
                                    selectedType,
                                    rate
                            );
                        } else if (selectedType != null) {
                            rate = nonnegative(monthlyRate.getText());

                            Database.update(
                                    """
                                    UPDATE room_types
                                    SET rate = ?
                                    WHERE property_id = ? AND name = ?
                                    """,
                                    rate,
                                    propertyId,
                                    selectedType
                            );

                            Database.update(
                                    """
                                    UPDATE rooms
                                    SET rate = ?
                                    WHERE property_id = ? AND description = ? COLLATE NOCASE
                                    """,
                                    rate,
                                    propertyId,
                                    selectedType
                            );
                        } else {
                            selectedType = oldType;
                        }

                        Database.update(
                                """
                                UPDATE rooms
                                SET room_number = ?, rate = ?, description = ?
                                WHERE id = ? AND property_id = ?
                                """,
                                roomNumber.getText().trim(),
                                rate,
                                selectedType,
                                existing.get("id"),
                                propertyId
                        );

                        refreshCalculations();
                        Database.log(
                                session.username(),
                                "ROOM_UPDATED",
                                "Room " + roomNumber.getText()
                        );
                    } catch (Exception exception) {
                        event.consume();
                        alert("Could not save room", rootMessage(exception));
                    }
                }
        );

        if (dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            openRoom((int) num(existing.get("id")));
        }
    }

    private double nonnegative(String value) {
        double number = Double.parseDouble(value.trim());

        if (!Double.isFinite(number) || number < 0) {
            throw new IllegalArgumentException("Enter a valid non-negative number.");
        }

        return number;
    }

    private static class MonthPicker extends MenuButton {
        private YearMonth value;
        private int year;

        MonthPicker(Object oldValue) {
            value = YearMonth.now();

            if (oldValue != null) {
                try {
                    value = YearMonth.parse(oldValue.toString());
                } catch (Exception ignored) {
                    // Use the current month when the saved value cannot be parsed.
                }
            }

            year = value.getYear();
            setText(value.toString());
            setStyle("-fx-background-color:#303443;-fx-text-fill:white;");
            build();
        }

        String getValue() {
            return value.toString();
        }

        private void build() {
            GridPane grid = new GridPane();
            grid.setHgap(5);
            grid.setVgap(5);
            grid.setPadding(new Insets(8));

            Label yearLabel = new Label(String.valueOf(year));
            Button previousYear = new Button("‹");
            Button nextYear = new Button("›");

            HBox header = new HBox(12, previousYear, yearLabel, nextYear);
            header.setAlignment(Pos.CENTER);
            grid.add(header, 0, 0, 3, 1);

            previousYear.setOnAction(event -> {
                year--;
                yearLabel.setText(String.valueOf(year));
            });

            nextYear.setOnAction(event -> {
                year++;
                yearLabel.setText(String.valueOf(year));
            });

            for (int month = 1; month <= 12; month++) {
                int selectedMonth = month;
                String monthName = java.time.Month.of(month).getDisplayName(
                        java.time.format.TextStyle.SHORT,
                        Locale.ENGLISH
                );

                Button button = new Button(monthName);
                button.setMaxWidth(Double.MAX_VALUE);
                button.setOnAction(event -> {
                    value = YearMonth.of(year, selectedMonth);
                    setText(value.toString());
                    hide();
                });

                grid.add(
                        button,
                        (month - 1) % 3,
                        1 + (month - 1) / 3
                );
            }

            CustomMenuItem item = new CustomMenuItem(grid, false);
            getItems().setAll(item);
        }
    }

    private MonthPicker monthChoice(Object oldValue) {
        return new MonthPicker(oldValue);
    }

    private void refreshCalculations() {
        List<Map<String, Object>> rooms = Database.query(
                """
                SELECT r.id
                FROM rooms r
                JOIN properties p ON p.id = r.property_id
                WHERE p.owner_id = ?
                """,
                session.id()
        );

        for (Map<String, Object> room : rooms) {
            int roomId = (int) num(room.get("id"));

            Database.update(
                    """
                    UPDATE utilities
                    SET amount = MAX(0, current_reading - previous_reading) * rate_per_unit
                    WHERE room_id = ?
                    """,
                    roomId
            );

            Database.update(
                    """
                    UPDATE bills
                    SET rent = (SELECT rate FROM rooms WHERE id = ?)
                    WHERE lease_id IN (
                        SELECT id FROM leases WHERE room_id = ?
                    )
                    """,
                    roomId,
                    roomId
            );

            syncUtilities(roomId);
            syncMaintenance(roomId);
        }
    }

    private void syncPayments(int roomId) {
        Database.update(
                """
                UPDATE bills
                SET amount_paid = COALESCE(
                    (SELECT SUM(amount) FROM payments WHERE bill_id = bills.id),
                    0
                )
                WHERE lease_id IN (
                    SELECT id FROM leases WHERE room_id = ?
                )
                """,
                roomId
        );

        Database.update(
                """
                UPDATE bills
                SET status = CASE
                    WHEN amount_paid >= total THEN 'Paid'
                    ELSE 'Unpaid'
                END
                WHERE lease_id IN (
                    SELECT id FROM leases WHERE room_id = ?
                )
                """,
                roomId
        );
    }

    private ComboBox<String> options(Object oldValue, String... values) {
        ComboBox<String> comboBox = new ComboBox<>(
                FXCollections.observableArrayList(values)
        );

        String selected = Objects.toString(oldValue, values[0]);
        comboBox.setValue(
                comboBox.getItems().contains(selected) ? selected : values[0]
        );

        return comboBox;
    }

    private String roomNumber() {
        List<Map<String, Object>> rooms = Database.query(
                "SELECT room_number FROM rooms WHERE id = ?",
                activeRoomId
        );

        return rooms.isEmpty()
                ? ""
                : Objects.toString(rooms.get(0).get("room_number"), "");
    }

    private String roomSubtitle() {
        List<Map<String, Object>> rooms = Database.query(
                """
                SELECT r.room_number, p.name
                FROM rooms r
                JOIN properties p ON p.id = r.property_id
                WHERE r.id = ?
                """,
                activeRoomId
        );

        if (rooms.isEmpty()) {
            return "";
        }

        Map<String, Object> room = rooms.get(0);
        return room.get("name") + " · Room " + room.get("room_number");
    }

    private double maintenanceCharges(int roomId, String month) {
        return scalar(
                """
                SELECT COALESCE(SUM(cost), 0)
                FROM maintenance
                WHERE room_id = ?
                  AND status = 'Resolved'
                  AND substr(resolved_date, 1, 7) = ?
                """,
                roomId,
                month
        );
    }

    private void syncMaintenance(int roomId) {
        Database.update(
                """
                UPDATE bills
                SET other_charges = COALESCE(manual_other_charges, 0) + COALESCE(
                    (
                        SELECT SUM(cost)
                        FROM maintenance
                        WHERE room_id = ?
                          AND status = 'Resolved'
                          AND substr(resolved_date, 1, 7) = bills.billing_month
                    ),
                    0
                )
                WHERE lease_id IN (
                    SELECT id FROM leases WHERE room_id = ?
                )
                """,
                roomId,
                roomId
        );

        Database.update(
                """
                UPDATE bills
                SET total = rent + utilities + other_charges
                WHERE lease_id IN (
                    SELECT id FROM leases WHERE room_id = ?
                )
                """,
                roomId
        );

        syncPayments(roomId);
    }

    private void syncUtilities(int roomId) {
        Database.update(
                """
                UPDATE bills
                SET utilities = COALESCE(
                    (
                        SELECT SUM(u.amount)
                        FROM utilities u
                        WHERE u.room_id = ?
                          AND u.billing_month = bills.billing_month
                    ),
                    0
                ),
                total = rent
                    + COALESCE(other_charges, 0)
                    + COALESCE(
                        (
                            SELECT SUM(u.amount)
                            FROM utilities u
                            WHERE u.room_id = ?
                              AND u.billing_month = bills.billing_month
                        ),
                        0
                    )
                WHERE lease_id IN (
                    SELECT id FROM leases WHERE room_id = ?
                )
                """,
                roomId,
                roomId,
                roomId
        );
    }

    private String rootMessage(Throwable error) {
        Throwable cause = error;

        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }

        String message = cause.getMessage();
        return message == null || message.isBlank()
                ? error.getClass().getSimpleName()
                : message;
    }

    private void editDialog(Module module, Map<String, Object> existing) {
        roomRecordDialog(module, existing);
    }

    private void roomRecordDialog(Module module, Map<String, Object> existing) {
        int roomId = activeRoomId;
        List<Map<String, Object>> rooms = Database.query(
                "SELECT * FROM rooms WHERE id = ?",
                roomId
        );

        if (rooms.isEmpty()) {
            alert("Select room", "Open a room first.");
            return;
        }

        Map<String, Object> room = rooms.get(0);
        boolean isBill = module.table.equals("bills");
        boolean isUtility = module.table.equals("utilities");
        boolean isPayment = module.table.equals("payments");

        Object leaseId = null;
        if (isBill) {
            if (existing != null) {
                leaseId = existing.get("lease_id");
            } else {
                List<Map<String, Object>> activeLeases = Database.query(
                        """
                        SELECT id
                        FROM leases
                        WHERE room_id = ? AND status = 'Active'
                        ORDER BY id DESC
                        LIMIT 1
                        """,
                        roomId
                );

                if (activeLeases.isEmpty()) {
                    alert(
                            "No active lease",
                            "Assign a tenant to this room before creating an invoice."
                    );
                    return;
                }

                leaseId = activeLeases.get(0).get("id");
            }
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle((existing == null ? "Add " : "Edit ") + module.title);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(18));

        Map<String, Control> controls = new LinkedHashMap<>();
        Set<String> hiddenFields;

        if (isBill) {
            hiddenFields = Set.of(
                    "lease_id", "rent", "utilities", "total",
                    "amount_paid", "other_charges", "status"
            );
        } else if (isUtility) {
            hiddenFields = Set.of("room_id", "amount", "status");
        } else if (isPayment) {
            hiddenFields = Set.of("bill_id");
        } else {
            hiddenFields = Set.of("property_id", "room_id");
        }

        List<Field> fields = new ArrayList<>(module.fields);
        if (isPayment) {
            fields.add(0, f("Billing month", "billing_month"));
        }

        int row = 0;
        for (Field field : fields) {
            boolean showManualCharges = isBill
                    && existing != null
                    && field.key.equals("other_charges");

            if (hiddenFields.contains(field.key) && !showManualCharges) {
                continue;
            }

            Object oldValue = existing == null ? null : existing.get(field.key);
            if (isBill && field.key.equals("other_charges")) {
                oldValue = existing.get("manual_other_charges");
            }

            Control control;
            if (field.key.equals("billing_month")) {
                control = monthChoice(oldValue);
            } else if (Set.of(
                    "issue_date", "due_date", "payment_date", "resolved_date"
            ).contains(field.key)) {
                LocalDate date = LocalDate.now();

                if (field.key.equals("due_date")) {
                    date = date.plusDays(7);
                }

                if (oldValue != null) {
                    try {
                        date = LocalDate.parse(oldValue.toString());
                    } catch (Exception ignored) {
                        // Keep the default date if an older record has an invalid value.
                    }
                }

                DatePicker picker = new DatePicker(
                        field.key.equals("resolved_date") && oldValue == null
                                ? null
                                : date
                );
                picker.setEditable(false);
                control = picker;
            } else if (isBill && field.key.equals("status")) {
                control = options(oldValue, "Unpaid", "Paid");
            } else if (!isBill && !isUtility && field.key.equals("priority")) {
                control = options(oldValue, "Low", "High");
            } else if (!isBill && !isUtility && field.key.equals("status")) {
                control = options(oldValue, "Unresolved", "Resolved");
            } else {
                String defaultValue = field.type.equals("number")
                        ? "0"
                        : field.key.equals("reported_date")
                                ? LocalDate.now().toString()
                                : isUtility && field.key.equals("status")
                                        ? "Pending"
                                        : "";

                TextField textField = new TextField(Objects.toString(oldValue, defaultValue));
                styleInput(textField);
                control = textField;
            }

            control.setPrefWidth(280);

            String label = isBill && field.key.equals("other_charges")
                    ? "Additional other charges"
                    : field.label;

            grid.addRow(row++, new Label(label), control);
            controls.put(field.key, control);
        }

        dialog.getDialogPane().setContent(grid);
        stylePopup(dialog);

        Object billLeaseId = leaseId;

        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(
                javafx.event.ActionEvent.ACTION,
                event -> {
                    try {
                        Map<String, Object> values = new LinkedHashMap<>();

                        for (Map.Entry<String, Control> entry : controls.entrySet()) {
                            Control control = entry.getValue();
                            Object value;

                            if (control instanceof TextField textField) {
                                value = textField.getText().trim();
                            } else if (control instanceof ComboBox<?> comboBox) {
                                value = comboBox.getValue();
                            } else if (control instanceof MonthPicker monthPicker) {
                                value = monthPicker.getValue();
                            } else {
                                value = ((DatePicker) control).getValue();
                            }

                            if (value == null && !entry.getKey().equals("resolved_date")) {
                                throw new IllegalArgumentException(
                                        "Complete all required fields."
                                );
                            }

                            values.put(
                                    entry.getKey(),
                                    value == null ? null : value.toString()
                            );
                        }

                        if (isUtility) {
                            saveUtility(values, roomId);
                        } else if (isBill) {
                            saveBill(values, existing, billLeaseId, roomId, room);
                        } else if (isPayment) {
                            savePayment(values, existing, roomId);
                        } else {
                            saveMaintenance(values, existing, roomId, room);
                        }

                        saveRoomRecord(module, existing, values);
                    } catch (Exception exception) {
                        event.consume();
                        alert("Could not save record", rootMessage(exception));
                    }
                }
        );

        if (dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            showModule(module);
        }
    }

    private void saveUtility(Map<String, Object> values, int roomId) {
        double previousReading = nonnegative(values.get("previous_reading").toString());
        double currentReading = nonnegative(values.get("current_reading").toString());
        double rate = nonnegative(values.get("rate_per_unit").toString());

        if (currentReading < previousReading) {
            throw new IllegalArgumentException(
                    "Current reading cannot be less than previous reading."
            );
        }

        if (values.get("utility_type").toString().isBlank()) {
            throw new IllegalArgumentException("Utility type is required.");
        }

        values.put("room_id", roomId);
        values.put("amount", (currentReading - previousReading) * rate);
    }

    private void saveBill(
            Map<String, Object> values,
            Map<String, Object> existing,
            Object leaseId,
            int roomId,
            Map<String, Object> room
    ) {
        String month = values.get("billing_month").toString();
        LocalDate issueDate = LocalDate.parse(values.get("issue_date").toString());
        LocalDate dueDate = LocalDate.parse(values.get("due_date").toString());

        if (dueDate.isBefore(issueDate)) {
            throw new IllegalArgumentException("Due date cannot precede issue date.");
        }

        Object currentBillId = existing == null ? -1 : existing.get("id");
        if (scalar(
                "SELECT COUNT(*) FROM bills WHERE lease_id = ? AND billing_month = ? AND id <> ?",
                leaseId,
                month,
                currentBillId
        ) > 0) {
            throw new IllegalArgumentException(
                    "An invoice already exists for this month."
            );
        }

        double rent = num(room.get("rate"));
        double utilities = scalar(
                "SELECT COALESCE(SUM(amount), 0) FROM utilities WHERE room_id = ? AND billing_month = ?",
                roomId,
                month
        );

        double manualCharges = existing == null
                ? 0
                : nonnegative(values.get("other_charges").toString());
        double otherCharges = manualCharges + maintenanceCharges(roomId, month);
        double total = rent + utilities + otherCharges;

        values.put("manual_other_charges", manualCharges);
        values.put("lease_id", leaseId);
        values.put("rent", rent);
        values.put("utilities", utilities);
        values.put("other_charges", otherCharges);
        values.put("total", total);

        double paid = existing == null
                ? 0
                : scalar(
                        "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE bill_id = ?",
                        existing.get("id")
                );

        values.put("amount_paid", paid);
        values.put("status", paid >= total ? "Paid" : "Unpaid");
    }

    private void savePayment(
            Map<String, Object> values,
            Map<String, Object> existing,
            int roomId
    ) {
        String month = values.remove("billing_month").toString();

        List<Map<String, Object>> invoices = Database.query(
                """
                SELECT b.id, b.total
                FROM bills b
                JOIN leases l ON l.id = b.lease_id
                WHERE l.room_id = ? AND b.billing_month = ?
                """,
                roomId,
                month
        );

        if (invoices.size() != 1) {
            throw new IllegalArgumentException(
                    invoices.isEmpty()
                            ? "Create an invoice for this billing month first."
                            : "Multiple invoices exist for this month; resolve duplicates first."
            );
        }

        Map<String, Object> invoice = invoices.get(0);
        double amount = nonnegative(values.get("amount").toString());

        double alreadyPaid = scalar(
                """
                SELECT COALESCE(SUM(amount), 0)
                FROM payments
                WHERE bill_id = ? AND id <> ?
                """,
                invoice.get("id"),
                existing == null ? -1 : existing.get("id")
        );

        double outstanding = num(invoice.get("total")) - alreadyPaid;
        if (amount <= 0 || amount > outstanding + 0.000001) {
            throw new IllegalArgumentException(
                    "Payment must be positive and cannot exceed the outstanding balance."
            );
        }

        values.put("bill_id", invoice.get("id"));
        values.put("amount", amount);
    }

    private void saveMaintenance(
            Map<String, Object> values,
            Map<String, Object> existing,
            int roomId,
            Map<String, Object> room
    ) {
        if ("Resolved".equals(values.get("status")) && values.get("resolved_date") == null) {
            throw new IllegalArgumentException("Select the resolved date.");
        }

        if (!"Resolved".equals(values.get("status"))) {
            values.put("resolved_date", null);
        }

        if (existing == null) {
            values.put("reported_date", LocalDate.now().toString());
        }

        values.put("room_id", roomId);
        values.put("property_id", room.get("property_id"));

        if (values.get("title").toString().isBlank()) {
            throw new IllegalArgumentException("Title is required.");
        }

        values.put("cost", nonnegative(values.get("cost").toString()));
    }

    private void saveRoomRecord(
            Module module,
            Map<String, Object> existing,
            Map<String, Object> values
    ) {
        if (existing == null) {
            String columns = String.join(",", values.keySet());
            String placeholders = String.join(
                    ",",
                    Collections.nCopies(values.size(), "?")
            );

            Database.insert(
                    "INSERT INTO " + module.table
                            + "(" + columns + ") VALUES(" + placeholders + ")",
                    values.values().toArray()
            );
        } else {
            String assignments = String.join(
                    ",",
                    values.keySet().stream().map(key -> key + " = ?").toList()
            );

            List<Object> arguments = new ArrayList<>(values.values());
            arguments.add(existing.get("id"));

            Database.update(
                    "UPDATE " + module.table + " SET " + assignments + " WHERE id = ?",
                    arguments.toArray()
            );
        }

        refreshCalculations();
        Database.log(
                session.username(),
                existing == null ? "CREATE" : "UPDATE",
                module.title + " record"
        );
    }

    private void recordPayment(){roomRecordDialog(payments(),null);}
    private void showProfile() {
        List<Map<String, Object>> users = Database.query(
                "SELECT * FROM users WHERE id = ?",
                session.id()
        );

        if (users.isEmpty()) {
            return;
        }

        Map<String, Object> user = users.get(0);

        TextField fullName = new TextField(
                Objects.toString(user.get("full_name"), "")
        );
        TextField email = new TextField(
                Objects.toString(user.get("email"), "")
        );
        PasswordField currentPassword = new PasswordField();
        PasswordField newPassword = new PasswordField();

        for (TextField field : List.of(
                fullName, email, currentPassword, newPassword
        )) {
            styleInput(field);
        }

        Button saveProfile = primary("Save Profile");
        saveProfile.setOnAction(event -> {
            Database.update(
                    "UPDATE users SET full_name = ?, email = ? WHERE id = ?",
                    fullName.getText(),
                    email.getText(),
                    session.id()
            );

            Database.log(
                    session.username(),
                    "PROFILE_UPDATED",
                    "Updated profile"
            );

            session = new Session(
                    session.id(),
                    session.username(),
                    fullName.getText(),
                    session.role(),
                    email.getText()
            );

            alert(
                    "Profile saved",
                    "Your profile information has been updated."
            );
            showShell();
        });

        Button changePassword = secondary("Change Password");
        changePassword.setOnAction(event -> {
            List<Map<String, Object>> account = Database.query(
                    "SELECT password_hash FROM users WHERE id = ?",
                    session.id()
            );

            String storedHash = String.valueOf(
                    account.get(0).get("password_hash")
            );

            if (!Passwords.verify(currentPassword.getText(), storedHash)) {
                alert("Password not changed", "Current password is incorrect.");
                return;
            }

            if (newPassword.getText().length() < 8) {
                alert(
                        "Password not changed",
                        "Use at least 8 characters for the new password."
                );
                return;
            }

            Database.update(
                    "UPDATE users SET password_hash = ? WHERE id = ?",
                    Passwords.hash(newPassword.getText()),
                    session.id()
            );

            Database.log(
                    session.username(),
                    "PASSWORD_CHANGED",
                    "Password updated"
            );

            alert("Password changed", "Your password has been updated.");
            currentPassword.clear();
            newPassword.clear();
        });

        VBox form = new VBox(
                12,
                new Label("Full name"),
                fullName,
                new Label("Email"),
                email,
                saveProfile,
                new Separator(),
                new Label("Current password"),
                currentPassword,
                new Label("New password"),
                newPassword,
                changePassword
        );

        for (Node child : form.getChildren()) {
            if (child instanceof Label label) {
                label.setStyle("-fx-text-fill:white;");
            }
        }

        form.setMaxWidth(470);
        form.setPadding(new Insets(22));
        form.setStyle(cardStyle());

        setContent(new VBox(
                18,
                pageHeader("My Profile", "Update your account details and password", null),
                form
        ));
    }

    private void styleInput(TextField textField) {
        textField.setStyle(
                "-fx-background-color:#303443;"
                        + "-fx-text-fill:white;"
                        + "-fx-prompt-text-fill:white;"
                        + "-fx-background-radius:7;"
                        + "-fx-border-color:#414658;"
                        + "-fx-border-radius:7;"
                        + "-fx-padding:10;"
        );
    }

    private Button primary(String text) {
        Button button = new Button(text);
        button.setStyle(
                "-fx-background-color:" + PURPLE + ";"
                        + "-fx-text-fill:white;"
                        + "-fx-font-weight:bold;"
                        + "-fx-background-radius:7;"
                        + "-fx-padding:10 16;"
                        + "-fx-cursor:hand;"
        );
        return button;
    }

    private Button secondary(String text) {
        Button button = new Button(text);
        button.setStyle(
                "-fx-background-color:#343849;"
                        + "-fx-text-fill:white;"
                        + "-fx-background-radius:7;"
                        + "-fx-padding:9 13;"
                        + "-fx-cursor:hand;"
        );
        return button;
    }

    private Button danger(String text) {
        Button button = new Button(text);
        button.setStyle(
                "-fx-background-color:#572c3c;"
                        + "-fx-text-fill:#ff9db1;"
                        + "-fx-background-radius:7;"
                        + "-fx-padding:9 13;"
                        + "-fx-cursor:hand;"
        );
        return button;
    }

    private void stylePopup(Dialog<?> dialog) {
        DialogPane pane = dialog.getDialogPane();
        pane.setStyle(
                "-fx-background-color:" + PANEL + ";-fx-text-fill:white;"
        );
        pane.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/dialog.css"))
                        .toExternalForm()
        );

        pane.applyCss();

        for (Node node : pane.lookupAll("*")) {
            if (node instanceof Labeled labeled && !(node instanceof ListCell<?>)) {
                labeled.setStyle(labeled.getStyle() + ";-fx-text-fill:white;");
            } else if (node instanceof javafx.scene.text.Text text) {
                if (!text.fillProperty().isBound()) {
                    text.setFill(Color.WHITE);
                }
            } else if (node instanceof TextField field) {
                styleInput(field);
            } else if (node instanceof ComboBox<?> comboBox) {
                comboBox.setStyle(
                        "-fx-background-color:#303443;"
                                + "-fx-text-fill:white;"
                                + "-fx-prompt-text-fill:white;"
                );
            }
        }

        for (ButtonType type : pane.getButtonTypes()) {
            Node node = pane.lookupButton(type);

            if (node instanceof Button button) {
                button.setStyle(
                        "-fx-text-fill:white;"
                                + "-fx-background-color:#343849;"
                                + "-fx-background-radius:6;"
                );
            }
        }
    }

    private void alert(String title, String message) {
        Alert alert = new Alert(
                Alert.AlertType.INFORMATION,
                message,
                ButtonType.OK
        );
        alert.setTitle(title);
        alert.setHeaderText(null);
        stylePopup(alert);
        alert.showAndWait();
    }

    private boolean confirm(String title, String message) {
        Alert alert = new Alert(
                Alert.AlertType.CONFIRMATION,
                message,
                ButtonType.YES,
                ButtonType.NO
        );
        alert.setTitle(title);
        alert.setHeaderText(null);
        stylePopup(alert);

        return alert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

}
