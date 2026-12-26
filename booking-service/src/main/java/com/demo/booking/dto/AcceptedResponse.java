package com.demo.booking.dto;

public class AcceptedResponse {
    private String id;
    private String statut;
    private String location;

    public AcceptedResponse() {}
    public AcceptedResponse(String id, String statut, String location) {
        this.id = id;
        this.statut = statut;
        this.location = location;
    }
    public String getId() { return id; }
    public String getStatut() { return statut; }
    public String getLocation() { return location; }
}
