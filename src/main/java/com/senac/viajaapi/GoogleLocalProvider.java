package com.senac.viajaapi;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

@Component
public class GoogleLocalProvider implements LocalProvider {

    private final GooglePlacesClient client;
    private final GooglePlaceMapper mapper;

    public GoogleLocalProvider(GooglePlacesClient client, GooglePlaceMapper mapper) {
        this.client = client;
        this.mapper = mapper;
    }

    static boolean isVisitable(GooglePlace place) {
        var territories = java.util.Set.of("country", "locality", "postal_town", "political", "postal_code",
                "administrative_area_level_1", "administrative_area_level_2", "administrative_area_level_3",
                "administrative_area_level_4", "administrative_area_level_5", "sublocality", "sublocality_level_1",
                "neighborhood", "continent", "route", "street_address");
        if (place.primaryType() != null) return !territories.contains(place.primaryType()) && !place.primaryType().startsWith("administrative_area_") && !place.primaryType().startsWith("sublocality");
        return place.types() != null && place.types().stream().anyMatch(type -> !territories.contains(type) && !type.startsWith("administrative_area_") && !type.startsWith("sublocality"));
    }

    DiscoveryController.DiscoveryPage area(String query, String type, Float rating, String price,
            int page, String token, SearchArea area) {
        var response = client.discover(query.isBlank() ? DiscoveryController.GOOGLE_TYPES.getOrDefault(type == null ? "" : type, "atrações turísticas") : query,
                type, rating, price, 20, token, area);
        var places = response == null || response.places() == null ? List.<PlaceResponse>of() : response.places().stream()
                .filter(GoogleLocalProvider::isVisitable).map(mapper::toResponse).filter(place -> area.contains(place.getLat(), place.getLng())).toList();
        String next = response == null ? null : response.nextPageToken();
        return new DiscoveryController.DiscoveryPage(places, -1, page, next != null && !next.isBlank(), next);
    }

    @Override
    public LocalSource source() {
        return LocalSource.GOOGLE;
    }

    @Override
    public List<PlaceResponse> search(LocalSearchRequest request) {
        return client.searchText(request.query()).stream().filter(GoogleLocalProvider::isVisitable).map(mapper::toResponse).toList();
    }

    DiscoveryController.DiscoveryPage discover(String query, City city, String type,
            Float minRating, String priceLevel, int page, int size, String token, String sort) {
        String destination = city == null ? "" : ", " + java.util.stream.Stream.of(city.getName(), city.getState(), city.getCountry())
                .filter(value -> value != null && !value.isBlank()).collect(java.util.stream.Collectors.joining(", "));
        String text = (query.isBlank() ? DiscoveryController.GOOGLE_TYPES.getOrDefault(type == null ? "" : type, "atrações turísticas") : query.trim()) + destination;
        var response = city != null && city.getSearchArea() != null
                ? client.discover(text, type, minRating, priceLevel, size, token, city.getSearchArea())
                : client.discover(text, type, minRating, priceLevel, size, token);
        if (response == null) return new DiscoveryController.DiscoveryPage(List.of(), 0, page, false, null);
        var results = response.places() == null ? java.util.stream.Stream.<PlaceResponse>empty()
                : response.places().stream().filter(GoogleLocalProvider::isVisitable).map(mapper::toResponse);
        if (city != null && city.getSearchArea() == null) {
            results = results.filter(place -> place.getCity() == null || DiscoveryController.normalized(city.getName())
                    .equals(DiscoveryController.normalized(place.getCity())));
        }
        if (city != null) {
            results = results.filter(place -> place.getCountry() == null || city.getCountry() == null
                    || DiscoveryController.normalized(city.getCountry()).equals(DiscoveryController.normalized(place.getCountry())));
        }
        if (minRating != null) results = results.filter(place -> place.getRating() != null && place.getRating() >= minRating);
        var places = results.toList();
        String nextToken = response.nextPageToken();
        return new DiscoveryController.DiscoveryPage(places, -1, page, nextToken != null && !nextToken.isBlank(), nextToken);
    }

    @Override
    public List<PlaceResponse> searchNearby(NearbySearchRequest request) {
        return client.searchNearby(request).stream().filter(GoogleLocalProvider::isVisitable).map(mapper::toResponse).toList();
    }

    @Override
    public Optional<PlaceResponse> getById(String id) {
        return client.getPlace(id).map(mapper::toResponse);
    }

    @Override
    public Optional<URI> resolvePhoto(String photoName, int maxWidthPx) {
        return client.getPhotoUri(photoName, maxWidthPx).map(URI::create);
    }
}
