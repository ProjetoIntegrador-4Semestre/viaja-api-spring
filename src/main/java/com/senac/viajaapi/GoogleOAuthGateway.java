package com.senac.viajaapi;
import java.util.*;
import java.time.*;
import java.security.*;
import java.security.spec.*;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.*;
@Component public class GoogleOAuthGateway {
    private final String clientId,secret,redirect;
    private final ObjectMapper json;
    private final RestClient http;
    private Map<String,PublicKey> keys=Map.of();
    private Instant keyExpires=Instant.EPOCH;
    public GoogleOAuthGateway(@Value("${viaja.google.client-id:}")String clientId,@Value("${viaja.google.secret:}")String secret,@Value("${viaja.google.redirect:}")String redirect,ObjectMapper json){
        this.clientId=clientId;
        this.secret=secret;
        this.redirect=redirect;
        this.json=json;
        var f=new org.springframework.http.client.JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        f.setReadTimeout(Duration.ofSeconds(8));
        http=RestClient.builder().requestFactory(f).build();
    }
    public boolean configured(){
        return !clientId.isBlank()&&!secret.isBlank()&&redirect.startsWith("https://");
    }
    public String authorization(String state,String nonce,String verifier){
        return org.springframework.web.util.UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth").queryParam("client_id",clientId).queryParam("redirect_uri",redirect).queryParam("response_type","code").queryParam("scope","openid email profile").queryParam("state",state).queryParam("nonce",nonce).queryParam("code_challenge",Base64.getUrlEncoder().withoutPadding().encodeToString(digest(verifier))).queryParam("code_challenge_method","S256").build().encode().toUriString();
    }
    private static byte[] digest(String value){
        try{
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
        }catch(Exception e){
            throw new IllegalStateException(e);
        }
    }
    public Identity exchange(String code,String verifier,String nonce){
        var form=new org.springframework.util.LinkedMultiValueMap<String,String>();
        form.add("client_id",clientId);
        form.add("client_secret",secret);
        form.add("redirect_uri",redirect);
        form.add("grant_type","authorization_code");
        form.add("code",code);
        form.add("code_verifier",verifier);
        var result=http.post().uri("https://oauth2.googleapis.com/token").contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
        if(result==null)throw new IllegalArgumentException("Invalid Google response");
        return verify(result.path("id_token").asText(),nonce);
    }
    private synchronized PublicKey key(String kid)throws Exception{
        if(Instant.now().isAfter(keyExpires)||!keys.containsKey(kid)){
            var response=http.get().uri("https://www.googleapis.com/oauth2/v3/certs").retrieve().body(JsonNode.class);
            var updated=new HashMap<String,PublicKey>();
            if(response!=null)for(var item:response.path("keys")){
                if(!"RSA".equals(item.path("kty").asText())||!"RS256".equals(item.path("alg").asText()))continue;
                var n=new BigInteger(1,Base64.getUrlDecoder().decode(item.path("n").asText()));
                var e=new BigInteger(1,Base64.getUrlDecoder().decode(item.path("e").asText()));
                updated.put(item.path("kid").asText(),KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(n,e)));
            }keys=updated;
            keyExpires=Instant.now().plusSeconds(1800);
        }var value=keys.get(kid);
        if(value==null)throw new IllegalArgumentException("Unknown Google key");
        return value;
    }
    public Identity verify(String token,String nonce){
        try{
            if(token.length()>20000)throw new IllegalArgumentException();
            var parts=token.split("\\.");
            if(parts.length!=3)throw new IllegalArgumentException();
            var header=json.readTree(Base64.getUrlDecoder().decode(parts[0]));
            if(!"RS256".equals(header.path("alg").asText()))throw new IllegalArgumentException();
            var signature=Signature.getInstance("SHA256withRSA");
            signature.initVerify(key(header.path("kid").asText()));
            signature.update((parts[0]+"."+parts[1]).getBytes(StandardCharsets.US_ASCII));
            if(!signature.verify(Base64.getUrlDecoder().decode(parts[2])))throw new IllegalArgumentException();
            var claims=json.readTree(Base64.getUrlDecoder().decode(parts[1]));
            boolean audience=claims.path("aud").isArray()?java.util.stream.StreamSupport.stream(claims.path("aud").spliterator(),false).anyMatch(v->clientId.equals(v.asText())):clientId.equals(claims.path("aud").asText());
            if(!audience||claims.path("aud").isArray()&&!clientId.equals(claims.path("azp").asText())||!Set.of("accounts.google.com","https://accounts.google.com").contains(claims.path("iss").asText())||claims.path("exp").asLong()<=Instant.now().getEpochSecond()||claims.path("iat").asLong()>Instant.now().plusSeconds(60).getEpochSecond()||!nonce.equals(claims.path("nonce").asText())||!claims.path("email_verified").asBoolean()||claims.path("sub").asText().isBlank()||!claims.path("email").asText().contains("@")||claims.path("email").asText().length()>254)throw new IllegalArgumentException();
            return new Identity(claims.path("sub").asText(),claims.path("email").asText().trim().toLowerCase(Locale.ROOT),claims.path("name").asText("Viajante"),claims.path("email").asText().toLowerCase(Locale.ROOT).endsWith("@gmail.com")||!claims.path("hd").asText().isBlank());
        }catch(Exception failure){
            throw new IllegalArgumentException("Invalid Google identity");
        }
    }
    public record Identity(String id,String email,String name,boolean authoritativeEmail){
    }
}
