package com.eyestore.product;

import jakarta.persistence.*;

@Entity
@Table(name = "brands")
public class Brand {
    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Column(name = "origin_country", length = 80)
    private String originCountry;

    public Brand() {}
    public Brand(String id, String name, String originCountry) {
        this.id = id;
        this.name = name;
        this.originCountry = originCountry;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getOriginCountry() { return originCountry; }
    public void setOriginCountry(String originCountry) { this.originCountry = originCountry; }
}
