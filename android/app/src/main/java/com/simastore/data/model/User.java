package com.simastore.data.model;

public class User {
    private final int id;
    private final String name;
    private final String email;
    private final String phone;
    private final String billingAddress;
    private final String dateOfBirth;
    private final String lastLoginIp;

    // Keep existing call sites working; older cached profiles can omit M6 fields.
    public User(int id, String name, String email) {
        this(id, name, email, "", "", "", "");
    }

    public User(int id, String name, String email, String phone,
            String billingAddress, String dateOfBirth, String lastLoginIp) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone == null ? "" : phone;
        this.billingAddress = billingAddress == null ? "" : billingAddress;
        this.dateOfBirth = dateOfBirth == null ? "" : dateOfBirth;
        this.lastLoginIp = lastLoginIp == null ? "" : lastLoginIp;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getBillingAddress() { return billingAddress; }
    public String getDateOfBirth() { return dateOfBirth; }
    public String getLastLoginIp() { return lastLoginIp; }
}
