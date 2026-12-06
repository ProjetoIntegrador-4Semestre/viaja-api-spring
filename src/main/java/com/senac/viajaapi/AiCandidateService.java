package com.senac.viajaapi;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AiCandidateService {
    private final CityRepository cities;
    private final LocalRepository places;
    private final ProviderRouter router;
    private final GoogleLocalProvider google;
    private final LocalImportService importer;
    public AiCandidateService(CityRepository cities, LocalRepository places, ProviderRouter router,
            GoogleLocalProvider google, LocalImportService importer) {
        this.cities=cities; this.places=places; this.router=router; this.google=google; this.importer=importer;
    }
    public List<Local> candidates(Trip trip) {
        if (router.defaultSource() != LocalSource.GOOGLE) return places.findByCityIdOrderByNameAsc(trip.getCityId());
        City city=cities.findById(trip.getCityId()).orElseThrow();
        var result=google.discover("",city,"tourist_attraction",null,null,0,20,null,"relevance");
        for (var candidate:result.places().stream().limit(20).toList()) importer.importCandidate(candidate,city.getId());
        var available=places.findByCityIdOrderByNameAsc(city.getId()).stream().filter(place->place.getSource()==LocalSource.GOOGLE).toList();
        if(available.isEmpty())throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"No verified places available for this destination");
        return available;
    }
}
