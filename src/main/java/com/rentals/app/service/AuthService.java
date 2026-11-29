package com.rentals.app.service;
import com.rentals.app.db.Database;
import com.rentals.app.model.Session;
import java.util.*;

public class AuthService {
    public Optional<Session> login(String username,String password){
        var rows=Database.query("SELECT * FROM users WHERE username=? AND status='Active'",username);
        if(rows.isEmpty())return Optional.empty();var r=rows.get(0);
        if(!Passwords.verify(password,String.valueOf(r.get("password_hash"))))return Optional.empty();
        Session s=new Session(((Number)r.get("id")).intValue(),username,String.valueOf(r.get("full_name")),String.valueOf(r.get("role")),String.valueOf(r.get("email")));
        Database.log(username,"LOGIN","Signed in");return Optional.of(s);
    }
    public void register(String username,String password,String fullName,String email,String role){
        throw new UnsupportedOperationException("Account registration is disabled. The system uses one property owner account.");
    }
}
