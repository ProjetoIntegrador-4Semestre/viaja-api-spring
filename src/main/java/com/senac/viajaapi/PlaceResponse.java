package com.senac.viajaapi;

import java.util.List;

public class PlaceResponse {

    private String id;
    private Long localId;
    private String source;
    private String sourceId;
    private String name;
    private String address;
    private Double lat;
    private Double lng;
    private List<String> categories;
    private Float rating;
    private Integer ratingCount;
    @io.swagger.v3.oas.annotations.media.Schema(description = "Price in cents", example = "15000")
    private Integer price;
    private String description;
    private String website;
    private String phone;
    private String openingHours;
    private String googleMapsUri;
    private String photoName;
    private List<Photo> photos = List.of();
    public record Author(String displayName, String uri) {}
    public record Photo(String name, List<Author> authors, String googleMapsUri) {
        public Photo(String name, List<Author> authors) { this(name, authors, null); }
    }
    public List<Photo> getPhotos() { return photos; }
    public void setPhotos(List<Photo> photos) { this.photos = photos; }
    private String city;
    private String state;
    private String country;
    private String photoAttribution;
    private String photoAttributionUri;
    private String priceHint;
    private String photoUrl;
    private Boolean openNow;
    private List<String> tags;

    public PlaceResponse() {
    }

    public PlaceResponse(String id, String source, String sourceId, String name, String address,
            Double lat, Double lng, List<String> categories, Float rating, Integer ratingCount,
            Integer price, String priceHint, String photoUrl, Boolean openNow, List<String> tags) {
        this.id = id;
        this.source = source;
        this.sourceId = sourceId;
        this.name = name;
        this.address = address;
        this.lat = lat;
        this.lng = lng;
        this.categories = categories;
        this.rating = rating;
        this.ratingCount = ratingCount;
        this.price = price;
        this.priceHint = priceHint;
        this.photoUrl = photoUrl;
        this.openNow = openNow;
        this.tags = tags;
    }

    public Long getLocalId() { return localId; }
    public void setLocalId(Long localId) { this.localId = localId; }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getSourceId() { return sourceId; }
    public void setSourceId(String sourceId) { this.sourceId = sourceId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }
    public Double getLng() { return lng; }
    public void setLng(Double lng) { this.lng = lng; }
    public List<String> getCategories() { return categories; }
    public void setCategories(List<String> categories) { this.categories = categories; }
    public Float getRating() { return rating; }
    public void setRating(Float rating) { this.rating = rating; }
    public Integer getRatingCount() { return ratingCount; }
    public void setRatingCount(Integer ratingCount) { this.ratingCount = ratingCount; }
    public Integer getPrice() { return price; }
    public void setPrice(Integer price) { this.price = price; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getOpeningHours() { return openingHours; }
    public void setOpeningHours(String openingHours) { this.openingHours = openingHours; }
    public String getGoogleMapsUri() { return googleMapsUri; }
    public void setGoogleMapsUri(String googleMapsUri) { this.googleMapsUri = googleMapsUri; }
    public String getPhotoName() { return photoName; }
    public void setPhotoName(String photoName) { this.photoName = photoName; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getPhotoAttribution() { return photoAttribution; }
    public void setPhotoAttribution(String photoAttribution) { this.photoAttribution = photoAttribution; }
    public String getPhotoAttributionUri() { return photoAttributionUri; }
    public void setPhotoAttributionUri(String photoAttributionUri) { this.photoAttributionUri = photoAttributionUri; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getPriceHint() { return priceHint; }
    public void setPriceHint(String priceHint) { this.priceHint = priceHint; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public Boolean getOpenNow() { return openNow; }
    public void setOpenNow(Boolean openNow) { this.openNow = openNow; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
}
