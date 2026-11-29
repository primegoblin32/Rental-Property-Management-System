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
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.scene.web.WebView;
import javafx.scene.web.WebEngine;
import netscape.javascript.JSObject;
import javafx.util.Callback;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Consumer;

/** Main JavaFX client. UI controls call services/database methods rather than owning persistence logic. */
public class MainApp extends Application {
    private Stage stage; private Session session; private BorderPane shell; private StackPane content;
    private final String[] nav = {"Overview","Properties","Tenants","User Accounts","Activity Logs","My Profile"};
    private int selectedPropertyId=-1; private String selectedPropertyName=""; private int activeRoomId=-1;
    private final String BG="#171923", PANEL="#222532", PANEL2="#292d3b", PURPLE="#7047ff", MUTED="#a5a8b8", TEXT="#f4f4f8", GREEN="#2dd4a7", RED="#ff6685";

    public static void main(String[] args){
        // Avoid device-specific GPU compositing artifacts in JavaFX WebView.
        if(System.getProperty("prism.order")==null)System.setProperty("prism.order","sw");
        launch(args);
    }
    @Override public void start(Stage stage){this.stage=stage;Database.initialize();showLogin();}

    private void showLogin(){
        Label brand=new Label("◆  RENTALSPACE");brand.setStyle("-fx-text-fill:white;-fx-font-size:18px;-fx-font-weight:bold;");
        Label title=new Label("Welcome back");title.setStyle("-fx-text-fill:white;-fx-font-size:28px;-fx-font-weight:bold;");
        Label sub=new Label("Sign in to manage your rental portfolio");sub.setStyle("-fx-text-fill:white;-fx-font-size:13px;");
        TextField user=new TextField();user.setPromptText("Username");PasswordField pass=new PasswordField();pass.setPromptText("Password");
        styleInput(user);styleInput(pass);Label error=new Label();error.setStyle("-fx-text-fill:#ff6685;");
        Button login=primary("Sign In");login.setMaxWidth(Double.MAX_VALUE);
        Runnable attempt=()->{var result=new AuthService().login(user.getText().trim(),pass.getText());if(result.isPresent()){session=result.get();showShell();}else{var pending=Database.query("SELECT status FROM users WHERE username=?",user.getText().trim());error.setText(!pending.isEmpty()&&"Pending".equalsIgnoreCase(String.valueOf(pending.get(0).get("status")))?"Your account is awaiting administrator verification.":"Invalid username or password, or account is not active.");}};
        login.setOnAction(e->attempt.run());pass.setOnAction(e->attempt.run());
        VBox form=new VBox(13,brand,new Region(),title,sub,new Label("USERNAME"),user,new Label("PASSWORD"),pass,error,login);form.setMaxWidth(360);form.setAlignment(Pos.CENTER_LEFT);((Region)form.getChildren().get(1)).setMinHeight(24);
        form.getChildren().stream().filter(n->n instanceof Label l&&(l.getText().equals("USERNAME")||l.getText().equals("PASSWORD"))).forEach(n->((Label)n).setStyle("-fx-text-fill:white;-fx-font-size:10px;-fx-font-weight:bold;"));
        StackPane root=new StackPane(form);root.setStyle("-fx-background-color:linear-gradient(to bottom right,#783c58,#242435 65%,#151721);");root.setPadding(new Insets(40));
        Scene scene=new Scene(root,1050,680);stage.setTitle("RentalSpace | Sign in");stage.setMinWidth(850);stage.setMinHeight(600);stage.setScene(scene);stage.show();
    }

    private void showShell(){
        shell=new BorderPane();shell.setStyle("-fx-background-color:"+BG+";");shell.setLeft(sidebar());shell.setTop(topbar());content=new StackPane();content.setPadding(new Insets(26,30,28,30));shell.setCenter(content);
        stage.setTitle("RentalSpace | Property Management");stage.setScene(new Scene(shell,1440,900));stage.setMinWidth(1100);stage.setMinHeight(720);showDashboard();
    }
    private VBox sidebar(){
        VBox side=new VBox(9);side.setPadding(new Insets(24,15,18,15));side.setPrefWidth(238);side.setStyle("-fx-background-color:#1d202b;-fx-border-color:transparent #343746 transparent transparent;");
        Label logo=new Label("◆  RENTALSPACE");logo.setStyle("-fx-text-fill:white;-fx-font-size:16px;-fx-font-weight:bold;");Label caption=new Label("PROPERTY OPERATIONS");caption.setStyle("-fx-text-fill:white;-fx-font-size:9px;-fx-font-weight:bold;");side.getChildren().addAll(logo,caption,new Region());
        List<String> allowed=new ArrayList<>();allowed.add("Overview");
        if(session.canManage())allowed.addAll(List.of("Properties","Tenants","Activity Logs"));
        else allowed.add("Activity Logs");
        allowed.add("My Profile");
        for(String item:allowed){Button b=new Button(item);Label glyph=new Label(item.equals("Overview")?"⌂":iconFor(item));glyph.setStyle("-fx-font-size:24px;-fx-text-fill:#b9bbca;");glyph.setMinWidth(28);b.setGraphic(glyph);b.setGraphicTextGap(10);b.setAlignment(Pos.CENTER_LEFT);b.setMaxWidth(Double.MAX_VALUE);b.setPrefHeight(54);b.setStyle(navStyle(false));b.setOnAction(e->navigate(item));side.getChildren().add(b);}
        Region spacer=new Region();VBox.setVgrow(spacer,Priority.ALWAYS);Label account=new Label(session.fullName()+"\n"+session.role());account.setStyle("-fx-text-fill:white;-fx-font-size:11px;");Button logout=new Button("⇥   Sign out");logout.setMaxWidth(Double.MAX_VALUE);logout.setStyle(navStyle(false));logout.setOnAction(e->{Database.log(session.username(),"LOGOUT","Signed out");session=null;showLogin();});side.getChildren().addAll(spacer,new Separator(),account,logout);return side;
    }
    private String iconFor(String s){return switch(s){case "Properties"->"▦";case "Rooms"->"▤";case "Tenants"->"♙";case "Leases"->"▣";case "Billing & Invoices"->"▧";case "Payments"->"₱";case "Utilities"->"ϟ";case "Maintenance"->"⚒";case "User Accounts"->"⚙";case "Activity Logs"->"◷";default->"◉";};}
    private String navStyle(boolean active){return "-fx-background-color:"+(active?"#6444df":"transparent")+";-fx-text-fill:"+(active?"white":"#b9bbca")+";-fx-font-size:12px;-fx-background-radius:8;-fx-padding:10 12 10 12;-fx-cursor:hand;";}
    private HBox topbar(){Label title=new Label("PROPERTY MANAGEMENT WORKSPACE");title.setStyle("-fx-text-fill:white;-fx-font-size:10px;-fx-font-weight:bold;");Region r=new Region();HBox.setHgrow(r,Priority.ALWAYS);Label user=new Label("●  "+session.fullName()+"   ▾");user.setStyle("-fx-text-fill:white;-fx-font-size:12px;");HBox bar=new HBox(title,r,user);bar.setAlignment(Pos.CENTER_LEFT);bar.setPadding(new Insets(19,30,17,30));bar.setStyle("-fx-background-color:#1b1e29;-fx-border-color:transparent transparent #343746 transparent;");return bar;}
    private void navigate(String item){activeRoomId=-1;switch(item){case "Overview"->showDashboard();case "My Profile"->showProfile();case "Properties"->showModule(properties());case "Tenants"->showModule(tenants());case "User Accounts"->showModule(users());case "Activity Logs"->showModule(logs());}}
    private void setContent(Node n){content.getChildren().setAll(n);}
    private Label pageTitle(String t,String s){Label a=new Label(t);a.setStyle("-fx-text-fill:white;-fx-font-size:25px;-fx-font-weight:bold;");Label b=new Label(s);b.setStyle("-fx-text-fill:white;-fx-font-size:12px;");return a;}
    private VBox pageHeader(String title,String subtitle,Node actions){VBox v=new VBox(5,pageTitle(title,subtitle));if(actions!=null){HBox row=new HBox(actions);row.setAlignment(Pos.CENTER_RIGHT);v.getChildren().add(row);}return v;}
    private Label metric(String value,String label,String note,String color){Label val=new Label(value);val.setStyle("-fx-text-fill:white;-fx-font-size:27px;-fx-font-weight:bold;");Label name=new Label(label);name.setStyle("-fx-text-fill:white;-fx-font-size:12px;");Label foot=new Label(note);foot.setStyle("-fx-text-fill:"+color+";-fx-font-size:10px;");VBox box=new VBox(9,name,val,foot);box.setPadding(new Insets(17));box.setStyle("-fx-background-color:"+PANEL+";-fx-background-radius:11;-fx-border-color:#343746;-fx-border-radius:11;");return val;}
    private VBox metricCard(String label,String value,String note,String color){Label a=new Label(label);a.setStyle("-fx-text-fill:white;-fx-font-size:12px;");Label b=new Label(value);b.setStyle("-fx-text-fill:white;-fx-font-size:26px;-fx-font-weight:bold;");Label c=new Label(note);c.setStyle("-fx-text-fill:"+color+";-fx-font-size:10px;");VBox v=new VBox(9,a,b,c);v.setPadding(new Insets(18));v.setStyle("-fx-background-color:"+PANEL+";-fx-background-radius:12;-fx-border-color:#343746;-fx-border-radius:12;");return v;}
    private void showDashboard(){
        String propertyFilter=session.isAdmin()?"":" WHERE owner_id="+session.id();
        int props=(int)scalar("SELECT COUNT(*) FROM properties"+propertyFilter);
        String roomJoin=session.isAdmin()?"":" JOIN properties p ON p.id=r.property_id WHERE p.owner_id="+session.id();
        int rooms=(int)scalar("SELECT COUNT(*) FROM rooms r"+roomJoin);
        int occupied=(int)scalar("SELECT COUNT(*) FROM rooms r"+(session.isAdmin()?" WHERE ":" JOIN properties p ON p.id=r.property_id WHERE p.owner_id="+session.id()+" AND ")+"r.status='Occupied'");
        int vacant=(int)scalar("SELECT COUNT(*) FROM rooms r"+(session.isAdmin()?" WHERE ":" JOIN properties p ON p.id=r.property_id WHERE p.owner_id="+session.id()+" AND ")+"r.status='Available'");
        int activeTenants=session.isTenant()?(int)scalar("SELECT COUNT(*) FROM tenants WHERE user_id=?",session.id()):(int)scalar("SELECT COUNT(DISTINCT t.id) FROM tenants t JOIN leases l ON l.tenant_id=t.id JOIN rooms r ON r.id=l.room_id JOIN properties p ON p.id=r.property_id"+(session.isAdmin()?"":" WHERE p.owner_id="+session.id()));
        String financeJoin=" FROM payments pay JOIN bills b ON b.id=pay.bill_id JOIN leases l ON l.id=b.lease_id JOIN tenants t ON t.id=l.tenant_id JOIN rooms r ON r.id=l.room_id JOIN properties p ON p.id=r.property_id WHERE strftime('%Y-%m',pay.payment_date)=?";
        if(session.isTenant())financeJoin+=" AND t.user_id="+session.id();else if(session.isOwner())financeJoin+=" AND p.owner_id="+session.id();
        double income=scalar("SELECT COALESCE(SUM(pay.amount),0)"+financeJoin,YearMonth.now().toString());
        HBox metrics=new HBox(14,metricCard("MY PROPERTIES",String.valueOf(props),session.isAdmin()?"All registered properties":"Properties in your portfolio",PURPLE),metricCard("ROOMS",occupied+" / "+rooms,vacant+" available",GREEN),metricCard(session.isTenant()?"MY ACCOUNT":"LINKED TENANTS",String.valueOf(activeTenants),session.isTenant()?"Your tenant profile":"Tenants linked to leases",PURPLE),metricCard("MONTHLY COLLECTION","₱"+money(income),"Payments recorded this month",GREEN));
        for(Node n:metrics.getChildren())HBox.setHgrow(n,Priority.ALWAYS);
        VBox mapCard=new VBox(10);mapCard.setPadding(new Insets(17));mapCard.setStyle(cardStyle());Label mapTitle=new Label("Property locations");mapTitle.setStyle(labelTitle());WebView map=new WebView();map.setPrefHeight(390);map.setMinHeight(300);map.getEngine().loadContent(mapHtml(propertyMarkers()));mapCard.getChildren().addAll(mapTitle,map);
        VBox root=new VBox(18,pageHeader("Overview dashboard","Your rental portfolio at a glance",null),metrics,mapCard);setContent(root);
    }
    private String propertyMarkers(){
        List<Map<String,Object>> rows=session.isAdmin()?Database.query("SELECT name,address,latitude,longitude FROM properties WHERE latitude IS NOT NULL AND longitude IS NOT NULL"):Database.query("SELECT name,address,latitude,longitude FROM properties WHERE owner_id=? AND latitude IS NOT NULL AND longitude IS NOT NULL",session.id());
        StringBuilder b=new StringBuilder("[");for(var r:rows){if(b.length()>1)b.append(',');b.append("{name:'").append(js(Objects.toString(r.get("name"),"Property"))).append("',address:'").append(js(Objects.toString(r.get("address"),""))).append("',lat:").append(r.get("latitude")).append(",lng:").append(r.get("longitude")).append("}");}return b.append(']').toString();
    }
    private String js(String s){return s.replace("\\","\\\\").replace("'","\\'").replace("<","\\u003c").replace("\r"," ").replace("\n"," ");}
    private String mapHtml(String markers){return """
      <!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'>
      <link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/><script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>
      <style>html,body,#map{height:100%;margin:0;background:#e5e3df} .leaflet-popup-content-wrapper{border-radius:8px}</style></head><body><div id='map'></div><script>
      L.Browser.any3d=false;L.Browser.webkit3d=false;
      const map=L.map('map',{zoomAnimation:false,fadeAnimation:false,markerZoomAnimation:false}).setView([10.3157,123.8854],13);L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,updateWhenZooming:false,keepBuffer:4,attribution:'© OpenStreetMap'}).addTo(map);
      const points=MARKERS;const esc=s=>String(s).replace(/[&<>\"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','\"':'&quot;',"'":'&#39;'}[c]));points.forEach(p=>{L.marker([p.lat,p.lng]).addTo(map).bindPopup('<b>'+esc(p.name)+'</b><br>'+esc(p.address));});
      const fitPins=()=>{map.invalidateSize({pan:false});if(points.length===1){map.setView([points[0].lat,points[0].lng],15,{animate:false});}else if(points.length>1){map.fitBounds(L.latLngBounds(points.map(p=>[p.lat,p.lng])),{padding:[35,35],maxZoom:16,animate:false});}};
      fitPins();let initialFit=true;window.addEventListener('resize',()=>{if(initialFit)fitPins();});setTimeout(()=>{fitPins();initialFit=false;},350);
      
      const repaintMap=()=>{map.invalidateSize({pan:false});map.panBy([1,0],{animate:false});map.panBy([-1,0],{animate:false});};
      map.on('zoomend',()=>{setTimeout(repaintMap,80);setTimeout(repaintMap,300);});
      window.addEventListener('resize',()=>map.invalidateSize({pan:false}));
      setTimeout(()=>map.invalidateSize({pan:false}),150);
</script></body></html>
      """.replace("MARKERS",markers);}

