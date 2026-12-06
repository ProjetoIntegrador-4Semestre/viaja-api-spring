package com.senac.viajaapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;

class GoogleDiscoveryTest {

    @Test
    void filtersGoogleResultsByCityAndCarriesContinuationWithoutWritingToTheCatalog() {
        var client = mock(GooglePlacesClient.class);
        when(client.isConfigured()).thenReturn(true);
        var google = new GoogleLocalProvider(client, new GooglePlaceMapper());
        var mockProvider = mock(LocalProvider.class);
        when(mockProvider.source()).thenReturn(LocalSource.MOCK);
        var router = new ProviderRouter(List.of(google, mockProvider), "auto", client);
        var cities = mock(CityRepository.class);
        when(cities.findById(1L)).thenReturn(java.util.Optional.of(new City("Sao Paulo", "SP", "Brasil", null)));
        var catalog = mock(LocalRepository.class);
        var controller = new DiscoveryController(catalog, cities, null, null, null, router, google);
        when(client.discover("Museus, Sao Paulo, SP, Brasil", "museum", 4f, null, 20, "continuation"))
                .thenReturn(new GooglePlacesResponse(List.of(place("masp", "São Paulo", 4.8),
                        place("neighbor", "Osasco", 4.8), place("low-rating", "São Paulo", 3.2)), "next"));

        var result = controller.search("", 1L, "museum", null, 4f, "relevance", 1, 20, "continuation", null);

        assertThat(result.places()).extracting(PlaceResponse::getId).containsExactly("google:masp");
        assertThat(result.hasMore()).isTrue();
        assertThat(result.nextPageToken()).isEqualTo("next");
        assertThat(controller.options().source()).isEqualTo("google");
        verifyNoInteractions(catalog);
    }

    @Test
    void requiresExplicitSelectionForDemoData() {
        var client = mock(GooglePlacesClient.class);
        var google = mock(LocalProvider.class);
        when(google.source()).thenReturn(LocalSource.GOOGLE);
        var demo = mock(LocalProvider.class);
        when(demo.source()).thenReturn(LocalSource.MOCK);

        assertThat(new ProviderRouter(List.of(google, demo), "auto", client).defaultSource())
                .isEqualTo(LocalSource.GOOGLE);
        when(client.isConfigured()).thenReturn(true);
        assertThat(new ProviderRouter(List.of(google, demo), "mock", client).defaultSource())
                .isEqualTo(LocalSource.MOCK);
    }

    private GooglePlace place(String id, String city, double rating) {
        return new GooglePlace(id, new GoogleText(id, "pt-BR"), null, List.of(
                new GoogleAddressComponent(city, city, List.of("administrative_area_level_2")),
                new GoogleAddressComponent("São Paulo", "SP", List.of("administrative_area_level_1")),
                new GoogleAddressComponent("Brasil", "BR", List.of("country"))),
                null, "museum", List.of("museum"), rating, null, null, null, null, null, null, null, null);
    }
}
