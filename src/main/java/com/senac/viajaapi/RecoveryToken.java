package com.senac.viajaapi;
import jakarta.persistence.*;
import java.time.Instant;
@Entity public class RecoveryToken {
    @Id String hash;
    Long ownerId;
    Instant expiresAt;
    public RecoveryToken(){
    }
}