    private String cardStyle(){return "-fx-background-color:"+PANEL+";-fx-background-radius:12;-fx-border-color:#343746;-fx-border-radius:12;";}private String labelTitle(){return "-fx-text-fill:white;-fx-font-size:14px;-fx-font-weight:bold;";}
    private HBox progressRow(String name,int value,int total,String color){Label l=new Label(name);l.setStyle("-fx-text-fill:white;-fx-font-size:11px;");Label n=new Label(value+"  ("+(total==0?0:Math.round(value*100.0/total))+"%)");n.setStyle("-fx-text-fill:white;-fx-font-size:11px;");Region spacer=new Region();HBox.setHgrow(spacer,Priority.ALWAYS);ProgressBar p=new ProgressBar(total==0?0:(double)value/total);p.setPrefWidth(180);p.setStyle("-fx-accent:"+color+";");VBox v=new VBox(7,new HBox(l,spacer,n),p);return new HBox(v);}
    private HBox infoLine(String a,String b,String color){Label x=new Label(a);x.setStyle("-fx-text-fill:white;-fx-font-size:11px;");Region s=new Region();HBox.setHgrow(s,Priority.ALWAYS);Label y=new Label(b);y.setStyle("-fx-text-fill:"+color+";-fx-font-size:13px;-fx-font-weight:bold;");return new HBox(x,s,y);}
    private HBox alertLine(String a,String b,String color){Label x=new Label("●  "+a);x.setStyle("-fx-text-fill:"+color+";-fx-font-size:11px;-fx-font-weight:bold;");Label y=new Label(b);y.setStyle("-fx-text-fill:white;-fx-font-size:10px;");VBox v=new VBox(4,x,y);return new HBox(v);}
    private int count(String table){return (int)scalar("SELECT COUNT(*) FROM "+table);}private int countWhere(String table,String where){return (int)scalar("SELECT COUNT(*) FROM "+table+" WHERE "+where);}private double scalar(String sql,Object...args){var r=Database.query(sql,args);return r.isEmpty()?0:num(r.get(0).values().iterator().next());}private double num(Object o){return o instanceof Number n?n.doubleValue():0;}private String money(double n){return String.format(Locale.US,"%,.2f",n);}

    private record Field(String label,String key,String type){} private record Module(String title,String table,String select,List<Field> fields,boolean adminOnly){}
    private Module properties(){return new Module("Properties","properties","SELECT p.id,p.owner_id,p.name,p.address,p.description,p.latitude,p.longitude,p.status,u.full_name AS owner FROM properties p LEFT JOIN users u ON u.id=p.owner_id ORDER BY p.id",List.of(f("Property name","name"),f("Address","address"),f("Description","description"),f("Status","status")),false);}
    private Module rooms(){return new Module("Rooms","rooms","SELECT r.id,r.property_id,p.name AS property,r.room_number,r.rate,r.description,r.status FROM rooms r LEFT JOIN properties p ON p.id=r.property_id ORDER BY r.id",List.of(f("Property ID","property_id"),f("Room number","room_number"),f("Monthly rate","rate","number"),f("Room type","description"),f("Status","status")),false);}
    private Module tenants(){return new Module("Tenants","tenants","SELECT t.id,t.full_name,t.phone,t.email,t.address,t.document_ref,t.status,t.notes,p.name AS property,r.room_number FROM tenants t LEFT JOIN leases l ON l.id=(SELECT MAX(lx.id) FROM leases lx WHERE lx.tenant_id=t.id AND lx.status='Active') LEFT JOIN rooms r ON r.id=l.room_id LEFT JOIN properties p ON p.id=r.property_id ORDER BY t.id DESC",List.of(f("Full name","full_name"),f("Phone","phone"),f("Email","email"),f("Address","address"),f("Document reference","document_ref"),f("Status","status"),f("Notes","notes")),false);}
    private Module leases(){return new Module("Leases","leases","SELECT l.id,l.tenant_id,l.room_id,t.full_name AS tenant,r.room_number AS room,l.start_date,l.end_date,l.monthly_rent,l.deposit,l.status FROM leases l JOIN tenants t ON t.id=l.tenant_id JOIN rooms r ON r.id=l.room_id JOIN properties p ON p.id=r.property_id ORDER BY l.id DESC",List.of(f("Tenant ID","tenant_id"),f("Room ID","room_id"),f("Start date (YYYY-MM-DD)","start_date"),f("End date (YYYY-MM-DD)","end_date"),f("Monthly rent","monthly_rent","number"),f("Deposit","deposit","number"),f("Status","status")),false);}
    private Module bills(){return new Module("Billing & Invoices","bills","SELECT b.id,b.lease_id,t.full_name AS tenant,r.room_number AS room,b.billing_month,b.issue_date,b.due_date,b.rent,b.utilities,b.other_charges,b.manual_other_charges,b.total,b.amount_paid,b.status FROM bills b JOIN leases l ON l.id=b.lease_id JOIN tenants t ON t.id=l.tenant_id JOIN rooms r ON r.id=l.room_id JOIN properties p ON p.id=r.property_id ORDER BY b.id DESC",List.of(f("Lease ID","lease_id"),f("Billing month (YYYY-MM)","billing_month"),f("Issue date","issue_date"),f("Due date","due_date"),f("Rent","rent","number"),f("Utilities","utilities","number"),f("Other charges","other_charges","number"),f("Total","total","number"),f("Amount paid","amount_paid","number"),f("Status","status"),f("Notes","notes")),false);}
    private Module payments(){return new Module("Payments","payments","SELECT p.id,p.bill_id,t.full_name AS tenant,b.billing_month,p.payment_date,p.amount,p.method,p.reference,p.received_by FROM payments p JOIN bills b ON b.id=p.bill_id JOIN leases l ON l.id=b.lease_id JOIN tenants t ON t.id=l.tenant_id JOIN rooms r ON r.id=l.room_id JOIN properties prop ON prop.id=r.property_id ORDER BY p.id DESC",List.of(f("Bill ID","bill_id"),f("Payment date","payment_date"),f("Amount","amount","number"),f("Method","method"),f("Reference","reference"),f("Received by","received_by")),false);}
    private Module utilities(){return new Module("Utilities","utilities","SELECT u.id,u.room_id,r.room_number,u.utility_type,u.billing_month,u.previous_reading,u.current_reading,u.rate_per_unit,u.amount,u.status FROM utilities u JOIN rooms r ON r.id=u.room_id JOIN properties p ON p.id=r.property_id ORDER BY u.id DESC",List.of(f("Room ID","room_id"),f("Utility type","utility_type"),f("Billing month","billing_month"),f("Previous reading","previous_reading","number"),f("Current reading","current_reading","number"),f("Rate per unit","rate_per_unit","number"),f("Amount","amount","number"),f("Status","status")),false);}
    private Module maintenance(){return new Module("Maintenance","maintenance","SELECT m.id,m.property_id,p.name AS property,m.room_id,m.title,m.description,m.priority,m.status,m.resolved_date,m.assigned_to,m.cost FROM maintenance m JOIN properties p ON p.id=m.property_id ORDER BY m.id DESC",List.of(f("Property ID","property_id"),f("Room ID (optional)","room_id"),f("Title","title"),f("Description","description"),f("Priority","priority"),f("Status","status"),f("Resolved Date","resolved_date"),f("Assigned to","assigned_to"),f("Cost","cost","number")),false);}
    private Module users(){return new Module("User Accounts","users","SELECT id,username,full_name,email,role,status,created_at FROM users ORDER BY CASE status WHEN 'Pending' THEN 0 ELSE 1 END,id",List.of(f("Username","username"),f("Password (new users)","password_hash"),f("Full name","full_name"),f("Email","email"),f("Role (ADMIN/OWNER/TENANT)","role"),f("Status (Pending/Active/Disabled)","status")),true);}
    private Module logs(){return new Module("Activity Logs","activity_logs","SELECT id,username,action,details,created_at FROM activity_logs WHERE username='"+session.username().replace("'","''")+"' ORDER BY id DESC",List.of(),false);}
    private Field f(String label,String key){return new Field(label,key,"text");}private Field f(String label,String key,String type){return new Field(label,key,type);}

