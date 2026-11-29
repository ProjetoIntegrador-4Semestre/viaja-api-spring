package com.senac.viajaapi;
import jakarta.persistence.*;
import java.time.Instant;
@Entity public class GoogleAttempt {
    @Id String stateHash;
    @Column(unique=true)String pollHash;
    String nonce;
    String verifier;
    Instant expiresAt;
    Long ownerId;
    boolean failed;
    boolean consumed;
    public GoogleAttempt(){
    }
}
