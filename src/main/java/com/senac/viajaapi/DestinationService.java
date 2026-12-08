package com.senac.viajaapi;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DestinationService {
    private final GooglePlacesClient google;
    private final GooglePlaceMapper mapper;
    private final CityRepository cities;
    public DestinationService(GooglePlacesClient google, GooglePlaceMapper mapper, CityRepository cities) {
        this.google = google; this.mapper = mapper; this.cities = cities;
    }
    public List<Country> countries() {
        return Arrays.stream(Locale.getISOCountries()).map(code -> new Country(code,
                new Locale("", code).getDisplayCountry(Locale.forLanguageTag("pt-BR"))))
                .sorted(Comparator.comparing(Country::name)).toList();
    }
    public List<Suggestion> search(String query, String country) {
        if (query == null || query.trim().length() < 2 || query.length() > 200
                || country != null && !country.isBlank() && !Set.of(Locale.getISOCountries()).contains(country)) throw new IllegalArgumentException("Invalid destination search");
        return google.cities(query.trim(), country);
    }
    public City resolve(String id) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{1,255}")) throw new IllegalArgumentException("Invalid destination id");
        var place = google.getPlace(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Destination not found"));
        if (place.types() == null || place.types().stream().noneMatch(Set.of("locality","postal_town","administrative_area_level_2","administrative_area_level_3")::contains))
            throw new IllegalArgumentException("Choose a city");
        var mapped = mapper.toResponse(place);
        var city = new City(mapped.getCity() == null ? mapped.getName() : mapped.getCity(), mapped.getState(), mapped.getCountry(), null);
        if (place.viewport() != null && place.viewport().low() != null && place.viewport().high() != null) {
            var low = place.viewport().low();
            var high = place.viewport().high();
            city.setSearchArea(new SearchArea(low.latitude(), low.longitude(), high.latitude(), high.longitude()));
        }
        city.setGooglePlaceId(id);
        return city;
    }
    public City importCity(String id) {
        return cities.findByGooglePlaceId(id).orElseGet(() -> {
            City resolved = resolve(id);
            City city = findOrCreate(resolved.getName(), resolved.getState(), resolved.getCountry());
            if (city.getGooglePlaceId() == null) { city.setGooglePlaceId(id); return cities.save(city); }
            return city;
        });
    }
    public synchronized City findOrCreate(String name, String state, String country) {
        if (name == null || name.isBlank() || country == null || country.isBlank())
            throw new IllegalArgumentException("Place has no city or country");
        String region = state == null ? "" : state;
        String key = DiscoveryController.normalized(country) + "|" + DiscoveryController.normalized(region) + "|" + DiscoveryController.normalized(name);
        return cities.findByIdentityKey(key).orElseGet(() -> {
            City city = cities.findFirstByNameAndStateAndCountryOrderByIdAsc(name, region, country)
                    .orElseGet(() -> new City(name, region, country, null));
            city.setIdentityKey(key);
            return cities.saveAndFlush(city);
        });
    }
    public record Country(String code, String name) {}
    public record Suggestion(String id, String label) {}
}
