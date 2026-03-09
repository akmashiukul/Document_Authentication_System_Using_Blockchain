package com.example.demo;

public class UserModel {
    private String username;
    private String role;

    public UserModel(String username, String role) {
        this.username = username;
        this.role = role;
    }

    public String getUsername() { return username; }
    public String getRole()     { return role; }
    public boolean isAdmin()    { return "admin".equalsIgnoreCase(role); }
}