package com.senac.viajaapi;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.MOCK,properties={
    "spring.datasource.url=jdbc:h2:mem:http-contract","spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.show-sql=false","spring.h2.console.enabled=false","spring.main.banner-mode=off",
    "logging.level.root=ERROR","viaja.jwt.secret=test-only-http-signing-key-with-more-than-thirty-two-bytes",
    "viaja.ai.key=","viaja.mail.key=","viaja.google.client-id=","viaja.locals.provider=mock",
    "viaja.auth-attempts.requests-per-minute=100","viaja.seed.enabled=true"
})
class HttpContractTest {
    @Autowired WebApplicationContext context;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired CityRepository cities;
    @Autowired TripRepository trips;
    MockMvc http;
    String token,email;
    Long owner;

    @BeforeEach void signIn() throws Exception {
        http=MockMvcBuilders.webAppContextSetup(context).addFilters(context.getBean("springSecurityFilterChain",Filter.class)).build();
        email="http-"+UUID.randomUUID()+"@example.invalid";
        http.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
            Map.of("name","HTTP Fixture","email",email,"senha","test-password")))).andExpect(status().isCreated());
        token=http.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
            Map.of("email",email,"senha","test-password")))).andExpect(status().isOk()).andReturn().getResponse().getHeader("Authorization");
        assertNotNull(token);
        owner=users.findByEmail(email).orElseThrow().getId();
    }

    @Test void catalogIsPublicButAccountAndCatalogWritesAreProtected() throws Exception {
        http.perform(get("/discovery/places").param("q","sao").header("Authorization","Bearer invalid-token")).andExpect(status().isOk());
        http.perform(get("/account/profile")).andExpect(status().isUnauthorized());
        http.perform(get("/ai/sessions")).andExpect(status().isUnauthorized());
        http.perform(post("/places").header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        http.perform(get("/discovery/places").param("size","0")).andExpect(status().isBadRequest());
        http.perform(get("/subscriptions").header("Authorization",token)).andExpect(status().isForbidden());
        http.perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
        http.perform(get("/discovery/options").header("Origin","https://untrusted.example"))
            .andExpect(status().isOk()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test void accountDeletionRequiresPasswordAndRemovesOwnedData() throws Exception {
        var trip=trip(owner,"Delete with account");
        http.perform(delete("/account/profile").header("Authorization",token).contentType(MediaType.APPLICATION_JSON)
            .content("{\"currentPassword\":\"wrong-password\"}")).andExpect(status().isForbidden());
        assertTrue(users.existsById(owner));
        http.perform(delete("/account/profile").header("Authorization",token).contentType(MediaType.APPLICATION_JSON)
            .content("{\"currentPassword\":\"test-password\"}")).andExpect(status().isNoContent());
        assertFalse(users.existsById(owner));
        assertFalse(trips.existsById(trip.getId()));
        http.perform(get("/account/profile").header("Authorization",token)).andExpect(status().isUnauthorized());
    }

    @Test void validationRejectsMalformedSignupAndProfileBeforeWriting() throws Exception {
        http.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\",\"email\":\"invalid\",\"senha\":\"x\"}")).andExpect(status().isBadRequest());
        http.perform(put("/account/profile").header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(
            "{\"name\":\"\",\"email\":\"invalid\",\"defaultMode\":\"tourism\",\"interestIds\":[]}")).andExpect(status().isBadRequest());
        assertEquals("HTTP Fixture",users.findById(owner).orElseThrow().getName());
    }

    @Test void changedEmailRenewsJwtAndOldTokenCannotReadPrivateData() throws Exception {
        var body=Map.of("name","HTTP Edited","email","changed-"+email,"defaultMode","work","interestIds",List.of(),"currentPassword","test-password");
        var response=http.perform(put("/account/profile").header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk()).andReturn().getResponse();
        var result=json.readTree(response.getContentAsString());
        assertFalse(response.getContentAsString().contains("passwordHash"));
        String renewed="Bearer "+result.path("token").asText();
        http.perform(get("/account/profile").header("Authorization",token)).andExpect(status().isUnauthorized());
        http.perform(get("/account/profile").header("Authorization",renewed)).andExpect(status().isOk());
    }

    @Test void tripResourcesEnforceOwnerAndPaidBenefitsOverHttp() throws Exception {
        var trip=trip(owner,"HTTP trip");
        http.perform(get("/trips/"+trip.getId()+"/export").header("Authorization",token)).andExpect(status().isOk());
        http.perform(get("/trips/"+trip.getId()+"/export").param("full","true").header("Authorization",token)).andExpect(status().isForbidden());
        http.perform(get("/trips/"+trip.getId()+"/offline").header("Authorization",token)).andExpect(status().isForbidden());
        var other=users.saveAndFlush(new User("Other","other-"+email,"unused","tourism",LocalDateTime.now(),LocalDateTime.now()));
        var privateTrip=trip(other.getId(),"Private");
        http.perform(get("/trips/"+privateTrip.getId()+"/map").header("Authorization",token)).andExpect(status().isForbidden());
        http.perform(post("/auth/recovery").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("email",email)))).andExpect(status().isServiceUnavailable());
    }

    @Test void multipartReceiptKeepsBytesAndPrivacyHeaders() throws Exception {
        var trip=trip(owner,"Receipt HTTP");
        String base="/trips/"+trip.getId()+"/expenses/"+UUID.randomUUID();
        var saved=http.perform(put(base).header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(
            "{\"description\":\"Almoço\",\"amountCents\":2500,\"expenseDate\":\"2026-11-18\",\"category\":\"food\",\"reimbursement\":\"pending\"}"))
            .andExpect(status().isOk()).andReturn().getResponse();
        long version=json.readTree(saved.getContentAsString()).path("version").asLong();
        byte[] bytes="%PDF-1.7\nHTTP fixture".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var file=new MockMultipartFile("file","receipt.pdf","application/pdf",bytes);
        http.perform(multipart(base+"/receipt").file(file).param("version",Long.toString(version)).header("Authorization",token)
            .with(request->{request.setMethod("PUT");return request;})).andExpect(status().isOk());
        var downloaded=http.perform(get(base+"/receipt").header("Authorization",token)).andExpect(status().isOk())
            .andExpect(content().contentType("application/pdf")).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(header().string("X-Content-Type-Options","nosniff")).andReturn().getResponse();
        assertArrayEquals(bytes,downloaded.getContentAsByteArray());
        assertTrue(downloaded.getHeader("Content-Disposition").startsWith("attachment"));
        http.perform(get(base+"/receipt")).andExpect(status().isUnauthorized());
    }

    @Test void swaggerBrandingAndAssetsRemainPublic() throws Exception {
        http.perform(get("/swagger-ui/index.html")).andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
        var stylesheet=http.perform(get("/swagger-ui/swagger-ui.css")).andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("text/css")).andReturn().getResponse();
        assertTrue(stylesheet.getContentAsString().contains("--viaja-background"));
        assertTrue(stylesheet.getContentAsString().contains(".topbar-wrapper::before"));
    }

    @Test void tripCreationIsIdempotentForTheSameClientRequest() throws Exception {
        String requestId=UUID.randomUUID().toString();
        Long cityId=cities.findAll().get(0).getId();
        var body=Map.of("name","Retry-safe trip","cityId",cityId,"mode","tourism",
            "budgetCents",120000,"clientRequestId",requestId);
        var first=http.perform(post("/trips").header("Authorization",token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body))).andExpect(status().isCreated()).andReturn().getResponse();
        long tripId=json.readTree(first.getContentAsString()).path("id").asLong();
        var repeated=http.perform(post("/trips").header("Authorization",token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body))).andExpect(status().isOk()).andReturn().getResponse();
        assertEquals(tripId,json.readTree(repeated.getContentAsString()).path("id").asLong());
        assertEquals(1,trips.findAll().stream().filter(trip -> owner.equals(trip.getUserId())
            && requestId.equals(trip.getClientRequestId())).count());
        var changed=new java.util.HashMap<>(body);
        changed.put("name","Different trip");
        http.perform(post("/trips").header("Authorization",token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(changed))).andExpect(status().isConflict());
    }

    private Trip trip(Long owner,String name) {
        return trips.saveAndFlush(new Trip(owner,cities.findAll().get(0).getId(),name,"tourism",null,null,null,"planned",LocalDateTime.now(),LocalDateTime.now()));
    }
}
