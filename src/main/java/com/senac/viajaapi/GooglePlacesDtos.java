package com.senac.viajaapi;

import java.util.List;

record GooglePlacesResponse(List<GooglePlace> places, String nextPageToken) {
}

record GooglePlace(
        String id,
        GoogleText displayName,
        String formattedAddress,
        List<GoogleAddressComponent> addressComponents,
        GoogleLocation location,
        String primaryType,
        List<String> types,
        Double rating,
        Integer userRatingCount,
        String priceLevel,
        GoogleOpeningHours regularOpeningHours,
        String nationalPhoneNumber,
        String websiteUri,
        String googleMapsUri,
        GoogleText editorialSummary,
        List<GooglePhoto> photos,
        GoogleViewport viewport) {
    GooglePlace(
        String id,
        GoogleText displayName,
        String formattedAddress,
        List<GoogleAddressComponent> addressComponents,
        GoogleLocation location,
        String primaryType,
        List<String> types,
        Double rating,
        Integer userRatingCount,
        String priceLevel,
        GoogleOpeningHours regularOpeningHours,
        String nationalPhoneNumber,
        String websiteUri,
        String googleMapsUri,
        GoogleText editorialSummary,
        List<GooglePhoto> photos) {
        this(id, displayName, formattedAddress, addressComponents, location, primaryType, types, rating, userRatingCount, priceLevel, regularOpeningHours, nationalPhoneNumber, websiteUri, googleMapsUri, editorialSummary, photos, null);
    }
}

record GoogleText(String text, String languageCode) {
}

record GoogleLocation(Double latitude, Double longitude) {
}

record GoogleOpeningHours(Boolean openNow, List<String> weekdayDescriptions) {
}

record GoogleAddressComponent(String longText, String shortText, List<String> types) {
}

record GoogleAuthorAttribution(String displayName, String uri, String photoUri) {
}

record GooglePhoto(String name, Integer widthPx, Integer heightPx, List<GoogleAuthorAttribution> authorAttributions, String googleMapsUri) {
    GooglePhoto(String name, Integer widthPx, Integer heightPx, List<GoogleAuthorAttribution> authorAttributions) {
        this(name, widthPx, heightPx, authorAttributions, null);
    }
}

record GooglePhotoMedia(String photoUri) {
}

record GoogleViewport(GoogleLocation low, GoogleLocation high) {}
