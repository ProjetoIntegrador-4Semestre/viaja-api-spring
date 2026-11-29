package com.senac.viajaapi;
import jakarta.persistence.*;
import java.time.Instant;
@Entity
public class AiTurn {
    @Id String id;
    String sessionId;
    Long ownerId;
    String kind;
    String quotaPeriod;
    Instant createdAt;
    boolean applied;
    @Column(length=4000) String prompt;
    @Column(length=8000) String reply;
    @Lob String requestJson;
    @Lob String proposal;
    @Lob String expected;
    public AiTurn(){
    }
}
