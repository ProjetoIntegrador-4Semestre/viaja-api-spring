package com.senac.viajaapi;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class GooglePlaceMapper {

    public PlaceResponse toResponse(GooglePlace place) {
        PlaceResponse response = new PlaceResponse(
                LocalSource.GOOGLE.value() + ":" + place.id(),
                LocalSource.GOOGLE.value(),
                place.id(),
                place.displayName() == null ? "" : place.displayName().text(),
                place.formattedAddress(),
                place.location() == null ? null : place.location().latitude(),
                place.location() == null ? null : place.location().longitude(),
                categories(place),
                place.rating() == null ? null : place.rating().floatValue(),
                place.userRatingCount(),
                null,
                priceHint(place.priceLevel()),
                null,
                place.regularOpeningHours() == null ? null : place.regularOpeningHours().openNow(),
                new ArrayList<>()
        );
        response.setDescription(place.editorialSummary() == null ? null : place.editorialSummary().text());
        response.setWebsite(place.websiteUri());
        response.setPhone(place.nationalPhoneNumber());
        response.setOpeningHours(openingHours(place.regularOpeningHours()));
        response.setGoogleMapsUri(place.googleMapsUri());
        response.setCity(component(place, List.of("locality", "postal_town", "administrative_area_level_2"), false));
        response.setState(component(place, List.of("administrative_area_level_1"), true));
        response.setCountry(component(place, List.of("country"), false));
        if (place.photos() != null && !place.photos().isEmpty()) {
            response.setPhotos(place.photos().stream().filter(photo -> photo.name() != null).map(photo ->
                    new PlaceResponse.Photo(photo.name(), photo.authorAttributions() == null ? List.of() :
                            photo.authorAttributions().stream().map(author -> new PlaceResponse.Author(author.displayName(), author.uri())).toList(), photo.googleMapsUri())).toList());
            GooglePhoto photo = place.photos().get(0);
            response.setPhotoName(photo.name());
            if (photo.authorAttributions() != null && !photo.authorAttributions().isEmpty()) {
                GoogleAuthorAttribution attribution = photo.authorAttributions().get(0);
                response.setPhotoAttribution(attribution.displayName());
                response.setPhotoAttributionUri(attribution.uri());
            }
        }
        return response;
    }

    private String component(GooglePlace place, List<String> acceptedTypes, boolean preferShortText) {
        if (place.addressComponents() == null) return null;
        for (String type : acceptedTypes) {
            var value = place.addressComponents().stream()
                    .filter(item -> item.types() != null && item.types().contains(type))
                    .map(item -> preferShortText && item.shortText() != null ? item.shortText() : item.longText())
                    .filter(item -> item != null && !item.isBlank()).findFirst();
            if (value.isPresent()) return value.get();
        }
        return null;
    }

    private List<String> categories(GooglePlace place) {
        var categories = new java.util.LinkedHashSet<String>();
        if (place.primaryType() != null) categories.add(place.primaryType());
        if (place.types() != null) categories.addAll(place.types());
        return List.copyOf(categories);
    }

    private String openingHours(GoogleOpeningHours hours) {
        if (hours == null || hours.weekdayDescriptions() == null) return null;
        return String.join("\n", hours.weekdayDescriptions());
    }

    private String priceHint(String priceLevel) {
        if (priceLevel == null) return null;
        return switch (priceLevel) {
            case "PRICE_LEVEL_FREE" -> "Free";
            case "PRICE_LEVEL_INEXPENSIVE" -> "$";
            case "PRICE_LEVEL_MODERATE" -> "$$";
            case "PRICE_LEVEL_EXPENSIVE" -> "$$$";
            case "PRICE_LEVEL_VERY_EXPENSIVE" -> "$$$$";
            default -> null;
        };
    }
}
