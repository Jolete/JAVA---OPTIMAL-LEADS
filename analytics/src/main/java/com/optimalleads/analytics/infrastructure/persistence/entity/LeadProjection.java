package com.optimalleads.analytics.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "lead_projection")
public class LeadProjection {
    @Id @Column(length = 36)
    private String id;
    @Column(nullable = false, length = 200)
    private String name;
    @Column(nullable = false, length = 32)
    private String stage;
    @Version
    private long version;

    protected LeadProjection() {}
    public LeadProjection(String id, String name) { this.id = id; this.name = name; this.stage = "new"; }
    public void setName(String name) { this.name = name; }
    public void setStage(String stage) { this.stage = stage; }
    public String getId() { return id; }
    public String getName() { return name; }
    public String getStage() { return stage; }
}
