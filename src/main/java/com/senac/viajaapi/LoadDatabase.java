package com.senac.viajaapi;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Configuration
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "viaja.seed.enabled", havingValue = "true", matchIfMissing = true)
public class LoadDatabase {

    private static final Logger log = LoggerFactory.getLogger(LoadDatabase.class);

    @Bean
    @org.springframework.core.annotation.Order(2)
    CommandLineRunner initDatabase(UserRepository userRepository, CityRepository cityRepository,
            InterestRepository interestRepository, LocalRepository localRepository,
            LocalInterestRepository localInterestRepository, UserInterestRepository userInterestRepository,
            TripRepository tripRepository, TripLocalRepository tripLocalRepository,
            ReviewRepository reviewRepository, SubscriptionRepository subscriptionRepository,
            SavedLocalRepository savedLocalRepository, MediaRepository mediaRepository,
            TripMemoRepository tripMemoRepository, TripNoteRepository tripNoteRepository,
            TripChecklistRepository tripChecklistRepository, TripExpenseRepository tripExpenseRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {
            if (userRepository.count() != 0) return;
            LocalDateTime now = LocalDateTime.now();

            User rafael = userRepository.save(new User("Rafael Reis", "rafael@email.com",
                    passwordEncoder.encode("senha123"), "tourism", now, now));
            User maria = userRepository.save(new User("Maria Clara", "maria@email.com",
                    passwordEncoder.encode("senha123"), "work", now, now));
            User joao = userRepository.save(new User("Joao Silva", "joao@email.com",
                    passwordEncoder.encode("senha123"), "tourism", now, now));

            City rio = cityRepository.save(new City("Rio de Janeiro", "RJ", "Brasil", "https://exemplo.com/rio.jpg"));
            City sp = cityRepository.save(new City("Sao Paulo", "SP", "Brasil", "https://exemplo.com/sp.jpg"));
            City floripa = cityRepository.save(new City("Florianopolis", "SC", "Brasil", "https://exemplo.com/floripa.jpg"));

            Interest beach = interestRepository.save(new Interest("Praia", "natureza", now));
            Interest museum = interestRepository.save(new Interest("Museu", "cultura", now));
            Interest restaurant = interestRepository.save(new Interest("Restaurante", "gastronomia", now));
            Interest coffee = interestRepository.save(new Interest("Cafe", "gastronomia", now));
            interestRepository.save(new Interest("Hospedagem", "hospedagem", now));
            Interest work = interestRepository.save(new Interest("Trabalho", "trabalho", now));

            Local mar = savePlace(localRepository, rio, "attraction", "Museu de Arte do Rio",
                    "Praça Mauá, 5", "-22.8961", "-43.1819", 15000, 4.5f, 120,
                    "Museu dedicado à arte e à cultura visual brasileira.", "https://mar.org.br", now);
            Local ipanema = savePlace(localRepository, rio, "other", "Praia de Ipanema",
                    "Praia de Ipanema", "-22.9876", "-43.2218", 0, 4.7f, 850,
                    "Praia urbana entre o Arpoador e o Jardim de Alah.", null, now);
            Local sugarloaf = savePlace(localRepository, rio, "attraction", "Pão de Açúcar",
                    "Av. Pasteur, 520", "-22.9486", "-43.1566", 18500, 4.8f, 1320,
                    "Complexo de mirantes com acesso por bondinho.", "https://bondinho.com.br", now);
            Local selaron = savePlace(localRepository, rio, "attraction", "Escadaria Selarón",
                    "Rua Manuel Carneiro", "-22.9154", "-43.1792", 0, 4.6f, 940,
                    "Escadaria revestida por azulejos no bairro de Santa Teresa.", null, now);

            Local coworking = savePlace(localRepository, sp, "cafe", "Coworking Spaces",
                    "Av. Paulista, 1000", "-23.5606", "-46.6533", 3500, 4.2f, 60,
                    "Espaço demonstrativo de trabalho compartilhado.", "https://coworking.sp.br", now);
            Local masp = savePlace(localRepository, sp, "attraction", "Museu de Arte de São Paulo",
                    "Av. Paulista, 1578", "-23.5614", "-46.6559", 7500, 4.7f, 1800,
                    "Museu de arte conhecido pelo edifício suspenso na Avenida Paulista.", "https://masp.org.br", now);
            Local ibirapuera = savePlace(localRepository, sp, "other", "Parque Ibirapuera",
                    "Av. Pedro Álvares Cabral", "-23.5874", "-46.6576", 0, 4.8f, 2600,
                    "Parque urbano com áreas verdes, museus e espaços culturais.", null, now);

            Local mole = savePlace(localRepository, floripa, "other", "Praia Mole",
                    "Rod. Jorn. Manoel de Menezes", "-27.6041", "-48.4343", 0, 4.7f, 780,
                    "Praia conhecida pelas ondas e pela paisagem natural.", null, now);
            Local publicMarket = savePlace(localRepository, floripa, "restaurant", "Mercado Público de Florianópolis",
                    "Rua Jerônimo Coelho, 60", "-27.5965", "-48.5521", null, 4.6f, 610,
                    "Mercado histórico com boxes de gastronomia e produtos locais.", null, now);
            Local viewpoint = savePlace(localRepository, floripa, "attraction", "Mirante do Morro da Cruz",
                    "Morro da Cruz", "-27.5892", "-48.5310", 0, 4.5f, 340,
                    "Mirante com vista panorâmica da região central da ilha.", null, now);

            localInterestRepository.save(new LocalInterest(mar.getId(), museum.getId()));
            localInterestRepository.save(new LocalInterest(ipanema.getId(), beach.getId()));
            localInterestRepository.save(new LocalInterest(sugarloaf.getId(), beach.getId()));
            localInterestRepository.save(new LocalInterest(coworking.getId(), coffee.getId()));
            localInterestRepository.save(new LocalInterest(coworking.getId(), work.getId()));
            localInterestRepository.save(new LocalInterest(masp.getId(), museum.getId()));
            localInterestRepository.save(new LocalInterest(publicMarket.getId(), restaurant.getId()));

            userInterestRepository.save(new UserInterest(rafael.getId(), beach.getId(), now));
            userInterestRepository.save(new UserInterest(rafael.getId(), museum.getId(), now));
            userInterestRepository.save(new UserInterest(rafael.getId(), restaurant.getId(), now));
            userInterestRepository.save(new UserInterest(rafael.getId(), coffee.getId(), now));

            Trip rioTrip = saveTrip(tripRepository, rafael, rio, "Férias no Rio", "tourism",
                    "2026-12-01", "2026-12-05", 300000, "planned", now);
            addItinerary(tripLocalRepository, rioTrip, List.of(mar, ipanema, sugarloaf),
                    List.of("Visita guiada às 10h", "Levar canga e protetor solar", "Comprar ingressos antes"));

            Trip salvadorTrip = seedCatalogTrip(cityRepository, localRepository, tripRepository,
                    tripLocalRepository, rafael, "Salvador", "BA", "Verão em Salvador", "tourism",
                    "2026-01-12", "2026-01-16", 280000, "completed", now);
            Trip recifeTrip = seedCatalogTrip(cityRepository, localRepository, tripRepository,
                    tripLocalRepository, rafael, "Recife", "PE", "Cultura em Recife", "tourism",
                    "2026-04-20", "2026-04-24", 240000, "completed", now);
            Trip brasiliaTrip = seedCatalogTrip(cityRepository, localRepository, tripRepository,
                    tripLocalRepository, rafael, "Brasília", "DF", "Agenda em Brasília", "work",
                    "2026-07-06", "2026-07-09", 190000, "completed", now);
            Trip curitibaTrip = seedCatalogTrip(cityRepository, localRepository, tripRepository,
                    tripLocalRepository, rafael, "Curitiba", "PR", "Fim de semana em Curitiba", "tourism",
                    "2026-09-18", "2026-09-21", 210000, "completed", now);
            Trip fozTrip = seedCatalogTrip(cityRepository, localRepository, tripRepository,
                    tripLocalRepository, rafael, "Foz do Iguaçu", "PR", "Aventura em Foz", "tourism",
                    "2026-11-26", "2026-11-30", 360000, "active", now);
            Trip gramadoTrip = seedCatalogTrip(cityRepository, localRepository, tripRepository,
                    tripLocalRepository, rafael, "Gramado", "RS", "Natal em Gramado", "tourism",
                    "2026-12-15", "2026-12-19", 420000, "planned", now);
            Trip ouroPretoTrip = seedCatalogTrip(cityRepository, localRepository, tripRepository,
                    tripLocalRepository, rafael, "Ouro Preto", "MG", "História em Ouro Preto", "tourism",
                    "2027-01-22", "2027-01-25", 230000, "planned", now);

            Trip mariaTrip = saveTrip(tripRepository, maria, sp, "Viagem a trabalho SP", "work",
                    "2026-11-20", "2026-11-23", 150000, "completed", now);
            addItinerary(tripLocalRepository, mariaTrip, List.of(coworking, masp, ibirapuera),
                    List.of("Reunião de trabalho", "Visita após o expediente", "Caminhada no fim da tarde"));

            Trip joaoTrip = saveTrip(tripRepository, joao, floripa, "Fim de semana em Floripa", "tourism",
                    "2026-12-10", "2026-12-12", 200000, "planned", now);
            addItinerary(tripLocalRepository, joaoTrip, List.of(mole, publicMarket, viewpoint),
                    List.of("Chegar cedo", "Almoçar no mercado", "Ver o pôr do sol"));

            List<Local> savedPlaces = List.of(mar, ipanema, sugarloaf, selaron,
                    firstStop(salvadorTrip, tripLocalRepository, localRepository),
                    firstStop(recifeTrip, tripLocalRepository, localRepository),
                    firstStop(brasiliaTrip, tripLocalRepository, localRepository),
                    firstStop(curitibaTrip, tripLocalRepository, localRepository),
                    firstStop(fozTrip, tripLocalRepository, localRepository),
                    firstStop(gramadoTrip, tripLocalRepository, localRepository),
                    firstStop(ouroPretoTrip, tripLocalRepository, localRepository),
                    localRepository.findByCityIdOrderByIdAsc(fozTrip.getCityId()).get(1));
            savedPlaces.forEach(place -> savedLocalRepository.save(new SavedLocal(rafael.getId(), place.getId(), now)));

            reviewRepository.save(new Review(mar.getId(), 5, now));
            reviewRepository.save(new Review(ipanema.getId(), 4, now));
            reviewRepository.save(new Review(sugarloaf.getId(), 5, now));

            subscriptionRepository.save(new Subscription(rafael.getId(), "free", "active", 0,
                    LocalDate.now(), null, now));

            mediaRepository.save(new Media("local", mar.getId(), "https://exemplo.com/mar.jpg", "image", now));
            mediaRepository.save(new Media("trip", rioTrip.getId(), "https://exemplo.com/rio-trip.jpg", "image", now));

            saveTripDetails(tripNoteRepository, tripMemoRepository, tripLocalRepository, rioTrip,
                    "Confirmar os ingressos e separar roupas leves para todos os dias.", "Levar documento com foto.", now);
            saveTripDetails(tripNoteRepository, tripMemoRepository, tripLocalRepository, salvadorTrip,
                    "Experimentar a culinária local e reservar uma manhã para caminhar sem pressa.", "Chegar antes do movimento.", now);
            saveTripDetails(tripNoteRepository, tripMemoRepository, tripLocalRepository, recifeTrip,
                    "Organizar o roteiro entre Recife Antigo e os museus.", "Conferir horário de funcionamento.", now);
            saveTripDetails(tripNoteRepository, tripMemoRepository, tripLocalRepository, brasiliaTrip,
                    "Reuniões pela manhã e passeios próximos ao Eixo Monumental no fim do dia.", "Levar credencial da empresa.", now);
            saveTripDetails(tripNoteRepository, tripMemoRepository, tripLocalRepository, curitibaTrip,
                    "A previsão pode mudar; manter uma opção coberta em cada dia.", "Comprar ingresso online.", now);
            saveTripDetails(tripNoteRepository, tripMemoRepository, tripLocalRepository, fozTrip,
                    "Viagem atual: revisar os horários dos passeios e deixar capa de chuva na mochila.", "Levar água e capa de chuva.", now);
            saveTripDetails(tripNoteRepository, tripMemoRepository, tripLocalRepository, gramadoTrip,
                    "Reservar restaurantes com antecedência por causa do período de Natal.", "Separar agasalho para a noite.", now);
            saveTripDetails(tripNoteRepository, tripMemoRepository, tripLocalRepository, ouroPretoTrip,
                    "Usar calçados confortáveis para as ladeiras e dividir as igrejas por região.", "Começar o passeio cedo.", now);

            List<Trip> rafaelTrips = List.of(rioTrip, salvadorTrip, recifeTrip, brasiliaTrip,
                    curitibaTrip, fozTrip, gramadoTrip, ouroPretoTrip);
            for (int index = 0; index < rafaelTrips.size(); index++) {
                saveTripPlanning(tripChecklistRepository, tripExpenseRepository, rafaelTrips.get(index), index);
            }

            log.info("Seed concluído com catálogo demonstrativo e dados completos para a conta de Rafael");
        };
    }

