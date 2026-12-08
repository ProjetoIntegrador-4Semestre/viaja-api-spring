package com.senac.viajaapi;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class GoogleExplorationTest {
    @Test
    void excludesTerritoriesButKeepsAttractionsAndIncompleteAddresses() {
        var client = mock(GooglePlacesClient.class);
        var provider = new GoogleLocalProvider(client, new GooglePlaceMapper());
        var city = new City("Paris", "IDF", "France", null);
        var area = new SearchArea(48.8, 2.2, 48.9, 2.4);
        city.setSearchArea(area);
        var museum = place("museum", "museum", List.of("museum", "point_of_interest"));
        var territory = place("city", "locality", List.of("locality", "political"));
        when(client.discover("atrações turísticas, Paris, IDF, France", null, null, null, 20, null, area))
                .thenReturn(new GooglePlacesResponse(List.of(territory, museum), "page-two"));
        var result = provider.discover("", city, null, null, null, 0, 20, null, "relevance");
        assertThat(result.places()).extracting(PlaceResponse::getId).containsExactly("google:museum");
        assertThat(result.nextPageToken()).isEqualTo("page-two");
        assertThat(result.total()).isEqualTo(-1);
        assertThat(GoogleLocalProvider.isVisitable(place("country", null, List.of("country", "political")))).isFalse();
    }

    @Test
    void preservesEveryPhotoAndItsAuthors() {
        var result = new GooglePlaceMapper().toResponse(place("museum", "museum", List.of("museum")));
        assertThat(result.getPhotos()).hasSize(2);
        assertThat(result.getPhotos().get(0).authors()).extracting(PlaceResponse.Author::displayName).containsExactly("Ana", "Bia");
        assertThat(result.getPhotos().get(1).name()).isEqualTo("places/museum/photos/second");
        assertThat(result.getPhotoName()).isEqualTo(result.getPhotos().get(0).name());
    }

    @Test
    void validatesMapBoundsAndPassesFiltersAndContinuationTogether() {
        assertThatThrownBy(() -> new SearchArea(Double.NaN, 1, 2, 3)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SearchArea(10, 1, 2, 3)).isInstanceOf(IllegalArgumentException.class);
        var area = new SearchArea(48.8, 2.2, 48.9, 2.4);
        assertThat(area.contains(48.85, 2.3)).isTrue();
        assertThat(area.contains(49.0, 2.3)).isFalse();
        assertThat(new SearchArea(-10, 170, 10, -170).contains(0.0, -179.0)).isTrue();
        var client = mock(GooglePlacesClient.class);
        when(client.discover("Museus", "museum", 4f, "PRICE_LEVEL_FREE", 20, "next", area))
                .thenReturn(new GooglePlacesResponse(List.of(place("museum", "museum", List.of("museum"))), null));
        var result = new GoogleLocalProvider(client, new GooglePlaceMapper()).area("", "museum", 4f, "PRICE_LEVEL_FREE", 1, "next", area);
        assertThat(result.places()).hasSize(1);
        assertThat(result.hasMore()).isFalse();
        verify(client).discover("Museus", "museum", 4f, "PRICE_LEVEL_FREE", 20, "next", area);
    }

    private GooglePlace place(String id, String primary, List<String> types) {
        return new GooglePlace(id, new GoogleText(id, "en"), null, null, new GoogleLocation(48.85, 2.3),
                primary, types, 4.8, 100, null, null, null, null, null, null,
                List.of(new GooglePhoto("places/museum/photos/first", 1000, 800,
                        List.of(new GoogleAuthorAttribution("Ana", "https://example.com/a", null),
                                new GoogleAuthorAttribution("Bia", "https://example.com/b", null))),
                        new GooglePhoto("places/museum/photos/second", 1000, 800, List.of())));
    }
}
