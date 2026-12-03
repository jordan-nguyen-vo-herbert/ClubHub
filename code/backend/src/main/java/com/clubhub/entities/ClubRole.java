package com.clubhub.entities;

public enum ClubRole {
    PRESIDENT("President"),
    VICEPRESIDENT("Vice President"),
    TREASURER("Treasurer"),
    SECRETARY("Secretary"),
    REGULARMEMBER("Regular Member");
   
    private final String roleDescription;
    
    ClubRole(String roleDescription) {
        this.roleDescription = roleDescription;
    }

    public String getRole() {
        return this.roleDescription;
    }

    // Every role except Regular Member is an officer, who can manage members and events (FR-009-12)
    // The one place this rule lives: ClubPermissions uses it for every officer action (NFR-009-02)
    public boolean isOfficer() {
        return this != REGULARMEMBER;
    }
}