    private static Local savePlace(LocalRepository repository, City city, String type, String name,
            String address, String lat, String lng, Integer price, Float rating, Integer ratingCount,
            String description, String website, LocalDateTime now) {
        return repository.save(new Local(city.getId(), type, name, address, new BigDecimal(lat),
                new BigDecimal(lng), price, rating, ratingCount, null, description, null, website,
                "mock", null, now, now));
    }

    private static Trip saveTrip(TripRepository repository, User user, City city, String name,
            String mode, String startDate, String endDate, Integer budget, String status, LocalDateTime now) {
        return repository.save(new Trip(user.getId(), city.getId(), name, mode, LocalDate.parse(startDate),
                LocalDate.parse(endDate), budget, status, now, now));
    }

    private static Trip seedCatalogTrip(CityRepository cityRepository, LocalRepository localRepository,
            TripRepository tripRepository, TripLocalRepository tripLocalRepository, User user,
            String cityName, String state, String tripName, String mode, String startDate, String endDate,
            Integer budget, String status, LocalDateTime now) {
        City city = cityRepository.findFirstByNameAndStateAndCountryOrderByIdAsc(cityName, state, "Brasil")
                .orElseThrow(() -> new IllegalStateException("Demo city not found: " + cityName));
        List<Local> places = localRepository.findByCityIdOrderByIdAsc(city.getId());
        if (places.size() < 3) throw new IllegalStateException("Demo city needs at least three places: " + cityName);
        Trip trip = saveTrip(tripRepository, user, city, tripName, mode, startDate, endDate, budget, status, now);
        addItinerary(tripLocalRepository, trip, places.subList(0, 3),
                List.of("Primeira parada do dia", "Visitar com calma", "Encerrar o roteiro neste local"));
        return trip;
    }

