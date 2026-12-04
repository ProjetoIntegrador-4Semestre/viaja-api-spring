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
        List<GooglePhoto> photos) {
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

record GooglePhoto(String name, Integer widthPx, Integer heightPx, List<GoogleAuthorAttribution> authorAttributions) {
}

record GooglePhotoMedia(String photoUri) {
}
