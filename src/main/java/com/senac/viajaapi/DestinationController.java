package com.senac.viajaapi;

import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/discovery/destinations")
public class DestinationController {
    private final DestinationService destinations;
    public DestinationController(DestinationService destinations) { this.destinations = destinations; }
    @GetMapping("/countries") public List<DestinationService.Country> countries() { return destinations.countries(); }
    @GetMapping("/cities") public List<DestinationService.Suggestion> cities(@RequestParam String q, @RequestParam(required=false) String country) {
        return destinations.search(q, country);
    }
    @PostMapping("/cities") public City importCity(@RequestBody ImportCity request) { return destinations.importCity(request.id()); }
    public record ImportCity(String id) {}
}