    private static void addItinerary(TripLocalRepository repository, Trip trip, List<Local> places,
            List<String> notes) {
        for (int index = 0; index < places.size(); index++) {
            TripLocal stop = new TripLocal(trip.getId(), places.get(index).getId(), index + 1,
                    index + 1, notes.get(index));
            stop.setScheduledTime(LocalTime.of(9 + index * 3, 0));
            stop.setCompleted("completed".equals(trip.getStatus()));
            repository.save(stop);
        }
    }

    private static Local firstStop(Trip trip, TripLocalRepository tripLocalRepository,
            LocalRepository localRepository) {
        Long localId = tripLocalRepository.findById_TripIdOrderByDayAscOrderIndexAsc(trip.getId()).get(0).getLocalId();
        return localRepository.findById(localId).orElseThrow();
    }

    private static void saveTripDetails(TripNoteRepository noteRepository, TripMemoRepository memoRepository,
            TripLocalRepository tripLocalRepository, Trip trip, String note, String memo, LocalDateTime now) {
        noteRepository.save(new TripNote(trip.getId(), note, now));
        TripLocal firstStop = tripLocalRepository.findById_TripIdOrderByDayAscOrderIndexAsc(trip.getId()).get(0);
        memoRepository.save(new TripMemo(trip.getId(), firstStop.getLocalId(), memo, now));
    }

