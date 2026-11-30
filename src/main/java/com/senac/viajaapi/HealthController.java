package com.senac.viajaapi;

import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    @GetMapping("/health")
    public Health health(){
        return new Health("ok",Instant.now());
    }

    public record Health(String status,Instant time){
    }
}
