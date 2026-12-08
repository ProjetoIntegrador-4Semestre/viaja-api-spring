package com.senac.viajaapi;

import java.util.Objects;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class City {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @jakarta.persistence.Column(unique = true, length = 512)
    private String identityKey;
    @jakarta.persistence.Column(unique = true)
    private String googlePlaceId;
    public String getIdentityKey() { return identityKey; }
    public void setIdentityKey(String value) { identityKey = value; }
    public String getGooglePlaceId() { return googlePlaceId; }
    public void setGooglePlaceId(String value) { googlePlaceId = value; }
    @jakarta.persistence.Transient
    private SearchArea searchArea;
    public SearchArea getSearchArea() { return searchArea; }
    public void setSearchArea(SearchArea value) { searchArea = value; }
    private String name;
    private String state;
    private String country;
    private String imageUrl;

    public City() {
    }

    public City(String name, String state, String country, String imageUrl) {
        this.name = name;
        this.state = state;
        this.country = country;
        this.imageUrl = imageUrl;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        City city = (City) o;
        return id.equals(city.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "City{id=" + id + ", name='" + name + "'}";
    }
}
