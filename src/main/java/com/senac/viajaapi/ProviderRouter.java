package com.senac.viajaapi;

import java.net.URI;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ProviderRouter {

    private final Map<LocalSource, LocalProvider> providers;
    private final LocalSource defaultSource;

    public ProviderRouter(List<LocalProvider> providers, String source) {
        this(providers, source, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ProviderRouter(List<LocalProvider> providers,
            @Value("${viaja.locals.provider:auto}") String defaultSource, GooglePlacesClient google) {
        this.providers = new EnumMap<>(LocalSource.class);
        providers.forEach(provider -> this.providers.put(provider.source(), provider));
        this.defaultSource = "auto".equalsIgnoreCase(defaultSource.trim())
                ? LocalSource.GOOGLE
                : LocalSource.fromValue(defaultSource);
        provider(this.defaultSource);
    }

    public List<PlaceResponse> search(LocalSearchRequest request) {
        return provider(defaultSource).search(request);
    }

    public Optional<PlaceResponse> getById(String id) {
        if (id != null && id.matches("\\d+")) {
            var stored = provider(LocalSource.MOCK).getById(id);
            if (stored.isPresent() && "google".equals(stored.get().getSource()) && stored.get().getSourceId() != null) {
                var fresh = provider(LocalSource.GOOGLE).getById(stored.get().getSourceId());
                fresh.ifPresent(place -> place.setLocalId(Long.valueOf(id)));
                return fresh;
            }
            return stored;
        }
        int separator = id == null ? -1 : id.indexOf(':');
        if (separator > 0 && separator < id.length() - 1) {
            LocalSource source = LocalSource.fromValue(id.substring(0, separator));
            return provider(source).getById(id.substring(separator + 1));
        }
        return provider(defaultSource).getById(id);
    }

    public List<PlaceResponse> searchNearby(NearbySearchRequest request) {
        return provider(defaultSource).searchNearby(request);
    }

    public Optional<URI> resolvePhoto(String photoName, int maxWidthPx) {
        LocalSource source = photoName != null && photoName.startsWith("places/")
                ? LocalSource.GOOGLE : defaultSource;
        return provider(source).resolvePhoto(photoName, maxWidthPx);
    }

    public LocalProvider provider(LocalSource source) {
        LocalProvider provider = providers.get(source);
        if (provider == null) throw new IllegalStateException("Local provider is not available: " + source.value());
        return provider;
    }

    public LocalSource defaultSource() {
        return defaultSource;
    }
}
