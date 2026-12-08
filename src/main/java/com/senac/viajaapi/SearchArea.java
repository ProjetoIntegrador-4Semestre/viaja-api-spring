package com.senac.viajaapi;

import java.util.Map;

public record SearchArea(double south, double west, double north, double east) {
    public SearchArea {
        if (!Double.isFinite(south) || !Double.isFinite(west) || !Double.isFinite(north) || !Double.isFinite(east)
                || south < -90 || north > 90 || south >= north || west < -180 || west > 180 || east < -180 || east > 180 || west == east)
            throw new IllegalArgumentException("Invalid map area");
    }
    public boolean contains(Double latitude, Double longitude) {
        return latitude != null && longitude != null && latitude >= south && latitude <= north
                && (west <= east ? longitude >= west && longitude <= east : longitude >= west || longitude <= east);
    }
    public Map<String, Object> restriction() {
        return Map.of("rectangle", Map.of("low", Map.of("latitude", south, "longitude", west),
                "high", Map.of("latitude", north, "longitude", east)));
    }
}
