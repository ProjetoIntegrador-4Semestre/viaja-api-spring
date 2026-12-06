package com.senac.viajaapi;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class LocalImportService {

    private final ProviderRouter providerRouter;
    private final LocalRepository repository;
    private final LocalResponseMapper mapper;

    public LocalImportService(ProviderRouter providerRouter, LocalRepository repository, LocalResponseMapper mapper) {
        this.providerRouter = providerRouter;
        this.repository = repository;
        this.mapper = mapper;
    }

    @org.springframework.beans.factory.annotation.Autowired
    private DestinationService destinations;

    @Transactional
    public PlaceResponse importPlace(String id) {
        if (id != null && id.startsWith("google:")) {
            var stored = repository.findBySourceAndSourceId(LocalSource.GOOGLE, id.substring("google:".length()));
            if (stored.isPresent() && stored.get().getCityId() != null) return mapper.toResponse(stored.get());
        }
        PlaceResponse place = providerRouter.getById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Place was not found"));
        LocalSource source = LocalSource.fromValue(place.getSource());
        String sourceId = place.getSourceId();
        if (sourceId == null || sourceId.isBlank()) throw new IllegalArgumentException("Provider place id is required");
        return repository.findBySourceAndSourceId(source, sourceId)
                .map(existing -> {
                    if (existing.getCityId() == null && destinations != null && place.getCity() != null && place.getCountry() != null) {
                        existing.setCityId(destinations.findOrCreate(place.getCity(), place.getState(), place.getCountry()).getId());
                        repository.save(existing);
                    }
                    return mapper.toResponse(existing);
                })
                .orElseGet(() -> mapper.toResponse(repository.save(toLocal(place, source, sourceId))));
    }

    public PlaceResponse importCandidate(PlaceResponse place, Long cityId) {
        LocalSource source = LocalSource.fromValue(place.getSource());
        var existing = repository.findBySourceAndSourceId(source, place.getSourceId());
        Local local = existing.orElseGet(() -> toLocal(place, source, place.getSourceId()));
        if (local.getCityId() == null) local.setCityId(cityId);
        if (!cityId.equals(local.getCityId())) throw new IllegalArgumentException("Candidate belongs to another city");
        return mapper.toResponse(repository.saveAndFlush(local));
    }

    private Local toLocal(PlaceResponse place, LocalSource source, String sourceId) {
        LocalDateTime now = LocalDateTime.now();
        Local local = new Local();
        if (destinations != null && place.getCity() != null && place.getCountry() != null)
            local.setCityId(destinations.findOrCreate(place.getCity(), place.getState(), place.getCountry()).getId());
        local.setType(place.getCategories() == null || place.getCategories().isEmpty() ? null : place.getCategories().get(0));
        local.setName(place.getName());
        local.setAddress(place.getAddress());
        local.setLat(place.getLat() == null ? null : BigDecimal.valueOf(place.getLat()));
        local.setLng(place.getLng() == null ? null : BigDecimal.valueOf(place.getLng()));
        local.setPrice(place.getPrice());
        local.setRating(place.getRating());
        local.setRatingCount(place.getRatingCount());
        local.setOpeningHours(place.getOpeningHours());
        local.setDescription(place.getDescription());
        local.setPhone(place.getPhone());
        local.setWebsite(place.getWebsite());
        local.setGoogleMapsUri(place.getGoogleMapsUri());
        local.setPhotoName(place.getPhotoName());
        local.setPriceHint(place.getPriceHint());
        local.setSource(source);
        local.setSourceId(sourceId);
        local.setCreatedAt(now);
        local.setUpdatedAt(now);
        return local;
    }
}