    private static void saveTripPlanning(TripChecklistRepository checklistRepository,
            TripExpenseRepository expenseRepository, Trip trip, int index) {
        List<String> labels = List.of("Conferir documentos", "Separar itens para a viagem", "Revisar reservas e horários");
        for (int item = 0; item < labels.size(); item++) {
            String id = stableId(trip.getId(), "checklist", item);
            checklistRepository.save(new TripChecklistItem(id, trip, labels.get(item),
                    "completed".equals(trip.getStatus()) || item == 0 && "active".equals(trip.getStatus())));
        }
        List<String> descriptions = List.of("Hospedagem", "Alimentação", "Transporte local");
        List<String> categories = List.of("lodging", "food", "transport");
        long base = 18000L + index * 2500L;
        for (int item = 0; item < descriptions.size(); item++) {
            TripExpense expense = new TripExpense(stableId(trip.getId(), "expense", item), trip);
            expense.setDescription(descriptions.get(item));
            expense.setAmountCents(base + item * 7300L);
            expense.setExpenseDate(trip.getStartDate().plusDays(Math.min(item, 2)));
            expense.setCategory(categories.get(item));
            expense.setReimbursement(trip.getMode().equals("work") && item == 2 ? "pending" : "none");
            expenseRepository.save(expense);
        }
    }

    private static String stableId(Long tripId, String resource, int index) {
        return UUID.nameUUIDFromBytes((tripId + ":" + resource + ":" + index)
                .getBytes(StandardCharsets.UTF_8)).toString();
    }
}
