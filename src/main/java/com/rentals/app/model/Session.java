package com.rentals.app.model;
public record Session(int id,String username,String fullName,String role,String email) {
    /** The single property owner has the full administrative permission set. */
    public boolean canManage(){return role.equals("OWNER");}
    public boolean isAdmin(){return canManage();}
    public boolean isOwner(){return role.equals("OWNER");}
    /** Tenant profiles are records, not login accounts. */
    public boolean isTenant(){return false;}
}
