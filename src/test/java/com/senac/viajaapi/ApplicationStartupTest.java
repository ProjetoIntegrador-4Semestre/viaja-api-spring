package com.senac.viajaapi;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;

@SpringBootTest(properties={"viaja.seed.enabled=true","viaja.locals.provider=mock","spring.datasource.url=jdbc:h2:mem:startup-test","spring.jpa.hibernate.ddl-auto=create-drop"})
class ApplicationStartupTest {

    @Autowired
    private LocalRepository localRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private TripLocalRepository tripLocalRepository;

    @Autowired
    private SavedLocalRepository savedLocalRepository;

    @Autowired
    private TripChecklistRepository tripChecklistRepository;

    @Autowired
    private TripExpenseRepository tripExpenseRepository;

    @Test
    void loadsSeedAndBrazilCatalogUsingCanonicalSources() {
        assertThat(localRepository.findAll())
                .hasSize(76)
                .allMatch(local -> local.getSource() == LocalSource.MOCK);
    }

    @Test
    void loadsRichDemoDataForRafael() {
        User rafael = userRepository.findByEmail("rafael@email.com").orElseThrow();
        var trips = tripRepository.findByUserId(rafael.getId(), Pageable.unpaged()).getContent();

        assertThat(trips).hasSize(8);
        assertThat(trips).allSatisfy(trip -> assertThat(
                tripLocalRepository.findById_TripIdOrderByDayAscOrderIndexAsc(trip.getId())).hasSize(3));
        assertThat(savedLocalRepository.findByUserId(rafael.getId(), Pageable.unpaged()).getContent()).hasSize(12);
        assertThat(trips).allSatisfy(trip -> {
            assertThat(tripChecklistRepository.findByTripIdOrderByCreatedAtAscIdAsc(trip.getId())).hasSize(3);
            assertThat(tripExpenseRepository.findByTripIdOrderByExpenseDateDescCreatedAtDescIdAsc(trip.getId())).hasSize(3);
        });
    }
}
