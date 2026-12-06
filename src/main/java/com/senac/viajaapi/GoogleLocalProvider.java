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

    @Override
    public LocalSource source() {
        return LocalSource.GOOGLE;
    }

    @Override
    public List<PlaceResponse> search(LocalSearchRequest request) {
        return client.searchText(request.query()).stream().map(mapper::toResponse).toList();
    }

    DiscoveryController.DiscoveryPage discover(String query, City city, String type,
            Float minRating, String priceLevel, int page, int size, String token, String sort) {
        String destination = city == null ? "" : ", " + java.util.stream.Stream.of(city.getName(), city.getState(), city.getCountry())
                .filter(value -> value != null && !value.isBlank()).collect(java.util.stream.Collectors.joining(", "));
        String text = (query.isBlank() ? DiscoveryController.GOOGLE_TYPES.getOrDefault(type == null ? "" : type, "lugares para visitar") : query.trim()) + destination;
        var response = client.discover(text, type, minRating, priceLevel, size, token);
        if (response == null) return new DiscoveryController.DiscoveryPage(List.of(), 0, page, false, null);
        var results = response.places() == null ? java.util.stream.Stream.<PlaceResponse>empty()
                : response.places().stream().map(mapper::toResponse);
        if (city != null) {
            results = results.filter(place -> DiscoveryController.normalized(city.getName())
                    .equals(DiscoveryController.normalized(place.getCity()))
                    && DiscoveryController.normalized(city.getState())
                    .equals(DiscoveryController.normalized(place.getState()))
                    && DiscoveryController.normalized(city.getCountry()).equals(DiscoveryController.normalized(place.getCountry())));
        }
        if (minRating != null) results = results.filter(place -> place.getRating() != null && place.getRating() >= minRating);
        var places = results.toList();
        String nextToken = response.nextPageToken();
        return new DiscoveryController.DiscoveryPage(places, -1, page, nextToken != null && !nextToken.isBlank(), nextToken);
    }

    @Override
    public List<PlaceResponse> searchNearby(NearbySearchRequest request) {
        return client.searchNearby(request).stream().map(mapper::toResponse).toList();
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
