package com.senac.viajaapi;
import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
class ExperienceIntegrationTest {
    @Test void profileDiscoveryAssistantRecoveryAndPortabilityRespectOwnershipAndState()throws Exception{
        try(var context=new SpringApplicationBuilder(ViajaApiApplication.class).web(WebApplicationType.NONE).run("--viaja.seed.enabled=true","--viaja.locals.provider=mock","--spring.main.lazy-initialization=true","--spring.h2.console.enabled=false","--spring.datasource.url=jdbc:h2:mem:experience-test;DB_CLOSE_DELAY=-1","--spring.jpa.hibernate.ddl-auto=create-drop","--spring.jpa.show-sql=false","--spring.main.banner-mode=off","--logging.level.root=ERROR","--viaja.jwt.secret=test-only-signing-key-with-more-than-thirty-two-bytes")){
            var users=context.getBean(UserRepository.class);
            var trips=context.getBean(TripRepository.class);
            var places=context.getBean(LocalRepository.class);
            var cities=context.getBean(CityRepository.class);
            var interests=context.getBean(InterestRepository.class);
            var links=context.getBean(UserInterestRepository.class);
            var access=context.getBean(TripAccess.class);
            var jwt=context.getBean(JwtService.class);
            var passwords=context.getBean(org.springframework.security.crypto.password.PasswordEncoder.class);
            var tx=new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            var json=context.getBean(tools.jackson.databind.ObjectMapper.class);
            var user=users.saveAndFlush(new User("Fixture","fixture@example.invalid",passwords.encode("password-test"),"tourism",LocalDateTime.now(),LocalDateTime.now()));
            auth(user.getEmail());
            var account=new AccountController(users,links,interests,access,jwt,passwords,context.getBean(AccountDeletionService.class));
            String oldToken=jwt.generateToken(details(user.getEmail()));
            var interest=interests.findAll().get(0);
            assertEquals(403,assertThrows(ResponseStatusException.class,()->in(tx,()->account.save(new AccountController.ProfileWrite("Edited","fixture2@example.invalid","work",Set.of(interest.getId()),"wrong")))).getStatusCode().value());
            var updated=in(tx,()->account.save(new AccountController.ProfileWrite("Edited","fixture2@example.invalid","work",Set.of(interest.getId()),"password-test",73)));
            assertEquals("fixture2@example.invalid",jwt.extractUsername(updated.token()));
            assertFalse(jwt.isTokenValid(oldToken,details("fixture@example.invalid")));
            auth(updated.user().email());
            assertEquals(List.of(interest.getId()),account.get().interestIds());
            assertEquals(73,account.get().preferenceLevel());
            assertFalse(json.writeValueAsString(updated).contains("passwordHash"));
            var city=cities.saveAndFlush(new City("São Exemplo","SP","BR",null));
            var place=places.saveAndFlush(new Local(city.getId(),"restaurant","Bistrô Azul","Rua Teste",new java.math.BigDecimal("-23.5"),new java.math.BigDecimal("-46.6"),0,null,null,null,"Descrição",null,null,"mock",null,LocalDateTime.now(),LocalDateTime.now()));
            var discovery=new DiscoveryController(places,cities,context.getBean(MediaRepository.class),context.getBean(ReviewRepository.class),access);
            assertEquals(1,discovery.search("sao exemplo",city.getId(),null,null,null,"name",0,20).total());
            assertEquals(1,discovery.search("bistro",city.getId(),null,0,null,"price",0,20).total());
            in(tx,()->discovery.rate(place.getId(),new DiscoveryController.RatingWrite(5)));
            in(tx,()->discovery.rate(place.getId(),new DiscoveryController.RatingWrite(3)));
            assertEquals(1,context.getBean(ReviewRepository.class).findByLocalId(place.getId(),org.springframework.data.domain.Pageable.unpaged()).getTotalElements());
            var trip=trips.saveAndFlush(new Trip(user.getId(),city.getId(),"Roteiro","tourism",null,null,10000,"planned",LocalDateTime.now(),LocalDateTime.now()));
            assertEquals("tourism",trip.getMode());
            var gateway=new FakeAi();
            gateway.reply=new AiGateway.Result("Proposta verificada",List.of(new ItineraryController.Stop(place.getId(),1,1,"Nota", "09:00",false)));
            var sessions=context.getBean(AiSessionRepository.class);
            var turns=context.getBean(AiTurnRepository.class);
            var itinerary=context.getBean(ItineraryController.class);
            var stops=context.getBean(TripLocalRepository.class);
            var rights=context.getBean(Entitlements.class);
            var ai=new AiController(sessions,turns,access,users,places,stops,links,interests,rights,gateway,itinerary,json);
            String session=UUID.randomUUID().toString();
            in(tx,()->ai.create(session,new AiController.SessionWrite(trip.getId())));
            var message=new AiController.Message(UUID.randomUUID().toString(),"Planeje um dia","plan",1,"tourism","Tranquilo",37);
            var turn=in(tx,()->ai.message(session,message));
            in(tx,()->ai.message(session,message));
            assertEquals(1,ai.quota().remaining());
            assertEquals(1,gateway.calls.get());
            assertEquals(37,json.readTree(gateway.context).path("preferenceLevel").asInt());
            assertEquals(interest.getName(),json.readTree(gateway.context).path("interests").get(0).asText());
            in(tx,()->ai.apply(session,turn.requestId()));
            assertEquals(1,stops.findById_TripIdOrderByDayAscOrderIndexAsc(trip.getId()).size());
            in(tx,()->ai.apply(session,turn.requestId()));
            assertEquals(1,stops.findById_TripIdOrderByDayAscOrderIndexAsc(trip.getId()).size());
            gateway.fail=true;
            assertThrows(ResponseStatusException.class,()->in(tx,()->ai.message(session,new AiController.Message(UUID.randomUUID().toString(),"Falha","plan",1,null,null))));
            assertEquals(1,ai.quota().remaining());
            gateway.fail=false;
            var second=in(tx,()->ai.message(session,new AiController.Message(UUID.randomUUID().toString(),"Revise o roteiro","plan",1,null,null)));
            var oldStops=stops.findById_TripIdOrderByDayAscOrderIndexAsc(trip.getId()).stream().map(ItineraryController.Stop::from).toList();
            var manual=List.of(new ItineraryController.Stop(place.getId(),1,1,"Manual", "09:00",false));
            in(tx,()->itinerary.save(trip.getId(),new ItineraryController.ItineraryRequest(oldStops,manual)));
            assertEquals(409,assertThrows(ResponseStatusException.class,()->in(tx,()->ai.apply(session,second.requestId()))).getStatusCode().value());
            assertEquals(429,assertThrows(ResponseStatusException.class,()->in(tx,()->ai.message(session,new AiController.Message(UUID.randomUUID().toString(),"Terceiro plano","plan",1,null,null)))).getStatusCode().value());
            var resources=context.getBean(TripResourcesController.class);
            assertEquals(1,resources.export(trip.getId(),false).stops().size());
            assertFalse(resources.export(trip.getId(),false).full());
            assertEquals(403,assertThrows(ResponseStatusException.class,()->resources.offline(trip.getId())).getStatusCode().value());
            var membership=new StripeMembership();
            membership.userId=user.getId();
            membership.status="active";
            membership.paidUntil=Instant.now().plusSeconds(86400);
            context.getBean(StripeMembershipRepository.class).saveAndFlush(membership);
            assertTrue(resources.offline(trip.getId()).full());
            assertEquals(20,ai.quota().remaining());
            var delivered=new LinkedBlockingQueue<String>();
            MailGateway mail=new MailGateway(){
                public boolean configured(){
                    return true;
                }public void recovery(String email,String token){
                    delivered.add(token);
                }
            };
            var authenticationAttempts=context.getBean(AuthenticationAttemptService.class);
            var servletRequest=new org.springframework.mock.web.MockHttpServletRequest();
            servletRequest.setRemoteAddr("198.51.100.20");
            var recovery=new RecoveryController(users,context.getBean(RecoveryTokenRepository.class),mail,passwords,authenticationAttempts);
            var response=in(tx,()->recovery.request(new RecoveryController.Recovery(updated.user().email()),servletRequest));
            String token=delivered.poll(2,TimeUnit.SECONDS);
            assertNotNull(token);
            var unknown=in(tx,()->recovery.request(new RecoveryController.Recovery("unknown@example.invalid"),servletRequest));
            assertEquals(response.getMessage(),unknown.getMessage());
            assertTrue(context.getBean(RecoveryTokenRepository.class).existsById(RecoveryController.hash(token)));
            in(tx,()->recovery.reset(new RecoveryController.Reset(token,"new-password-test"),servletRequest));
            assertThrows(IllegalArgumentException.class,()->in(tx,()->recovery.reset(new RecoveryController.Reset(token,"new-password-test"),servletRequest)));
            assertFalse(jwt.isTokenValid(updated.token(),details(updated.user().email())));
            assertTrue(passwords.matches("new-password-test",users.findById(user.getId()).orElseThrow().getPasswordHash()));
            var unavailable=new OpenAiGateway("","",json);
            assertFalse(unavailable.configured());
            assertThrows(ResponseStatusException.class,()->unavailable.respond("","",List.of()));
            var googleGateway=new GoogleOAuthGateway("fixture-client","fixture-secret","https://example.invalid/callback",json){
                @Override public boolean configured(){
                    return true;
                }
                @Override public String authorization(String state,String nonce,String verifier){
                    return "https://accounts.google.com/?state="+state;
                }
                @Override public Identity exchange(String code,String verifier,String nonce){
                    return new Identity("google-fixture-id","google-fixture@example.invalid","Google Fixture",true);
                }
            };
            var google=new GoogleLoginController(context.getBean(GoogleAttemptRepository.class),googleGateway,users,jwt,authenticationAttempts);
            var start=in(tx,()->google.start(servletRequest));
            String stateValue=org.springframework.web.util.UriComponentsBuilder.fromUriString(start.authorizationUrl()).build().getQueryParams().getFirst("state");
            assertEquals(202,in(tx,()->google.result(new GoogleLoginController.Poll(start.pollToken()))).getStatusCode().value());
            in(tx,()->google.callback(stateValue,"fixture-code",null));
            var googleResult=in(tx,()->google.result(new GoogleLoginController.Poll(start.pollToken()))).getBody();
            assertNotNull(googleResult);
            assertTrue(jwt.isTokenValid(googleResult.token(),context.getBean(CustomUserDetailsService.class).loadUserByUsername(googleResult.user().getEmail())));
            assertEquals(401,assertThrows(ResponseStatusException.class,()->in(tx,()->google.result(new GoogleLoginController.Poll(start.pollToken())))).getStatusCode().value());
            auth("nobody@example.invalid");
            assertThrows(org.springframework.security.access.AccessDeniedException.class,()->ai.history(session));
            assertThrows(org.springframework.security.access.AccessDeniedException.class,()->resources.export(trip.getId(),false));
        }finally{
            SecurityContextHolder.clearContext();
        }
    }
    static void auth(String email){
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(email,"",List.of()));
    }
    static org.springframework.security.core.userdetails.UserDetails details(String email){
        return org.springframework.security.core.userdetails.User.withUsername(email).password("").authorities("ROLE_USER").build();
    }
    static <T>T in(TransactionTemplate tx,Supplier<T> action){
        return tx.execute(status->action.get());
    }
    static class FakeAi implements AiGateway{
        AtomicInteger calls=new AtomicInteger();
        boolean fail;
        Result reply;
        String context;
        public boolean configured(){
            return true;
        }public Result respond(String context,String prompt,List<Map<String,String>> history){
            this.context=context;
            calls.incrementAndGet();
            if(fail)throw new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"fixture failure");
            return reply;
        }
    }
}
