package com.senac.viajaapi;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:destination-flow","spring.jpa.hibernate.ddl-auto=create-drop",
        "viaja.seed.enabled=false","viaja.locals.provider=google","viaja.jwt.secret=test-only-destination-secret-longer-than-thirty-two-bytes",
        "logging.level.root=ERROR","spring.main.banner-mode=off"})
class DestinationFlowTest {
    @MockitoBean GooglePlacesClient google;
    @MockitoBean AiGateway ai;
    @Autowired DestinationService destinations;
    @Autowired LocalImportService importer;
    @Autowired LocalRepository places;
    @Autowired CityRepository cities;
    @Autowired UserRepository users;
    @Autowired TripRepository trips;
    @Autowired TripLocalRepository stops;
    @Autowired AiController controller;

    @Test void importedDestinationAndPlacesSupportPlanningAndExplicitApplication() {
        assertThat(cities.count()).isZero();
        when(google.getPlace("paris")).thenReturn(Optional.of(place("paris","Paris","locality")));
        when(google.getPlace("museum")).thenReturn(Optional.of(place("museum","Musée","museum")));
        City city=destinations.importCity("paris");
        assertThat(destinations.importCity("paris").getId()).isEqualTo(city.getId());
        assertThat(city.getCountry()).isEqualTo("France");
        var imported=importer.importPlace("google:museum");
        var stored=places.findById(Long.valueOf(imported.getId())).orElseThrow();
        assertThat(stored.getCityId()).isEqualTo(city.getId());
        assertThat(stored.getLat()).isEqualByComparingTo("48.8606111");
        assertThat(stored.getPhotoName()).hasSize(1024);
        when(google.discover(anyString(),eq("tourist_attraction"),isNull(),isNull(),eq(20),isNull()))
                .thenReturn(new GooglePlacesResponse(List.of(place("garden","Jardin","tourist_attraction")),null));
        when(ai.configured()).thenReturn(true);
        when(ai.respond(anyString(),anyString(),anyList())).thenAnswer(invocation->{
            var catalog=places.findByCityIdOrderByNameAsc(city.getId());
            Local candidate=catalog.stream().filter(p->"garden".equals(p.getSourceId())).findFirst().orElseThrow();
            return new AiGateway.Result("Voici votre proposition",List.of(new ItineraryController.Stop(candidate.getId(),1,1,null,null,false)));
        });
        LocalDateTime now=LocalDateTime.now();
        var user=users.saveAndFlush(new User("Traveler","destination@example.invalid","hash","tourism",now,now));
        var trip=trips.saveAndFlush(new Trip(user.getId(),city.getId(),"Paris trip","tourism",null,null,null,"planned",now,now));
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user.getEmail(),"",List.of()));
        try {
            String session=UUID.randomUUID().toString(),request=UUID.randomUUID().toString();
            controller.create(session,new AiController.SessionWrite(trip.getId()));
            var turn=controller.message(session,new AiController.Message(request,"Plan my visit","plan",1,"tourism","Equilibrado"));
            assertThat(turn.stops()).hasSize(1);
            assertThat(stops.findById_TripIdOrderByDayAscOrderIndexAsc(trip.getId())).isEmpty();
            assertThat(controller.apply(session,request).applied()).isTrue();
            controller.apply(session,request);
            assertThat(stops.findById_TripIdOrderByDayAscOrderIndexAsc(trip.getId())).hasSize(1);
            assertThat(places.count()).isEqualTo(2);
        } finally { SecurityContextHolder.clearContext(); }
    }
    @Test void countriesAreRealAndInvalidCountryNeverReachesGoogle() {
        assertThat(destinations.countries()).anyMatch(country->country.code().equals("FR"));
        assertThatThrownBy(()->destinations.search("Paris","XX")).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(google);
    }
    private GooglePlace place(String id,String name,String type) {
        return new GooglePlace(id,new GoogleText(name,"fr"),name+", Paris, France",List.of(
                new GoogleAddressComponent("Paris","Paris",List.of("locality")),
                new GoogleAddressComponent("Île-de-France","IDF",List.of("administrative_area_level_1")),
                new GoogleAddressComponent("France","FR",List.of("country"))),
                new GoogleLocation(48.8606111,2.3376444),type,List.of(type),4.7,23,null,null,null,null,null,null,
                List.of(new GooglePhoto("p".repeat(1024),100,100,List.of())));
    }
}
