package com.rentals.app.db;

import java.sql.*;
import java.util.*;

/** SQLite persistence gateway with lightweight, backwards-compatible schema migrations. */
public final class Database {
    private static final String URL = "jdbc:sqlite:rental_management.db";
    private Database() {}
    public static Connection connect() throws SQLException {
        Connection c = DriverManager.getConnection(URL);
        try (Statement s = c.createStatement()) { s.execute("PRAGMA foreign_keys = ON"); }
        return c;
    }
    public static void initialize() {
        String[] ddl = {
            "CREATE TABLE IF NOT EXISTS users(id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT UNIQUE NOT NULL, password_hash TEXT NOT NULL, full_name TEXT NOT NULL, email TEXT, role TEXT NOT NULL DEFAULT 'OWNER', status TEXT NOT NULL DEFAULT 'Pending', created_at TEXT DEFAULT CURRENT_TIMESTAMP)",
            "CREATE TABLE IF NOT EXISTS properties(id INTEGER PRIMARY KEY AUTOINCREMENT, owner_id INTEGER, name TEXT NOT NULL, address TEXT, description TEXT, latitude REAL, longitude REAL, status TEXT DEFAULT 'Active', created_at TEXT DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(owner_id) REFERENCES users(id))",
            "CREATE TABLE IF NOT EXISTS rooms(id INTEGER PRIMARY KEY AUTOINCREMENT, property_id INTEGER NOT NULL, room_number TEXT NOT NULL, rate REAL NOT NULL DEFAULT 0, description TEXT, status TEXT DEFAULT 'Available', FOREIGN KEY(property_id) REFERENCES properties(id))",
            "CREATE TABLE IF NOT EXISTS tenants(id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER, full_name TEXT NOT NULL, phone TEXT, email TEXT, address TEXT, document_ref TEXT, status TEXT DEFAULT 'Active', notes TEXT, FOREIGN KEY(user_id) REFERENCES users(id))",
            "CREATE TABLE IF NOT EXISTS leases(id INTEGER PRIMARY KEY AUTOINCREMENT, tenant_id INTEGER NOT NULL, room_id INTEGER NOT NULL, start_date TEXT NOT NULL, end_date TEXT, monthly_rent REAL NOT NULL, deposit REAL DEFAULT 0, status TEXT DEFAULT 'Active', FOREIGN KEY(tenant_id) REFERENCES tenants(id), FOREIGN KEY(room_id) REFERENCES rooms(id))",
            "CREATE TABLE IF NOT EXISTS bills(id INTEGER PRIMARY KEY AUTOINCREMENT, lease_id INTEGER NOT NULL, billing_month TEXT NOT NULL, issue_date TEXT NOT NULL, due_date TEXT NOT NULL, rent REAL DEFAULT 0, utilities REAL DEFAULT 0, other_charges REAL DEFAULT 0, total REAL DEFAULT 0, amount_paid REAL DEFAULT 0, status TEXT DEFAULT 'Unpaid', notes TEXT, FOREIGN KEY(lease_id) REFERENCES leases(id))",
            "CREATE TABLE IF NOT EXISTS payments(id INTEGER PRIMARY KEY AUTOINCREMENT, bill_id INTEGER NOT NULL, payment_date TEXT NOT NULL, amount REAL NOT NULL, method TEXT, reference TEXT, received_by TEXT, FOREIGN KEY(bill_id) REFERENCES bills(id))",
            "CREATE TABLE IF NOT EXISTS utilities(id INTEGER PRIMARY KEY AUTOINCREMENT, room_id INTEGER NOT NULL, utility_type TEXT NOT NULL, billing_month TEXT NOT NULL, previous_reading REAL DEFAULT 0, current_reading REAL DEFAULT 0, rate_per_unit REAL DEFAULT 0, amount REAL DEFAULT 0, status TEXT DEFAULT 'Pending', FOREIGN KEY(room_id) REFERENCES rooms(id))",
            "CREATE TABLE IF NOT EXISTS maintenance(id INTEGER PRIMARY KEY AUTOINCREMENT, property_id INTEGER NOT NULL, room_id INTEGER, title TEXT NOT NULL, description TEXT, priority TEXT DEFAULT 'Normal', status TEXT DEFAULT 'Pending', reported_date TEXT NOT NULL, assigned_to TEXT, cost REAL DEFAULT 0, FOREIGN KEY(property_id) REFERENCES properties(id), FOREIGN KEY(room_id) REFERENCES rooms(id))",
            "CREATE TABLE IF NOT EXISTS activity_logs(id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT, action TEXT NOT NULL, details TEXT, created_at TEXT DEFAULT CURRENT_TIMESTAMP)"
        };
        try (Connection c=connect(); Statement s=c.createStatement()) {
            for (String q : ddl) s.execute(q);
            s.execute("CREATE TABLE IF NOT EXISTS room_types(id INTEGER PRIMARY KEY AUTOINCREMENT, property_id INTEGER NOT NULL, name TEXT NOT NULL COLLATE NOCASE, rate REAL NOT NULL, UNIQUE(property_id,name), FOREIGN KEY(property_id) REFERENCES properties(id) ON DELETE CASCADE)");
            // Migrate databases created by earlier project versions.
            ensureColumn(c,"properties","owner_id","INTEGER");
            ensureColumn(c,"properties","latitude","REAL");
            ensureColumn(c,"properties","longitude","REAL");
            ensureColumn(c,"tenants","user_id","INTEGER");
            ensureColumn(c,"bills","manual_other_charges","REAL NOT NULL DEFAULT 0");
            boolean hadResolvedDate=false;
            try(ResultSet columns=s.executeQuery("PRAGMA table_info(maintenance)")){while(columns.next())if("resolved_date".equalsIgnoreCase(columns.getString("name")))hadResolvedDate=true;}
            ensureColumn(c,"maintenance","resolved_date","TEXT");
            if(!hadResolvedDate)s.executeUpdate("UPDATE maintenance SET resolved_date=reported_date WHERE status='Resolved'");
            // Room occupancy is derived from active leases; retain only Vacant/Occupied states.
            try(Statement normalize=c.createStatement()){
                normalize.executeUpdate("UPDATE rooms SET status=CASE WHEN EXISTS(SELECT 1 FROM leases l WHERE l.room_id=rooms.id AND l.status='Active') THEN 'Occupied' ELSE 'Vacant' END");
            }
            seed(c);
        } catch(SQLException e) { throw new RuntimeException("Could not initialize database",e); }
    }
    private static void ensureColumn(Connection c,String table,String column,String type)throws SQLException{
        boolean found=false;
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("PRAGMA table_info("+table+")")){
            while(r.next()) if(column.equalsIgnoreCase(r.getString("name"))) found=true;
        }
        if(!found) try(Statement s=c.createStatement()){s.execute("ALTER TABLE "+table+" ADD COLUMN "+column+" "+type);}
    }
    private static void seed(Connection c)throws SQLException{
        long ownerId=-1;
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT id FROM users ORDER BY CASE role WHEN 'OWNER' THEN 0 WHEN 'ADMIN' THEN 1 ELSE 2 END,id LIMIT 1")){
            if(r.next()) ownerId=r.getLong(1);
        }
        boolean firstAccount=ownerId<0;
        if(ownerId<0){
            try(PreparedStatement p=c.prepareStatement("INSERT INTO users(username,password_hash,full_name,email,role,status) VALUES(?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){
                p.setString(1,"owner");p.setString(2,com.rentals.app.service.Passwords.hash("owner123"));p.setString(3,"Property Owner");p.setString(4,"owner@rental.local");p.setString(5,"OWNER");p.setString(6,"Active");p.executeUpdate();
                try(ResultSet r=p.getGeneratedKeys()){if(r.next())ownerId=r.getLong(1);}
            }
        }
        // Convert the existing primary account to the sole owner and preserve its existing credentials.
        try(PreparedStatement p=c.prepareStatement("UPDATE properties SET owner_id=?")){p.setLong(1,ownerId);p.executeUpdate();}
        try(PreparedStatement p=c.prepareStatement("UPDATE tenants SET user_id=NULL")){p.executeUpdate();}
        try(PreparedStatement p=c.prepareStatement("UPDATE users SET role='OWNER',status='Active' WHERE id=?")){p.setLong(1,ownerId);p.executeUpdate();}
        try(PreparedStatement p=c.prepareStatement("DELETE FROM users WHERE id<>?")){p.setLong(1,ownerId);p.executeUpdate();}
        if(!firstAccount)return;
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT COUNT(*) FROM properties")){
            if(r.next()&&r.getInt(1)>0)return;
        }
        try(PreparedStatement p=c.prepareStatement("INSERT INTO properties(owner_id,name,address,description,latitude,longitude,status) VALUES(?,?,?,?,?,?,?)")){
            p.setLong(1,ownerId);p.setString(2,"Cedar Residences");p.setString(3,"12 Cedar Street, Cebu City");p.setString(4,"Sample multi-unit residential property");p.setDouble(5,10.3157);p.setDouble(6,123.8854);p.setString(7,"Active");p.executeUpdate();
        }
        long propertyId;
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT id FROM properties ORDER BY id LIMIT 1")){r.next();propertyId=r.getLong(1);}
        try(PreparedStatement p=c.prepareStatement("INSERT INTO rooms(property_id,room_number,rate,description,status) VALUES(?,?,?,?,?)")){
            p.setLong(1,propertyId);p.setString(2,"101");p.setDouble(3,8500);p.setString(4,"Studio room");p.setString(5,"Vacant");p.executeUpdate();
        }
    }
    public static void deleteProperty(int id,int ownerId){
        try(Connection c=connect()){
            c.setAutoCommit(false);
            try{
                try(PreparedStatement p=c.prepareStatement("SELECT id FROM properties WHERE id=? AND owner_id=?")){bind(p,id,ownerId);try(ResultSet r=p.executeQuery()){if(!r.next())throw new SQLException("Property not found or inaccessible.");}}
                String rooms="SELECT id FROM rooms WHERE property_id=?";
                String leases="SELECT id FROM leases WHERE room_id IN ("+rooms+")";
                String bills="SELECT id FROM bills WHERE lease_id IN ("+leases+")";
                String[] statements={"DELETE FROM payments WHERE bill_id IN ("+bills+")","DELETE FROM bills WHERE lease_id IN ("+leases+")","DELETE FROM leases WHERE room_id IN ("+rooms+")","DELETE FROM utilities WHERE room_id IN ("+rooms+")","DELETE FROM maintenance WHERE property_id=? OR room_id IN ("+rooms+")","DELETE FROM rooms WHERE property_id=?","DELETE FROM room_types WHERE property_id=?","DELETE FROM properties WHERE id=? AND owner_id=?"};
                for(int i=0;i<statements.length;i++){try(PreparedStatement p=c.prepareStatement(statements[i])){p.setInt(1,id);if(i==4)p.setInt(2,id);if(i==7)p.setInt(2,ownerId);p.executeUpdate();}}
                c.commit();
            }catch(SQLException ex){c.rollback();throw ex;}
        }catch(SQLException ex){throw new RuntimeException(ex.getMessage(),ex);}
    }
    public static List<Map<String,Object>> query(String sql,Object...args){
        List<Map<String,Object>> rows=new ArrayList<>();
        try(Connection c=connect();PreparedStatement p=c.prepareStatement(sql)){bind(p,args);try(ResultSet r=p.executeQuery()){ResultSetMetaData m=r.getMetaData();while(r.next()){Map<String,Object> row=new LinkedHashMap<>();for(int i=1;i<=m.getColumnCount();i++)row.put(m.getColumnLabel(i),r.getObject(i));rows.add(row);}}}
        catch(SQLException e){throw new RuntimeException(e.getMessage(),e);}return rows;
    }
    public static int update(String sql,Object...args){try(Connection c=connect();PreparedStatement p=c.prepareStatement(sql)){bind(p,args);return p.executeUpdate();}catch(SQLException e){throw new RuntimeException(e.getMessage(),e);}}
    public static long insert(String sql,Object...args){try(Connection c=connect();PreparedStatement p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){bind(p,args);p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){return r.next()?r.getLong(1):-1;}}catch(SQLException e){throw new RuntimeException(e.getMessage(),e);}}
    private static void bind(PreparedStatement p,Object...args)throws SQLException{for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);}
    public static void log(String username,String action,String details){update("INSERT INTO activity_logs(username,action,details) VALUES(?,?,?)",username,action,details);}
}