    private void showModule(Module m){
        if(m.table.equals("users")){alert("Unavailable","Login accounts are restricted to the single property owner.");return;}
        if(m.table.equals("properties")){showProperties();return;}
        if(m.table.equals("bills")&&activeRoomId>0)syncMaintenance(activeRoomId);
        TableView<Map<String,Object>> table=new TableView<>();table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);table.setPlaceholder(new Label("No records yet. Add a record to get started."));table.setStyle("-fx-background-color:"+PANEL+";-fx-control-inner-background:"+PANEL+";-fx-text-fill:white;-fx-border-color:#343746;");
        List<Map<String,Object>> rows=Database.query(activeRoomId>0?roomScopedSelect(m,activeRoomId):scopedSelect(m));Set<String> keys=new LinkedHashSet<>();if(!rows.isEmpty())keys.addAll(rows.get(0).keySet());if(m.table.equals("bills"))keys.removeAll(List.of("id","lease_id","room","manual_other_charges"));if(m.table.equals("payments"))keys.removeAll(List.of("id","bill_id"));if(m.table.equals("utilities"))keys.removeAll(List.of("id","room_id","room_number","status"));if(m.table.equals("maintenance"))keys.removeAll(List.of("id","property_id","property","room_id"));if(m.table.equals("tenants"))keys.removeAll(List.of("id","address","status","document_ref"));if(m.table.equals("activity_logs"))keys.remove("id");for(String key:keys){TableColumn<Map<String,Object>,String> col=new TableColumn<>((key.equals("resolved_date")?"Resolved Date":pretty(key)));col.setCellValueFactory(data->new javafx.beans.property.SimpleStringProperty(Objects.toString(data.getValue().get(key),"")));col.setMinWidth(90);table.getColumns().add(col);}table.setItems(FXCollections.observableArrayList(rows));
        Button refresh=secondary("↻  Refresh");refresh.setOnAction(e->{try{refreshCalculations();showModule(m);}catch(Exception ex){alert("Refresh failed",rootMessage(ex));}});HBox actions=new HBox(8);actions.setAlignment(Pos.CENTER_RIGHT);actions.getChildren().add(refresh);
        if(m.table.equals("properties")){Button add=primary("＋  Add Property");add.setOnAction(e->propertyDialog(null));Button open=secondary("Open Selected");open.setOnAction(e->{var r=table.getSelectionModel().getSelectedItem();if(r==null){alert("Select a property","Choose a property first.");return;}openProperty((int)num(r.get("id")));});actions.getChildren().addAll(add,open);table.setRowFactory(tv->{TableRow<Map<String,Object>> row=new TableRow<>();row.setOnMouseClicked(ev->{if(!row.isEmpty()&&ev.getClickCount()==2)openProperty((int)num(row.getItem().get("id")));});return row;});}
        else if(!m.table.equals("activity_logs")&&!m.table.equals("tenants")&&!session.isTenant()){Button add=primary("＋  Add Record");add.setOnAction(e->editDialog(m,null));actions.getChildren().add(add);}
        if(m.table.equals("bills")&&!session.isTenant()){Button payment=secondary("Record Payment");payment.setOnAction(e->recordPayment());actions.getChildren().add(0,payment);}

