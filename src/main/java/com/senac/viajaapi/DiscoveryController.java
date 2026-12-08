package com.senac.viajaapi;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
@RestController
@RequestMapping("/discovery")
public class DiscoveryController {
    static final Map<String, String> GOOGLE_TYPES = Map.ofEntries(
            Map.entry("tourist_attraction", "Atrações turísticas"), Map.entry("museum", "Museus"),
            Map.entry("park", "Parques"), Map.entry("beach", "Praias"), Map.entry("restaurant", "Restaurantes"),
            Map.entry("cafe", "Cafés"), Map.entry("bar", "Bares"), Map.entry("hotel", "Hotéis"),
            Map.entry("shopping_mall", "Shopping centers"), Map.entry("aquarium", "Aquários"),
            Map.entry("art_gallery", "Galerias de arte"), Map.entry("zoo", "Zoológicos"));
    private static final Set<String> PRICE_LEVELS = Set.of("PRICE_LEVEL_FREE", "PRICE_LEVEL_INEXPENSIVE", "PRICE_LEVEL_MODERATE",
            "PRICE_LEVEL_EXPENSIVE", "PRICE_LEVEL_VERY_EXPENSIVE");
    @org.springframework.beans.factory.annotation.Autowired
    private DestinationService destinations;
    private final ProviderRouter router;
    private final GoogleLocalProvider google;
    private final LocalRepository places;
    private final CityRepository cities;
    private final MediaRepository media;
    private final ReviewRepository reviews;
    private final TripAccess access;
    public DiscoveryController(LocalRepository places,CityRepository cities,MediaRepository media,ReviewRepository reviews,TripAccess access){
        this(places, cities, media, reviews, access, null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public DiscoveryController(LocalRepository places, CityRepository cities, MediaRepository media,
            ReviewRepository reviews, TripAccess access, ProviderRouter router, GoogleLocalProvider google) {
        this.router = router;
        this.google = google;
        this.places=places;
        this.cities=cities;
        this.media=media;
        this.reviews=reviews;
        this.access=access;
    }
    public static String normalized(String text){
        return Normalizer.normalize(text==null?"":text,Normalizer.Form.NFD).replaceAll("\\p{M}","").trim().toLowerCase(Locale.ROOT);
    }
    @GetMapping("/options") public Options options(){
        if (usesGoogle()) return new Options(List.of(), GOOGLE_TYPES.keySet().stream().sorted().toList(), "google");
        return new Options(cities.findAll(), places.findAll().stream().filter(this::isCatalogPlace)
                .map(Local::getType).filter(Objects::nonNull).distinct().sorted().toList(), "mock");
    }
    private boolean usesGoogle() {
        return router != null && router.defaultSource() == LocalSource.GOOGLE;
    }

    private boolean isCatalogPlace(Local place) {
        return place.getSource() != LocalSource.GOOGLE;
    }

    public DiscoveryPage search(String q, Long cityId, String type, Integer maxPrice, Float minRating,
            String sort, int page, int size) {
        return search(q, cityId, type, maxPrice, minRating, sort, page, size, null, null, null);
    }

    public DiscoveryPage search(String q, Long cityId, String type, Integer maxPrice, Float minRating,
            String sort, int page, int size, String pageToken, String priceLevel) {
        return search(q, cityId, type, maxPrice, minRating, sort, page, size, pageToken, priceLevel, null);
    }
    @GetMapping("/places") public DiscoveryPage search(@RequestParam(defaultValue="")String q,@RequestParam(required=false)Long cityId,@RequestParam(required=false)String type,@RequestParam(required=false)Integer maxPrice,@RequestParam(required=false)Float minRating,@RequestParam(defaultValue="relevance")String sort,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,
            @RequestParam(required=false)String pageToken,@RequestParam(required=false)String priceLevel,@RequestParam(required=false)String destinationId){
        if(page<0||size<1||size>100||maxPrice!=null&&maxPrice<0||minRating!=null&&(!Float.isFinite(minRating)||minRating<0||minRating>5)||q.length()>200||!Set.of("name","rating","price","relevance").contains(sort))throw new IllegalArgumentException("Invalid search");
        if (usesGoogle()) {
            if (page > 0 && (pageToken == null || pageToken.isBlank())) {
                return new DiscoveryPage(List.of(), 0, page, false, null);
            }
            if (maxPrice != null || !"relevance".equals(sort)
                    || priceLevel != null && !PRICE_LEVELS.contains(priceLevel)
                    || type != null && !GOOGLE_TYPES.containsKey(type)
                    || pageToken != null && pageToken.length() > 4096) {
                throw new IllegalArgumentException("Unsupported Google Places filter");
            }
            City city = cityId == null ? null : cities.findById(cityId)
                    .orElseThrow(() -> new IllegalArgumentException("City not found"));
            if (destinationId != null) city = destinations.resolve(destinationId);
            return google.discover(q, city, type, minRating, priceLevel, page, size, pageToken, sort);
        }
        Map<Long,String> cityNames=new HashMap<>();
        cities.findAll().forEach(c->cityNames.put(c.getId(),c.getName()));
        var filtered=places.findAll().stream().filter(this::isCatalogPlace).filter(p->cityId==null||cityId.equals(p.getCityId())).filter(p->type==null||normalized(type).equals(normalized(p.getType())))
        .filter(p->maxPrice==null||p.getPrice()!=null&&p.getPrice()<=maxPrice).filter(p->minRating==null||p.getRating()!=null&&p.getRating()>=minRating)
        .filter(p->normalized(p.getName()+" "+p.getAddress()+" "+cityNames.get(p.getCityId())).contains(normalized(q)));
        Comparator<Local> order=switch(sort){
            case "price"->Comparator.comparing(Local::getPrice,Comparator.nullsLast(Integer::compareTo));
            case "rating"->Comparator.comparing(Local::getRating,Comparator.nullsLast(Comparator.reverseOrder()));
            default->Comparator.comparing(p->normalized(p.getName()));
        };
        var result=filtered.sorted(order.thenComparing(Local::getId)).toList();
        long offset=(long)page*size;
        return new DiscoveryPage(result.stream().skip(offset).limit(size).map(this::view).toList(),result.size(),page,offset+size<result.size(),null);
    }
    @GetMapping("/area") public DiscoveryPage area(@RequestParam(defaultValue="") String q,
            @RequestParam(required=false) String type, @RequestParam(required=false) Float minRating,
            @RequestParam(required=false) String priceLevel, @RequestParam(defaultValue="0") int page,
            @RequestParam(required=false) String pageToken, @RequestParam double south, @RequestParam double west,
            @RequestParam double north, @RequestParam double east) {
        if (!usesGoogle() || q.length() > 200 || page < 0 || page > 0 && (pageToken == null || pageToken.isBlank())
                || type != null && !GOOGLE_TYPES.containsKey(type) || priceLevel != null && !PRICE_LEVELS.contains(priceLevel)
                || minRating != null && (!Float.isFinite(minRating) || minRating < 0 || minRating > 5)
                || pageToken != null && pageToken.length() > 4096) throw new IllegalArgumentException("Invalid area search");
        return google.area(q, type, minRating, priceLevel, page, pageToken, new SearchArea(south, west, north, east));
    }

    public PlaceResponse view(Local p){
        var v=new PlaceResponse(p.getId().toString(),p.getSource()==null?null:p.getSource().value(),p.getSourceId(),p.getName(),p.getAddress(),p.getLat()==null?null:p.getLat().doubleValue(),p.getLng()==null?null:p.getLng().doubleValue(),p.getType()==null?List.of():List.of(p.getType()),p.getRating(),p.getRatingCount(),p.getPrice(),p.getPrice()==null?null:"Valor informado no catálogo; consulte a unidade e o estabelecimento.",null,null,List.of());
        v.setDescription(p.getDescription());
        v.setWebsite(p.getWebsite());
        cities.findById(p.getCityId()).ifPresent(city->{v.setCity(city.getName());v.setState(city.getState());v.setCountry(city.getCountry());});
        java.util.stream.Stream.concat(media.findByEntityTypeAndEntityId("local",p.getId()).stream(),media.findByEntityTypeAndEntityId("place",p.getId()).stream()).map(Media::getUrl).filter(url->url!=null&&url.startsWith("https://")).findFirst().ifPresent(v::setPhotoUrl);
        return v;
    }
    @PutMapping("/places/{id}/rating") @Transactional public Rating rate(@PathVariable Long id,@Valid @RequestBody RatingWrite request){
        Long user=access.currentUserId();
        Local p=places.findForUpdate(id).orElseThrow(()->new IllegalArgumentException("Place not found"));
        var review=reviews.findByLocalIdAndUserId(id,user).orElseGet(()->{
            var r=new Review(id,request.rating(),LocalDateTime.now());
            r.setUserId(user);
            return r;
        });
        review.setRating(request.rating());
        reviews.saveAndFlush(review);
        var all=reviews.findByLocalId(id,org.springframework.data.domain.Pageable.unpaged()).getContent();
        p.setRating((float)all.stream().mapToInt(Review::getRating).average().orElseThrow());
        p.setRatingCount(all.size());
        places.save(p);
        return new Rating(p.getRating(),p.getRatingCount());
    }
    public record Options(List<City> cities,List<String> types,String source){
    } public record DiscoveryPage(List<PlaceResponse> places,long total,int page,boolean hasMore,String nextPageToken){
    } public record Rating(float rating,int count){
    } public record RatingWrite(@Min(1)@Max(5) int rating){
    }
}
