package com.senac.viajaapi;
import jakarta.persistence.*;
import java.time.Instant;
@Entity
public class AiSession {
    @Id String id;
    Long ownerId;
    Long tripId;
    String title;
    Instant updatedAt;
    public AiSession(){
    }
}