        if(!session.isTenant()&&!m.table.equals("activity_logs")&&!m.table.equals("properties")&&!m.table.equals("users")){Button edit=secondary("Edit Selected");edit.setOnAction(e->{var r=table.getSelectionModel().getSelectedItem();if(r==null){alert("Select a record","Choose a row to edit.");return;}editDialog(m,r);});Button del=danger("Delete Selected");del.setOnAction(e->{var r=table.getSelectionModel().getSelectedItem();if(r==null){alert("Select a record","Choose a row to delete.");return;}if(confirm("Delete record","This action cannot be undone. Continue?")){Database.update("DELETE FROM "+m.table+" WHERE id=?",r.get("id"));if(m.table.equals("utilities")){syncUtilities(activeRoomId);syncPayments(activeRoomId);}if(m.table.equals("payments"))syncPayments(activeRoomId);if(m.table.equals("maintenance"))syncMaintenance(activeRoomId);Database.log(session.username(),"DELETE",m.title+" #"+r.get("id"));showModule(m);}});actions.getChildren().addAll(edit,del);}
        if(m.table.equals("properties")){Button edit=secondary("Edit Selected");edit.setOnAction(e->{var r=table.getSelectionModel().getSelectedItem();if(r==null){alert("Select a property","Choose a property first.");return;}propertyDialog(r);});Button del=danger("Delete Selected");del.setOnAction(e->{var r=table.getSelectionModel().getSelectedItem();if(r!=null&&confirm("Delete property","Delete this property and its rooms? Related leases may prevent deletion.")){try{Database.update("DELETE FROM properties WHERE id=?"+(session.isAdmin()?"":" AND owner_id=?"),session.isAdmin()?new Object[]{r.get("id")}:new Object[]{r.get("id"),session.id()});Database.log(session.username(),"PROPERTY_DELETED","Property #"+r.get("id"));showModule(m);}catch(Exception ex){alert("Could not delete property",ex.getMessage());}}});actions.getChildren().addAll(edit,del);}
        if(activeRoomId>0){Button backRoom=secondary("← Back To Room");backRoom.setOnAction(e->openRoom(activeRoomId));actions.getChildren().add(0,backRoom);}
        VBox root=new VBox(17,pageHeader(activeRoomId>0?m.title+" of room "+roomNumber():m.title,activeRoomId>0?roomSubtitle():moduleSubtitle(m),null),actions,table);VBox.setVgrow(table,Priority.ALWAYS);setContent(root);
    }
    private String scopedSelect(Module m){
        String q=m.select;if(session.isAdmin())return q;
        String condition=switch(m.table){
            case "properties" -> "p.owner_id="+session.id();
            case "rooms" -> "p.owner_id="+session.id();
            case "tenants" -> session.isTenant()?"t.user_id="+session.id():"EXISTS (SELECT 1 FROM leases lx JOIN rooms rx ON rx.id=lx.room_id JOIN properties px ON px.id=rx.property_id WHERE lx.tenant_id=t.id AND px.owner_id="+session.id()+")";
            case "leases" -> session.isTenant()?"t.user_id="+session.id():"p.owner_id="+session.id();
            case "bills" -> session.isTenant()?"t.user_id="+session.id():"p.owner_id="+session.id();
            case "payments" -> session.isTenant()?"t.user_id="+session.id():"prop.owner_id="+session.id();
            case "utilities" -> "p.owner_id="+session.id();
            case "maintenance" -> "p.owner_id="+session.id();
            case "activity_logs" -> "username='"+session.username().replace("'","''")+"'";
            default -> "1=0";
        };
        int order=q.toUpperCase(Locale.ROOT).lastIndexOf(" ORDER BY ");if(order<0)return q+" WHERE "+condition;
        String base=q.substring(0,order),tail=q.substring(order);return base+(base.toUpperCase(Locale.ROOT).contains(" WHERE ")?" AND ":" WHERE ")+condition+tail;
    }
    private String moduleSubtitle(Module m){return switch(m.table){case "properties"->"Register and monitor multiple rental properties.";case "rooms"->"Manage room rates, assignments, availability, and status.";case "tenants"->"Maintain tenant profiles, contact details, documents, and status.";case "leases"->"Track room assignments, rental terms, deposits, and lease expiry.";case "bills"->"Generate invoices, manage charges, and monitor balances.";case "payments"->"Review payment transactions and references.";case "utilities"->"Record meter readings and calculate utility charges.";case "maintenance"->"Track maintenance requests, priority, progress, and costs.";case "users"->"Manage login accounts, roles, and account status.";default->"Review recorded system activities.";};}
    private String pretty(String s){String out=s.replace('_',' ');return out.substring(0,1).toUpperCase()+out.substring(1);}
    private void propertyDialog(Map<String,Object> existing){
        Dialog<ButtonType> d=new Dialog<>();d.setTitle(existing==null?"Add property":"Edit property");
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        TextField name=new TextField(existing==null?"":Objects.toString(existing.get("name"),""));
        TextField address=new TextField(existing==null?"":Objects.toString(existing.get("address"),""));
        TextField description=new TextField(existing==null?"":Objects.toString(existing.get("description"),""));
        double[] selectedCoordinates={existing==null||existing.get("latitude")==null?10.3157:num(existing.get("latitude")),existing==null||existing.get("longitude")==null?123.8854:num(existing.get("longitude"))};
        boolean[] hasSelectedCoordinates={existing!=null&&existing.get("latitude")!=null&&existing.get("longitude")!=null};
        int currentRoomCount=existing==null?1:(int)scalar("SELECT COUNT(*) FROM rooms WHERE property_id=?",existing.get("id"));
        TextField roomCount=new TextField(String.valueOf(currentRoomCount));
        styleInput(roomCount);roomCount.setPromptText("Number of rooms");
        if(existing!=null)roomCount.setDisable(true);
        for(TextField t:List.of(name,address,description))styleInput(t);
        ComboBox<String> status=new ComboBox<>(FXCollections.observableArrayList("Active","Inactive","Maintenance"));
        status.setValue(existing==null?"Active":Objects.toString(existing.get("status"),"Active"));
        Button pin=secondary("Pick On Map");
        pin.setOnAction(e->{double[] point=mapPicker(selectedCoordinates[0],selectedCoordinates[1]);
            if(point!=null){selectedCoordinates[0]=point[0];selectedCoordinates[1]=point[1];hasSelectedCoordinates[0]=true;}});
        GridPane g=new GridPane();g.setHgap(10);g.setVgap(9);g.setPadding(new Insets(18));int r=0;
        g.add(new Label("Property name"),0,r);g.add(name,1,r++);
        g.add(new Label("Address"),0,r);g.add(address,1,r++);
        g.add(new Label("Description"),0,r);g.add(description,1,r++);
        g.add(new Label("Number of rooms"),0,r);g.add(roomCount,1,r++);
        g.add(pin,1,r++);
        g.add(new Label("Status"),0,r);g.add(status,1,r++);
        d.getDialogPane().setContent(g);stylePopup(d);
        var result=d.showAndWait();if(result.isEmpty()||result.get()!=ButtonType.OK)return;
        try{
            if(name.getText().isBlank())throw new IllegalArgumentException("Property name is required.");
            int requestedRooms;
            try{requestedRooms=Integer.parseInt(roomCount.getText().trim());}
            catch(NumberFormatException ex){throw new IllegalArgumentException("Enter a whole number for the room count.");}
            if(existing==null&&(requestedRooms<1||requestedRooms>500))throw new IllegalArgumentException("A property must have between 1 and 500 rooms.");
            Double latitude=hasSelectedCoordinates[0]?selectedCoordinates[0]:(existing!=null&&existing.get("latitude")!=null?num(existing.get("latitude")):null);
            Double longitude=hasSelectedCoordinates[0]?selectedCoordinates[1]:(existing!=null&&existing.get("longitude")!=null?num(existing.get("longitude")):null);
            if(latitude!=null&&(!Double.isFinite(latitude)||!Double.isFinite(longitude)||latitude < -90||latitude > 90||longitude < -180||longitude > 180))
                throw new IllegalArgumentException("The selected map location is invalid. Please pick a location again.");
            long ownerId=session.id();
            if(existing==null){
                long newPropertyId=Database.insert("INSERT INTO properties(owner_id,name,address,description,latitude,longitude,status) VALUES(?,?,?,?,?,?,?)",
                    ownerId,name.getText().trim(),address.getText().trim(),description.getText().trim(),latitude,longitude,status.getValue());
                for(int roomNumber=1;roomNumber<=requestedRooms;roomNumber++){
                    String label=String.valueOf(roomNumber);
                    Database.insert("INSERT INTO rooms(property_id,room_number,rate,description,status) VALUES(?,?,0,?,'Vacant')",newPropertyId,label,"");
                }
             }else{
                int changed=Database.update("UPDATE properties SET owner_id=?,name=?,address=?,description=?,latitude=?,longitude=?,status=? WHERE id=? AND owner_id=?",
                    ownerId,name.getText().trim(),address.getText().trim(),description.getText().trim(),latitude,longitude,status.getValue(),existing.get("id"),session.id());
                if(changed==0)throw new IllegalStateException("The property could not be found or is no longer accessible.");
            }
            Database.log(session.username(),existing==null?"PROPERTY_CREATED":"PROPERTY_UPDATED",name.getText());
            if(existing!=null&&selectedPropertyId==(int)num(existing.get("id")))openProperty(selectedPropertyId);else showModule(properties());
         }catch(Exception ex){alert("Could not save property",rootMessage(ex));}
    }
    private double[] mapPicker(double latitude,double longitude){
        Dialog<double[]> d=new Dialog<>();
        d.setTitle("Choose property location");
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        WebView view=new WebView();
        view.setPrefSize(760,500);
        Button ok=(Button)d.getDialogPane().lookupButton(ButtonType.OK);
        ok.setDisable(true);
        String html = """
            <!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'>
            <link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'>
            <script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>
            <style>html,body,#map{height:100%;margin:0;background:#e5e3df}</style></head><body><div id='map'></div>
            <script>
            const initial=[LAT,LNG];
            L.Browser.any3d=false;L.Browser.webkit3d=false;
      const map=L.map('map',{zoomAnimation:false,fadeAnimation:false,markerZoomAnimation:false}).setView(initial,13);
            L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,updateWhenZooming:false,keepBuffer:4,attribution:'© OpenStreetMap'}).addTo(map);
            let selectedPoint=initial;
            const marker=L.marker(initial).addTo(map);
            map.on('click',e=>{selectedPoint=[e.latlng.lat,e.latlng.lng];marker.setLatLng(e.latlng);});
            window.getSelectedPoint=()=>selectedPoint;
            window.mapReady=true;
            
      const repaintMap=()=>{map.invalidateSize({pan:false});map.panBy([1,0],{animate:false});map.panBy([-1,0],{animate:false});};
      map.on('zoomend',()=>{setTimeout(repaintMap,80);setTimeout(repaintMap,300);});
      window.addEventListener('resize',()=>map.invalidateSize({pan:false}));
      setTimeout(()=>map.invalidateSize({pan:false}),150);
</script></body></html>
            """.replace("LAT",String.format(Locale.US,"%.7f",latitude)).replace("LNG",String.format(Locale.US,"%.7f",longitude));
        view.getEngine().getLoadWorker().stateProperty().addListener((obs,oldState,newState)->{
            if(newState==javafx.concurrent.Worker.State.SUCCEEDED){
                try{
                    Object ready=view.getEngine().executeScript("window.mapReady === true");
                    ok.setDisable(!Boolean.TRUE.equals(ready));
                }catch(Exception ignored){ ok.setDisable(true); }
            }else if(newState==javafx.concurrent.Worker.State.FAILED){
                ok.setDisable(true);
            }
        });
        view.getEngine().loadContent(html);
        d.getDialogPane().setContent(view);
        stylePopup(d);
        d.setResultConverter(bt->{
            if(bt!=ButtonType.OK)return null;
            try{
                Object result=view.getEngine().executeScript("JSON.stringify(window.getSelectedPoint())");
                if(result==null)return null;
                String[] xy=result.toString().replace("[","").replace("]","").split(",");
                if(xy.length!=2)return null;
                double lat=Double.parseDouble(xy[0].trim()),lng=Double.parseDouble(xy[1].trim());
                if(!Double.isFinite(lat)||!Double.isFinite(lng)||lat < -90||lat > 90||lng < -180||lng > 180)return null;
                return new double[]{lat,lng};
            }catch(Exception ex){return null;}
        });
        return d.showAndWait().orElse(null);
    }

    private void showProperties(){
        selectedPropertyId=-1;selectedPropertyName="";activeRoomId=-1;
        List<Map<String,Object>> rows=Database.query(scopedSelect(properties()));
        FlowPane cards=new FlowPane(14,14);cards.setPrefWrapLength(1000);
        for(var p:rows){
            String name=Objects.toString(p.get("name"),"Property");
            Button card=new Button();card.setGraphic(null);card.setText("");
            VBox body=new VBox(9);body.setPadding(new Insets(16));body.setPrefWidth(285);body.setMinHeight(150);body.setStyle(cardStyle()+"-fx-cursor:hand;");
            Label title=new Label(name);title.setStyle("-fx-text-fill:white;-fx-font-size:16px;-fx-font-weight:bold;");
            Label address=new Label(Objects.toString(p.get("address"),"No address"));address.setWrapText(true);address.setStyle("-fx-text-fill:white;-fx-font-size:11px;");
            Label description=new Label(Objects.toString(p.get("description"),"No description"));description.setWrapText(true);description.setStyle("-fx-text-fill:white;-fx-font-size:11px;");
            Label status=new Label(Objects.toString(p.get("status"),"Active"));status.setStyle("-fx-text-fill:"+(statusText(p).equalsIgnoreCase("Active")?GREEN:RED)+";-fx-font-weight:bold;-fx-font-size:11px;");
            body.getChildren().addAll(title,address,description,status);body.setStyle("-fx-cursor:hand;");
            card.setGraphic(body);card.setMaxWidth(Double.MAX_VALUE);card.setStyle("-fx-background-color:transparent;-fx-padding:0;-fx-cursor:hand;");
            card.setOnAction(e->openProperty((int)num(p.get("id"))));
            Button edit=propertyIcon(false);edit.setOnAction(e->propertyDialog(p));
            Button trash=propertyIcon(true);trash.setOnAction(e->deleteProperty(p));
            HBox tools=new HBox(4,edit,trash);tools.setAlignment(Pos.CENTER_RIGHT);tools.setPadding(new Insets(0,12,10,12));
            VBox tile=new VBox(0,card,tools);tile.setStyle(cardStyle());tile.setPrefWidth(285);
            cards.getChildren().add(tile);
        }
        Button add=primary("＋ Add Property");add.setOnAction(e->propertyDialog(null));
        VBox root=new VBox(17,pageHeader("Properties","Select a property to manage its rooms and operations.",null),new HBox(add),cards);
        ScrollPane scroll=new ScrollPane(root);scroll.setFitToWidth(true);scroll.setStyle("-fx-background:transparent;-fx-background-color:transparent;");setContent(scroll);
    }
    private Button propertyIcon(boolean trash){
        Button button=trash?danger(""):secondary("");
        javafx.scene.shape.SVGPath icon=new javafx.scene.shape.SVGPath();
        icon.setContent(trash?"M3 6 H21 M8 6 V3 H16 V6 M5 6 L6 21 H18 L19 6 M10 10 V17 M14 10 V17":"M4 16 L16 4 L20 8 L8 20 L3 21 Z M13 7 L17 11");
        icon.setFill(Color.TRANSPARENT);icon.setStroke(Color.web(trash?"#ff9db1":"#ffffff"));icon.setStrokeWidth(1.8);icon.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);icon.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        icon.getTransforms().add(new javafx.scene.transform.Scale(0.5,0.5));
        button.setStyle(button.getStyle().replace("-fx-padding:9 13;","-fx-padding:4.5 6.5;"));
        button.setGraphic(new javafx.scene.Group(icon));String label=trash?"Delete property":"Edit property";button.setAccessibleText(label);button.setTooltip(new Tooltip(label));return button;
    }
    private void deleteProperty(Map<String,Object> property){
        int id=(int)num(property.get("id"));String name=Objects.toString(property.get("name"),"Property");
        if(!confirm("Delete property","Delete "+name+" and its rooms, leases, invoices, payments, utilities and maintenance records? Tenant profiles will be retained. This cannot be undone."))return;
        try{Database.deleteProperty(id,session.id());Database.log(session.username(),"PROPERTY_DELETED",name);showProperties();}
        catch(Exception ex){alert("Could not delete property",rootMessage(ex));}
    }
    private String statusText(Map<String,Object> row){return Objects.toString(row.get("status"),"Active");}

    private void openProperty(int id){
        activeRoomId=-1;
        var rows=Database.query("SELECT * FROM properties WHERE id=? AND owner_id=?",id,session.id());
        if(rows.isEmpty()){alert("Property unavailable","You do not have access to this property.");return;}
        var property=rows.get(0);selectedPropertyId=id;selectedPropertyName=Objects.toString(property.get("name"),"Property");
        String sql="SELECT r.id,r.room_number,CASE WHEN EXISTS(SELECT 1 FROM leases l WHERE l.room_id=r.id AND l.status='Active') THEN 'Occupied' ELSE 'Vacant' END AS status,COALESCE((SELECT t.full_name FROM leases l JOIN tenants t ON t.id=l.tenant_id WHERE l.room_id=r.id AND l.status='Active' ORDER BY l.id DESC LIMIT 1),'Add Tenant') AS tenant FROM rooms r WHERE r.property_id=? ORDER BY CAST(r.room_number AS INTEGER), r.room_number";
        List<Map<String,Object>> roomRows=Database.query(sql,id);
        TableView<Map<String,Object>> table=new TableView<>();table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);table.setPlaceholder(new Label("No rooms in this property."));table.setStyle("-fx-background-color:"+PANEL+";-fx-control-inner-background:"+PANEL+";-fx-text-fill:white;");
        for(String key:List.of("room_number","status","tenant")){TableColumn<Map<String,Object>,String> c=new TableColumn<>(key.equals("tenant")?"Tenant":(key.equals("resolved_date")?"Resolved Date":pretty(key)));c.setCellValueFactory(x->new javafx.beans.property.SimpleStringProperty(Objects.toString(x.getValue().get(key),"")));if(key.equals("room_number")){c.setComparator((a,b)->{try{return new java.math.BigInteger(a.trim()).compareTo(new java.math.BigInteger(b.trim()));}catch(NumberFormatException ex){boolean an=a.trim().matches("[0-9]+"),bn=b.trim().matches("[0-9]+");return an!=bn?(an?-1:1):a.compareToIgnoreCase(b);}});c.setSortType(TableColumn.SortType.ASCENDING);}table.getColumns().add(c);if(key.equals("room_number"))table.getSortOrder().add(c);}
        table.setItems(FXCollections.observableArrayList(roomRows));
        table.setRowFactory(tv->{TableRow<Map<String,Object>> row=new TableRow<>();row.setOnMouseClicked(ev->{if(!row.isEmpty()&&ev.getClickCount()==2)openRoom((int)num(row.getItem().get("id")));});return row;});
        Button back=secondary("← Properties");back.setOnAction(e->showModule(properties()));
        Button openRoom=secondary("Open Room Info");openRoom.setOnAction(e->{
            var r=table.getSelectionModel().getSelectedItem();
            if(r==null){alert("Select a room","Choose a room first.");return;}
            openRoom((int)num(r.get("id")));
        });
        Button del=danger("Delete Room");del.setOnAction(e->{
            var r=table.getSelectionModel().getSelectedItem();
            if(r==null){alert("Select a room","Select a room in the table before deleting it.");return;}
            if(!confirm("Delete room","Delete room "+Objects.toString(r.get("room_number"),"")+"? This cannot be undone."))return;
            try{
                Object roomId=r.get("id");
                int linked=(int)scalar("SELECT (SELECT COUNT(*) FROM leases WHERE room_id=?)+(SELECT COUNT(*) FROM utilities WHERE room_id=?)+(SELECT COUNT(*) FROM maintenance WHERE room_id=?)",roomId,roomId,roomId);
                if(linked>0){
                    alert("Room cannot be deleted","This room has "+linked+" linked lease, utility, or maintenance record(s). Keep the room to preserve its history. End its lease or update its status instead.");
                    return;
                }
                int changed=Database.update("DELETE FROM rooms WHERE id=? AND property_id=?",roomId,id);
                if(changed==0)throw new IllegalStateException("The selected room was not found in this property.");
                Database.log(session.username(),"ROOM_DELETED","Property #"+id+" · room "+r.get("room_number"));
                openProperty(id);
            }catch(Exception ex){alert("Could not delete room",rootMessage(ex));}
        });
        Label mapTitle=new Label("Property location");mapTitle.setStyle(labelTitle());
        WebView map=new WebView();map.setPrefHeight(265);map.setMinHeight(220);map.getEngine().loadContent(propertyMapHtml(num(property.get("latitude")),num(property.get("longitude")),property.get("latitude")!=null));
        int occupied=(int)scalar("SELECT COUNT(*) FROM rooms r WHERE r.property_id=? AND EXISTS(SELECT 1 FROM leases l WHERE l.room_id=r.id AND l.status='Active')",id);
        int total=roomRows.size(),vacant=total-occupied;
        javafx.scene.chart.PieChart chart=new javafx.scene.chart.PieChart(FXCollections.observableArrayList(new javafx.scene.chart.PieChart.Data("Occupied ("+occupied+")",occupied),new javafx.scene.chart.PieChart.Data("Vacant ("+vacant+")",vacant)));
        chart.setTitle("Room occupancy");chart.setLegendVisible(true);chart.setLabelsVisible(true);chart.setPrefHeight(265);chart.setStyle("-fx-background-color:transparent;-fx-text-fill:white;");
        Platform.runLater(()->{chart.applyCss();Node titleNode=chart.lookup(".chart-title");if(titleNode instanceof Label label)label.setStyle("-fx-text-fill:white;");for(Node n:chart.lookupAll(".chart-legend-item")){if(n instanceof Label label)label.setStyle("-fx-text-fill:black;");}for(Node n:chart.lookupAll(".chart-pie-label")){if(n instanceof javafx.scene.text.Text text&&!text.fillProperty().isBound())text.setFill(Color.WHITE);}});
        HBox visualRow=new HBox(14);VBox mapBox=new VBox(8,mapTitle,map);mapBox.setPadding(new Insets(14));mapBox.setStyle(cardStyle());HBox.setHgrow(mapBox,Priority.ALWAYS);VBox chartBox=new VBox(chart);chartBox.setPadding(new Insets(8));chartBox.setStyle(cardStyle());chartBox.setPrefWidth(330);visualRow.getChildren().addAll(mapBox,chartBox);
        Label roomTitle=new Label("Rooms in "+selectedPropertyName);roomTitle.setStyle(labelTitle());
        FlowPane actions=new FlowPane(8,8,back,openRoom,del);
        actions.setPrefWrapLength(1050);
        VBox root=new VBox(14,pageHeader(selectedPropertyName,Objects.toString(property.get("address"),""),null),visualRow,roomTitle,actions,table);VBox.setVgrow(table,Priority.ALWAYS);setContent(root);
    }
    private void editMapPin(Map<String,Object> property){
        int propertyId=(int)num(property.get("id"));
        double lat=property.get("latitude")==null?10.3157:num(property.get("latitude"));
        double lng=property.get("longitude")==null?123.8854:num(property.get("longitude"));
        double[] point=mapPicker(lat,lng);
        if(point==null)return;
        try{
            int changed=Database.update("UPDATE properties SET latitude=?,longitude=? WHERE id=? AND owner_id=?",
                point[0],point[1],propertyId,session.id());
            if(changed==0)throw new IllegalStateException("The property could not be found or is no longer accessible.");
            Database.log(session.username(),"PROPERTY_PIN_UPDATED",
                "Property #"+propertyId+" coordinates updated to "+point[0]+", "+point[1]);
            openProperty(propertyId);
        }catch(Exception ex){
            alert("Could not update map pin",rootMessage(ex));
        }
    }

    private String propertyMapHtml(double lat,double lng,boolean hasPin){
        if(!hasPin){lat=10.3157;lng=123.8854;}
        return """
          <!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'>
          <link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/><script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>
          <style>html,body,#map{height:100%;margin:0;background:#e5e3df}</style></head><body><div id='map'></div><script>
          L.Browser.any3d=false;L.Browser.webkit3d=false;
      const map=L.map('map',{zoomAnimation:false,fadeAnimation:false,markerZoomAnimation:false}).setView([LAT,LNG],15);L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,updateWhenZooming:false,keepBuffer:4,attribution:'© OpenStreetMap'}).addTo(map);L.marker([LAT,LNG]).addTo(map);
          
      const repaintMap=()=>{map.invalidateSize({pan:false});map.panBy([1,0],{animate:false});map.panBy([-1,0],{animate:false});};
      map.on('zoomend',()=>{setTimeout(repaintMap,80);setTimeout(repaintMap,300);});
      window.addEventListener('resize',()=>map.invalidateSize({pan:false}));
      setTimeout(()=>map.invalidateSize({pan:false}),150);
</script></body></html>
          """.replace("LAT",String.format(Locale.US,"%.7f",lat)).replace("LNG",String.format(Locale.US,"%.7f",lng));
    }
    private void openRoom(int roomId){
        var found=Database.query("SELECT r.id,r.property_id,r.room_number,r.rate,r.description,r.status,p.name AS property_name,CASE WHEN EXISTS(SELECT 1 FROM leases l WHERE l.room_id=r.id AND l.status='Active') THEN 'Occupied' ELSE 'Vacant' END AS occupancy,(SELECT t.id FROM leases l JOIN tenants t ON t.id=l.tenant_id WHERE l.room_id=r.id AND l.status='Active' ORDER BY l.id DESC LIMIT 1) AS tenant_id,(SELECT t.full_name FROM leases l JOIN tenants t ON t.id=l.tenant_id WHERE l.room_id=r.id AND l.status='Active' ORDER BY l.id DESC LIMIT 1) AS tenant_name FROM rooms r JOIN properties p ON p.id=r.property_id WHERE r.id=? AND p.owner_id=?",roomId,session.id());
        if(found.isEmpty()){alert("Room unavailable","This room could not be found.");return;}
        var room=found.get(0);activeRoomId=roomId;int propertyId=(int)num(room.get("property_id"));
        Button back=secondary("← "+Objects.toString(room.get("property_name"),"Property"));back.setOnAction(e->openProperty(propertyId));
        Button edit=secondary("Edit Room");edit.setOnAction(e->roomDialog(propertyId,room));
        Button tenantAction=primary(room.get("tenant_id")==null?"＋ Add Tenant":"Change Tenant");
         tenantAction.setOnAction(e->{if(room.get("tenant_id")==null)addTenantToRoom(roomId);else assignTenant(roomId,propertyId);});
        Button removeTenant=secondary("Remove Tenant");removeTenant.setDisable(room.get("tenant_id")==null);removeTenant.setOnAction(e->{if(confirm("Remove tenant","End the active lease and mark this room vacant?")){Database.update("UPDATE leases SET status='Ended',end_date=? WHERE room_id=? AND status='Active'",LocalDate.now().toString(),roomId);Database.update("UPDATE rooms SET status='Vacant' WHERE id=?",roomId);openRoom(roomId);}});
        Label info=new Label("Room "+room.get("room_number")+"   ·   "+room.get("occupancy")+"   ·   ₱"+money(num(room.get("rate")))+"/month");info.setStyle("-fx-text-fill:white;-fx-font-size:13px;");
        Label roomType=new Label("Room type: "+Objects.toString(room.get("description"),"Not specified"));roomType.setStyle("-fx-text-fill:white;-fx-font-size:13px;");
        Label tenant=new Label("Tenant: "+Objects.toString(room.get("tenant_name"),"None — add tenant"));tenant.setStyle("-fx-text-fill:white;-fx-font-size:12px;");
        HBox topActions=new HBox(8,back,edit,tenantAction,removeTenant);
        GridPane modules=new GridPane();modules.setHgap(12);modules.setVgap(12);
        String[] names={"Billing & Invoices","Payments","Utilities","Maintenance"};
        for(int i=0;i<names.length;i++){String name=names[i];Button b=primary(name);b.setMaxWidth(Double.MAX_VALUE);b.setPrefHeight(64);b.setOnAction(e->{Module m=switch(name){case "Billing & Invoices"->bills();case "Payments"->payments();case "Utilities"->utilities();default->maintenance();};showRoomModule(m,roomId);});modules.add(b,i%2,i/2);GridPane.setHgrow(b,Priority.ALWAYS);}
        Label servicesTitle=new Label("Room services");servicesTitle.setStyle(labelTitle());
        VBox root=new VBox(16,pageHeader("Room "+room.get("room_number"),Objects.toString(room.get("property_name"),"Property")+" · Room information",null),topActions,info,roomType,tenant,servicesTitle,modules);
        setContent(root);
    }
    private void showRoomModule(Module m,int roomId){activeRoomId=roomId;showModule(m);}
    private String roomScopedSelect(Module m,int roomId){
        String q=scopedSelect(m);
        String condition=switch(m.table){
            case "bills" -> "r.id="+roomId;
            case "payments" -> "r.id="+roomId;
            case "utilities" -> "u.room_id="+roomId;
            case "maintenance" -> "m.room_id="+roomId;
            default -> "1=0";
        };
        int order=q.toUpperCase(Locale.ROOT).lastIndexOf(" ORDER BY ");
        String base=order<0?q:q.substring(0,order),tail=order<0?"":q.substring(order);
        return base+(base.toUpperCase(Locale.ROOT).contains(" WHERE ")?" AND ":" WHERE ")+condition+tail;
    }
    private void addTenantToRoom(int roomId){
        Dialog<ButtonType> d=new Dialog<>();d.setTitle("Add tenant to this room");
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        TextField fullName=new TextField(),phone=new TextField(),email=new TextField(),start=new TextField(LocalDate.now().toString());
        fullName.setPromptText("Full name");phone.setPromptText("Phone");email.setPromptText("Email");
        for(TextField f:List.of(fullName,phone,email,start))styleInput(f);
        GridPane g=new GridPane();g.setHgap(10);g.setVgap(9);g.setPadding(new Insets(18));
        g.addRow(0,new Label("Full name"),fullName);g.addRow(1,new Label("Phone"),phone);g.addRow(2,new Label("Email"),email);
        g.addRow(3,new Label("Lease start (YYYY-MM-DD)"),start);
        d.getDialogPane().setContent(g);stylePopup(d);
        if(d.showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK)return;
        try{
            if(fullName.getText().isBlank())throw new IllegalArgumentException("Tenant name is required.");
            LocalDate.parse(start.getText().trim());
            var roomRows=Database.query("SELECT rate FROM rooms WHERE id=?",roomId);
            if(roomRows.isEmpty())throw new IllegalArgumentException("Room no longer exists.");
            long tenantId=Database.insert("INSERT INTO tenants(full_name,phone,email,address,document_ref,status) VALUES(?,?,?,?,?,'Active')",
                fullName.getText().trim(),phone.getText().trim(),email.getText().trim(),"","");
            Database.update("UPDATE leases SET status='Ended',end_date=? WHERE room_id=? AND status='Active'",LocalDate.now().toString(),roomId);
            Database.insert("INSERT INTO leases(tenant_id,room_id,start_date,monthly_rent,deposit,status) VALUES(?,?,?,?,0,'Active')",
                tenantId,roomId,start.getText().trim(),roomRows.get(0).get("rate"));
            Database.update("UPDATE rooms SET status='Occupied' WHERE id=?",roomId);
            Database.log(session.username(),"TENANT_ASSIGNED","Room #"+roomId+" assigned to "+fullName.getText().trim());
            openRoom(roomId);
        }catch(Exception ex){alert("Could not add tenant",ex.getMessage());}
    }

    private void assignTenant(int roomId,int propertyId){
        List<Map<String,Object>> tenants=Database.query("SELECT id,full_name FROM tenants ORDER BY full_name");
        if(tenants.isEmpty()){addTenantToRoom(roomId);return;}
        Dialog<ButtonType> d=new Dialog<>();d.setTitle("Assign tenant to room");d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        ComboBox<Map<String,Object>> choice=new ComboBox<>(FXCollections.observableArrayList(tenants));choice.setMaxWidth(Double.MAX_VALUE);choice.setCellFactory(v->tenantCell());choice.setButtonCell(tenantCell());choice.setValue(tenants.get(0));
        TextField start=new TextField(LocalDate.now().toString());styleInput(start);
        GridPane g=new GridPane();g.setHgap(10);g.setVgap(10);g.setPadding(new Insets(18));g.addRow(0,new Label("Tenant"),choice);g.addRow(1,new Label("Lease start (YYYY-MM-DD)"),start);d.getDialogPane().setContent(g);stylePopup(d);
        if(d.showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK)return;
        try{LocalDate.parse(start.getText().trim());var r=Database.query("SELECT rate FROM rooms WHERE id=?",roomId).get(0);
            Database.update("UPDATE leases SET status='Ended',end_date=? WHERE room_id=? AND status='Active'",LocalDate.now().toString(),roomId);
            Database.insert("INSERT INTO leases(tenant_id,room_id,start_date,monthly_rent,deposit,status) VALUES(?,?,?,?,0,'Active')",choice.getValue().get("id"),roomId,start.getText().trim(),r.get("rate"));
            Database.update("UPDATE rooms SET status='Occupied' WHERE id=?",roomId);Database.log(session.username(),"TENANT_ASSIGNED","Room #"+roomId+" assigned to "+choice.getValue().get("full_name"));openRoom(roomId);
        }catch(Exception ex){alert("Could not assign tenant",ex.getMessage());}
    }
    private ListCell<Map<String,Object>> tenantCell(){return new ListCell<>(){@Override protected void updateItem(Map<String,Object> item,boolean empty){super.updateItem(item,empty);setText(empty||item==null?null:Objects.toString(item.get("full_name"),""));}};}

    private void roomDialog(int propertyId,Map<String,Object> existing){
        Dialog<ButtonType> d=new Dialog<>(); d.setTitle("Edit room");
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        TextField number=new TextField(Objects.toString(existing.get("room_number"),"")); styleInput(number);
        Map<String,Double> types=new LinkedHashMap<>();
        for(var t:Database.query("SELECT name,rate FROM room_types WHERE property_id=? ORDER BY name",propertyId)) types.put(t.get("name").toString(),num(t.get("rate")));
        String addType="＋ Add room type";
        ComboBox<String> choice=new ComboBox<>(); choice.getItems().addAll(types.keySet()); choice.getItems().add(addType);
        String old=Objects.toString(existing.get("description"),""); if(types.containsKey(old))choice.setValue(old);
        TextField name=new TextField(), rate=new TextField(); styleInput(name);styleInput(rate);
        name.setPromptText("New room type");rate.setPromptText("Monthly rate");
        Label newNameLabel=new Label("New room type");
        VBox newType=new VBox(8,newNameLabel,name,new Label("Monthly rate (applies to all rooms of this type)"),rate);
        name.visibleProperty().bind(choice.valueProperty().isEqualTo(addType));name.managedProperty().bind(name.visibleProperty());newNameLabel.visibleProperty().bind(name.visibleProperty());newNameLabel.managedProperty().bind(name.visibleProperty());
        rate.setText(types.containsKey(old)?String.valueOf(types.get(old)):"");rate.setDisable(choice.getValue()==null);
        choice.valueProperty().addListener((obs,previous,selected)->{rate.setDisable(selected==null);rate.setText(types.containsKey(selected)?String.valueOf(types.get(selected)):"");});
        GridPane g=new GridPane();g.setHgap(10);g.setVgap(10);g.setPadding(new Insets(18));g.addRow(0,new Label("Room number"),number);g.addRow(1,new Label("Room type"),choice);g.add(newType,1,2);
        d.getDialogPane().setContent(g);stylePopup(d);
        d.setResizable(true);d.getDialogPane().setMinSize(460,340);d.getDialogPane().setPrefSize(480,360);
        d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION,e->{
            try{
                if(number.getText().isBlank())throw new IllegalArgumentException("Room number is required.");
                String selected=choice.getValue(); double amount=num(existing.get("rate"));
                if(addType.equals(selected)){
                    selected=name.getText().trim();amount=nonnegative(rate.getText());
                    if(selected.isBlank()||selected.equals(addType)||types.keySet().stream().anyMatch(selectedName->selectedName.equalsIgnoreCase(name.getText().trim())))throw new IllegalArgumentException("Enter a new, unique room type.");
                    Database.insert("INSERT INTO room_types(property_id,name,rate) VALUES(?,?,?)",propertyId,selected,amount);
                }else if(selected!=null){amount=nonnegative(rate.getText());Database.update("UPDATE room_types SET rate=? WHERE property_id=? AND name=?",amount,propertyId,selected);Database.update("UPDATE rooms SET rate=? WHERE property_id=? AND description=? COLLATE NOCASE",amount,propertyId,selected);}
                else selected=old;
                Database.update("UPDATE rooms SET room_number=?,rate=?,description=? WHERE id=? AND property_id=?",number.getText().trim(),amount,selected,existing.get("id"),propertyId);
                refreshCalculations();Database.log(session.username(),"ROOM_UPDATED","Room "+number.getText());
            }catch(Exception ex){e.consume();alert("Could not save room",rootMessage(ex));}
        });
        if(d.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK)openRoom((int)num(existing.get("id")));
    }
    private double nonnegative(String value){double n=Double.parseDouble(value.trim());if(!Double.isFinite(n)||n<0)throw new IllegalArgumentException("Enter a valid non-negative number.");return n;}
    private static class MonthPicker extends MenuButton {
        private YearMonth value;
        private int year;
        MonthPicker(Object old){value=YearMonth.now();if(old!=null)try{value=YearMonth.parse(old.toString());}catch(Exception ignored){}year=value.getYear();setText(value.toString());setStyle("-fx-background-color:#303443;-fx-text-fill:white;");build();}
        String getValue(){return value.toString();}
        private void build(){GridPane grid=new GridPane();grid.setHgap(5);grid.setVgap(5);grid.setPadding(new Insets(8));Label label=new Label(String.valueOf(year));Button prev=new Button("‹"),next=new Button("›");HBox header=new HBox(12,prev,label,next);header.setAlignment(Pos.CENTER);grid.add(header,0,0,3,1);prev.setOnAction(e->{year--;label.setText(String.valueOf(year));});next.setOnAction(e->{year++;label.setText(String.valueOf(year));});for(int i=1;i<=12;i++){final int month=i;Button button=new Button(java.time.Month.of(i).getDisplayName(java.time.format.TextStyle.SHORT,Locale.ENGLISH));button.setMaxWidth(Double.MAX_VALUE);button.setOnAction(e->{value=YearMonth.of(year,month);setText(value.toString());hide();});grid.add(button,(i-1)%3,1+(i-1)/3);}CustomMenuItem item=new CustomMenuItem(grid,false);getItems().setAll(item);}
    }
    private MonthPicker monthChoice(Object old){return new MonthPicker(old);}
    private void refreshCalculations(){
        for(var row:Database.query("SELECT r.id FROM rooms r JOIN properties p ON p.id=r.property_id WHERE p.owner_id=?",session.id())){
            int id=(int)num(row.get("id"));
            Database.update("UPDATE utilities SET amount=MAX(0,current_reading-previous_reading)*rate_per_unit WHERE room_id=?",id);
            Database.update("UPDATE bills SET rent=(SELECT rate FROM rooms WHERE id=?) WHERE lease_id IN (SELECT id FROM leases WHERE room_id=?)",id,id);
            syncUtilities(id);syncMaintenance(id);
        }
    }
    private void syncPayments(int roomId){Database.update("UPDATE bills SET amount_paid=COALESCE((SELECT SUM(amount) FROM payments WHERE bill_id=bills.id),0) WHERE lease_id IN (SELECT id FROM leases WHERE room_id=?)",roomId);Database.update("UPDATE bills SET status=CASE WHEN amount_paid>=total THEN 'Paid' ELSE 'Unpaid' END WHERE lease_id IN (SELECT id FROM leases WHERE room_id=?)",roomId);}
    private ComboBox<String> options(Object old,String... values){ComboBox<String> c=new ComboBox<>(FXCollections.observableArrayList(values));String v=Objects.toString(old,values[0]);c.setValue(c.getItems().contains(v)?v:values[0]);return c;}
    private String roomNumber(){var r=Database.query("SELECT room_number FROM rooms WHERE id=?",activeRoomId);return r.isEmpty()?"":Objects.toString(r.get(0).get("room_number"));}
    private String roomSubtitle(){var rows=Database.query("SELECT r.room_number,p.name FROM rooms r JOIN properties p ON p.id=r.property_id WHERE r.id=?",activeRoomId);return rows.isEmpty()?"":rows.get(0).get("name")+" · Room "+rows.get(0).get("room_number");}
    private double maintenanceCharges(int roomId,String month){return scalar("SELECT COALESCE(SUM(cost),0) FROM maintenance WHERE room_id=? AND status='Resolved' AND substr(resolved_date,1,7)=?",roomId,month);}
    private void syncMaintenance(int roomId){Database.update("UPDATE bills SET other_charges=COALESCE(manual_other_charges,0)+COALESCE((SELECT SUM(cost) FROM maintenance WHERE room_id=? AND status='Resolved' AND substr(resolved_date,1,7)=bills.billing_month),0) WHERE lease_id IN (SELECT id FROM leases WHERE room_id=?)",roomId,roomId);Database.update("UPDATE bills SET total=rent+utilities+other_charges WHERE lease_id IN (SELECT id FROM leases WHERE room_id=?)",roomId);syncPayments(roomId);}
    private void syncUtilities(int roomId){Database.update("UPDATE bills SET utilities=COALESCE((SELECT SUM(u.amount) FROM utilities u WHERE u.room_id=? AND u.billing_month=bills.billing_month),0), total=rent+COALESCE(other_charges,0)+COALESCE((SELECT SUM(u.amount) FROM utilities u WHERE u.room_id=? AND u.billing_month=bills.billing_month),0) WHERE lease_id IN (SELECT id FROM leases WHERE room_id=?)",roomId,roomId,roomId);}
    private String rootMessage(Throwable error){
        Throwable cause=error;
        while(cause.getCause()!=null&&cause.getCause()!=cause)cause=cause.getCause();
        String message=cause.getMessage();
        return message==null||message.isBlank()?error.getClass().getSimpleName():message;
    }

    private void editDialog(Module m,Map<String,Object> existing){
        if(Set.of("utilities","maintenance","bills","payments").contains(m.table)){roomRecordDialog(m,existing);return;}
        Dialog<Map<String,String>> d=new Dialog<>();d.setTitle((existing==null?"Add ":"Edit ")+m.title);d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);GridPane grid=new GridPane();grid.setHgap(12);grid.setVgap(10);grid.setPadding(new Insets(18));Map<String,Control> controls=new LinkedHashMap<>();int row=0;
        for(Field f:m.fields){Label l=new Label(f.label);l.setStyle("-fx-text-fill:white;");Control c=f.key.equals("password_hash")?new PasswordField():new TextField();if(c instanceof TextField t){t.setPrefWidth(310);styleInput(t);Object val=existing==null?null:existing.get(f.key);
            if(existing==null&&activeRoomId>0){
                if(f.key.equals("room_id"))val=activeRoomId;
                if(f.key.equals("property_id")){var rr=Database.query("SELECT property_id FROM rooms WHERE id=?",activeRoomId);if(!rr.isEmpty())val=rr.get(0).get("property_id");}
                if(f.key.equals("lease_id")){var ll=Database.query("SELECT id FROM leases WHERE room_id=? AND status='Active' ORDER BY id DESC LIMIT 1",activeRoomId);if(!ll.isEmpty())val=ll.get(0).get("id");}
                if(f.key.equals("bill_id")){var bb=Database.query("SELECT b.id FROM bills b JOIN leases l ON l.id=b.lease_id WHERE l.room_id=? ORDER BY b.id DESC LIMIT 1",activeRoomId);if(!bb.isEmpty())val=bb.get(0).get("id");}
            }
            if(val!=null)t.setText(String.valueOf(val));if(f.key.equals("password_hash"))t.setPromptText("Set initial password (required)");}grid.add(l,0,row);grid.add(c,1,row++);controls.put(f.key,c);}
        d.getDialogPane().setContent(grid);stylePopup(d);d.setResultConverter(bt->{if(bt!=ButtonType.OK)return null;Map<String,String> vals=new LinkedHashMap<>();controls.forEach((k,v)->vals.put(k,((TextField)v).getText().trim()));return vals;});Optional<Map<String,String>> result=d.showAndWait();if(result.isEmpty())return;
        try{Map<String,String> v=result.get();if(m.table.equals("users")){if(existing==null){if(v.get("password_hash").isBlank())throw new IllegalArgumentException("A password is required for a new account.");long newUserId=Database.insert("INSERT INTO users(username,password_hash,full_name,email,role,status) VALUES(?,?,?,?,?,?)",v.get("username"),Passwords.hash(v.get("password_hash")),v.get("full_name"),v.get("email"),v.get("role").toUpperCase(),v.get("status"));if(v.get("role").equalsIgnoreCase("TENANT"))Database.insert("INSERT INTO tenants(user_id,full_name,email,status) VALUES(?,?,?,?)",newUserId,v.get("full_name"),v.get("email"),v.get("status").equalsIgnoreCase("Active")?"Active":"Pending Verification");}else Database.update("UPDATE users SET full_name=?,email=?,role=?,status=? WHERE id=?",v.get("full_name"),v.get("email"),v.get("role").toUpperCase(),v.get("status"),existing.get("id"));}
            else if(existing==null){String cols=String.join(",",v.keySet());String qs=String.join(",",Collections.nCopies(v.size(),"?"));Object[] args=v.values().toArray();Database.insert("INSERT INTO "+m.table+"("+cols+") VALUES("+qs+")",args);}
            else{String set=String.join(",",v.keySet().stream().map(k->k+"=?").toList());List<Object> args=new ArrayList<>(v.values());args.add(existing.get("id"));Database.update("UPDATE "+m.table+" SET "+set+" WHERE id=?",args.toArray());}
            if(m.table.equals("leases")){int roomId=Integer.parseInt(v.get("room_id"));String leaseStatus=v.get("status");Database.update("UPDATE rooms SET status=? WHERE id=?",leaseStatus.equalsIgnoreCase("Active")?"Occupied":"Available",roomId);if(existing!=null){Object oldRoom=existing.get("room_id");if(oldRoom!=null&&!String.valueOf(oldRoom).equals(String.valueOf(roomId)))Database.update("UPDATE rooms SET status='Available' WHERE id=?",oldRoom);}}
            Database.log(session.username(),existing==null?"CREATE":"UPDATE",m.title+" record");showModule(m);
        }catch(Exception ex){alert("Could not save record",ex.getMessage());}
    }
    private void generateBills(){roomRecordDialog(bills(),null);}
    private void roomRecordDialog(Module m,Map<String,Object> existing){
        int roomId=activeRoomId;
        var rooms=Database.query("SELECT * FROM rooms WHERE id=?",roomId);if(rooms.isEmpty()){alert("Select room","Open a room first.");return;}var room=rooms.get(0);
        boolean bill=m.table.equals("bills"),utility=m.table.equals("utilities"),payment=m.table.equals("payments");
        Object lease=null;
        if(bill){if(existing!=null)lease=existing.get("lease_id");else{var ls=Database.query("SELECT id FROM leases WHERE room_id=? AND status='Active' ORDER BY id DESC LIMIT 1",roomId);if(ls.isEmpty()){alert("No active lease","Assign a tenant to this room before creating an invoice.");return;}lease=ls.get(0).get("id");}}
        final Object leaseId=lease;
        Dialog<ButtonType> d=new Dialog<>();d.setTitle((existing==null?"Add ":"Edit ")+m.title);d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL,ButtonType.OK);
        GridPane g=new GridPane();g.setHgap(10);g.setVgap(10);g.setPadding(new Insets(18));Map<String,Control> controls=new LinkedHashMap<>();int row=0;
        Set<String> hidden=bill?Set.of("lease_id","rent","utilities","total","amount_paid","other_charges","status"):utility?Set.of("room_id","amount","status"):payment?Set.of("bill_id"):Set.of("property_id","room_id");
        List<Field> fields=new ArrayList<>(m.fields);if(payment)fields.add(0,f("Billing month","billing_month"));for(Field f:fields){if(hidden.contains(f.key)&&!(bill&&existing!=null&&f.key.equals("other_charges")))continue;Object old=existing==null?null:existing.get(f.key);if(bill&&f.key.equals("other_charges"))old=existing.get("manual_other_charges");Control c;
            if(f.key.equals("billing_month"))c=monthChoice(old);
            else if(Set.of("issue_date","due_date","payment_date","resolved_date").contains(f.key)){LocalDate date=LocalDate.now();if(f.key.equals("due_date"))date=date.plusDays(7);if(old!=null)try{date=LocalDate.parse(old.toString());}catch(Exception ignored){}DatePicker picker=new DatePicker(f.key.equals("resolved_date")&&old==null?null:date);picker.setEditable(false);c=picker;}
            else if(bill&&f.key.equals("status"))c=options(old,"Unpaid","Paid");
            else if(!bill&&!utility&&f.key.equals("priority"))c=options(old,"Low","High");
            else if(!bill&&!utility&&f.key.equals("status"))c=options(old,"Unresolved","Resolved");
            else {TextField t=new TextField(Objects.toString(old,f.type.equals("number")?"0":f.key.equals("reported_date")?LocalDate.now().toString():utility&&f.key.equals("status")?"Pending":""));styleInput(t);c=t;}
            c.setPrefWidth(280);g.addRow(row++,new Label(bill&&f.key.equals("other_charges")?"Additional other charges":f.label),c);controls.put(f.key,c);
        }
        d.getDialogPane().setContent(g);stylePopup(d);
        d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION,e->{try{
            Map<String,Object> v=new LinkedHashMap<>();for(var entry:controls.entrySet()){Control c=entry.getValue();Object value=c instanceof TextField t?t.getText().trim():c instanceof ComboBox<?> cb?cb.getValue():c instanceof MonthPicker mp?mp.getValue():((DatePicker)c).getValue();if(value==null&&!entry.getKey().equals("resolved_date"))throw new IllegalArgumentException("Complete all required fields.");v.put(entry.getKey(),value==null?null:value.toString());}
            if(utility){double previous=nonnegative(v.get("previous_reading").toString()),current=nonnegative(v.get("current_reading").toString()),rate=nonnegative(v.get("rate_per_unit").toString());if(current<previous)throw new IllegalArgumentException("Current reading cannot be less than previous reading.");if(v.get("utility_type").toString().isBlank())throw new IllegalArgumentException("Utility type is required.");v.put("room_id",roomId);v.put("amount",(current-previous)*rate);}
            else if(bill){String month=v.get("billing_month").toString();if(LocalDate.parse(v.get("due_date").toString()).isBefore(LocalDate.parse(v.get("issue_date").toString())))throw new IllegalArgumentException("Due date cannot precede issue date.");if(scalar("SELECT COUNT(*) FROM bills WHERE lease_id=? AND billing_month=? AND id<>?",leaseId,month,existing==null?-1:existing.get("id"))>0)throw new IllegalArgumentException("An invoice already exists for this month.");double rent=num(room.get("rate")),utilities=scalar("SELECT COALESCE(SUM(amount),0) FROM utilities WHERE room_id=? AND billing_month=?",roomId,month);double manual=existing==null?0:nonnegative(v.get("other_charges").toString());double other=manual+maintenanceCharges(roomId,month);double total=rent+utilities+other;v.put("manual_other_charges",manual);v.put("lease_id",leaseId);v.put("rent",rent);v.put("utilities",utilities);v.put("other_charges",other);v.put("total",total);double paid=existing==null?0:scalar("SELECT COALESCE(SUM(amount),0) FROM payments WHERE bill_id=?",existing.get("id"));v.put("amount_paid",paid);v.put("status",paid>=total?"Paid":"Unpaid");}
            else if(payment){String month=v.remove("billing_month").toString();var matches=Database.query("SELECT b.id,b.total FROM bills b JOIN leases l ON l.id=b.lease_id WHERE l.room_id=? AND b.billing_month=?",roomId,month);if(matches.size()!=1)throw new IllegalArgumentException(matches.isEmpty()?"Create an invoice for this billing month first.":"Multiple invoices exist for this month; resolve duplicates first.");var invoice=matches.get(0);double amount=nonnegative(v.get("amount").toString());double paid=scalar("SELECT COALESCE(SUM(amount),0) FROM payments WHERE bill_id=? AND id<>?",invoice.get("id"),existing==null?-1:existing.get("id"));if(amount<=0||amount>num(invoice.get("total"))-paid+0.000001)throw new IllegalArgumentException("Payment must be positive and cannot exceed the outstanding balance.");v.put("bill_id",invoice.get("id"));v.put("amount",amount);}
            else{if("Resolved".equals(v.get("status"))&&v.get("resolved_date")==null)throw new IllegalArgumentException("Select the resolved date.");if(!"Resolved".equals(v.get("status")))v.put("resolved_date",null);if(existing==null)v.put("reported_date",LocalDate.now().toString());v.put("room_id",roomId);v.put("property_id",room.get("property_id"));if(v.get("title").toString().isBlank())throw new IllegalArgumentException("Title is required.");v.put("cost",nonnegative(v.get("cost").toString()));}
            if(existing==null)Database.insert("INSERT INTO "+m.table+"("+String.join(",",v.keySet())+") VALUES("+String.join(",",Collections.nCopies(v.size(),"?"))+")",v.values().toArray());
            else{List<Object> args=new ArrayList<>(v.values());args.add(existing.get("id"));Database.update("UPDATE "+m.table+" SET "+String.join(",",v.keySet().stream().map(k->k+"=?").toList())+" WHERE id=?",args.toArray());}
            refreshCalculations();Database.log(session.username(),existing==null?"CREATE":"UPDATE",m.title+" record");
        }catch(Exception ex){e.consume();alert("Could not save record",rootMessage(ex));}});
        if(d.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK)showModule(m);
    }
    private void recordPayment(){roomRecordDialog(payments(),null);}
    private void showProfile(){
        var rows=Database.query("SELECT * FROM users WHERE id=?",session.id());if(rows.isEmpty())return;var u=rows.get(0);TextField name=new TextField(String.valueOf(u.get("full_name"))),email=new TextField(Objects.toString(u.get("email"),""));PasswordField old=new PasswordField(),next=new PasswordField();for(TextField t:List.of(name,email,old,next))styleInput(t);
        Button save=primary("Save Profile");save.setOnAction(e->{Database.update("UPDATE users SET full_name=?,email=? WHERE id=?",name.getText(),email.getText(),session.id());Database.log(session.username(),"PROFILE_UPDATED","Updated profile");session=new Session(session.id(),session.username(),name.getText(),session.role(),email.getText());alert("Profile saved","Your profile information has been updated.");showShell();});Button change=secondary("Change Password");change.setOnAction(e->{var r=Database.query("SELECT password_hash FROM users WHERE id=?",session.id());if(!Passwords.verify(old.getText(),String.valueOf(r.get(0).get("password_hash")))){alert("Password not changed","Current password is incorrect.");return;}if(next.getText().length()<8){alert("Password not changed","Use at least 8 characters for the new password.");return;}Database.update("UPDATE users SET password_hash=? WHERE id=?",Passwords.hash(next.getText()),session.id());Database.log(session.username(),"PASSWORD_CHANGED","Password updated");alert("Password changed","Your password has been updated.");old.clear();next.clear();});VBox form=new VBox(12,new Label("Full name"),name,new Label("Email"),email,save,new Separator(),new Label("Current password"),old,new Label("New password"),next,change);for(Node child:form.getChildren())if(child instanceof Label label)label.setStyle("-fx-text-fill:white;");form.setMaxWidth(470);form.setPadding(new Insets(22));form.setStyle(cardStyle());setContent(new VBox(18,pageHeader("My Profile","Update your account details and password",null),form));
    }
    private void styleInput(TextField t){t.setStyle("-fx-background-color:#303443;-fx-text-fill:white;-fx-prompt-text-fill:white;-fx-background-radius:7;-fx-border-color:#414658;-fx-border-radius:7;-fx-padding:10;");}
    private Button primary(String s){Button b=new Button(s);b.setStyle("-fx-background-color:"+PURPLE+";-fx-text-fill:white;-fx-font-weight:bold;-fx-background-radius:7;-fx-padding:10 16;-fx-cursor:hand;");return b;}private Button secondary(String s){Button b=new Button(s);b.setStyle("-fx-background-color:#343849;-fx-text-fill:white;-fx-background-radius:7;-fx-padding:9 13;-fx-cursor:hand;");return b;}private Button danger(String s){Button b=new Button(s);b.setStyle("-fx-background-color:#572c3c;-fx-text-fill:#ff9db1;-fx-background-radius:7;-fx-padding:9 13;-fx-cursor:hand;");return b;}
    private void stylePopup(Dialog<?> dialog){
        DialogPane pane=dialog.getDialogPane();pane.setStyle("-fx-background-color:"+PANEL+";-fx-text-fill:white;");pane.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/dialog.css")).toExternalForm());
        pane.applyCss();
        for(Node node:pane.lookupAll("*")){
            if(node instanceof Labeled labeled && !(node instanceof ListCell<?>))labeled.setStyle(labeled.getStyle()+";-fx-text-fill:white;");
            else if(node instanceof javafx.scene.text.Text text) {
                if (!text.fillProperty().isBound()) {
                    text.setFill(Color.WHITE);
                }
            }
            else if(node instanceof TextField field)styleInput(field);
            else if(node instanceof ComboBox<?> combo)combo.setStyle("-fx-background-color:#303443;-fx-text-fill:white;-fx-prompt-text-fill:white;");
        }
        for(ButtonType type:pane.getButtonTypes()){
            Node button=pane.lookupButton(type);
            if(button instanceof Button b)b.setStyle("-fx-text-fill:white;-fx-background-color:#343849;-fx-background-radius:6;");
        }
    }
    private void alert(String title,String msg){Alert a=new Alert(Alert.AlertType.INFORMATION,msg,ButtonType.OK);a.setTitle(title);a.setHeaderText(null);stylePopup(a);a.showAndWait();}
    private boolean confirm(String title,String msg){Alert a=new Alert(Alert.AlertType.CONFIRMATION,msg,ButtonType.YES,ButtonType.NO);a.setTitle(title);a.setHeaderText(null);stylePopup(a);return a.showAndWait().orElse(ButtonType.NO)==ButtonType.YES;}
}
