package com.example.vita.data.model;

public class User {
    public static final String ROLE_SENIOR = "ABUELO";
    public static final String ROLE_CAREGIVER = "CUIDADOR";

    private long id;
    private String name;
    private String email;
    private String password;
    private String role;
    private String linkedCode;
    private String homeAddress;
    private double homeLat;
    private double homeLng;
    private String phone;

    public User() {}

    public User(long id, String name, String email, String password, String role, String linkedCode, String homeAddress, double homeLat, double homeLng, String phone) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.password = password;
        this.role = role;
        this.linkedCode = linkedCode;
        this.homeAddress = homeAddress;
        this.homeLat = homeLat;
        this.homeLng = homeLng;
        this.phone = phone;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getLinkedCode() { return linkedCode; }
    public void setLinkedCode(String linkedCode) { this.linkedCode = linkedCode; }

    public String getHomeAddress() { return homeAddress; }
    public void setHomeAddress(String homeAddress) { this.homeAddress = homeAddress; }

    public double getHomeLat() { return homeLat; }
    public void setHomeLat(double homeLat) { this.homeLat = homeLat; }

    public double getHomeLng() { return homeLng; }
    public void setHomeLng(double homeLng) { this.homeLng = homeLng; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}
