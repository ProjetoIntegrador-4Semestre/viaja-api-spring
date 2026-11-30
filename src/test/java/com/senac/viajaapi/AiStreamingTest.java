package com.senac.viajaapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

class AiStreamingTest {
    @Test void extractsOnlyDecodedReplyAcrossProviderChunks(){
        var received=new StringBuilder();
        var extractor=new OpenAiGateway.ReplyDeltaExtractor(received::append);
        extractor.accept("{\"re");
        extractor.accept("ply\":\"Olá\\nS");
        extractor.accept("ão Paulo \\uD83D");
        extractor.accept("\\uDE80\",\"stops\":[]}");
        extractor.finish();
        assertEquals("Olá\nSão Paulo 🚀",received.toString());
    }

    @Test void emitsReadyDeltasAndCanonicalCompletion()throws Exception{
        var ai=mock(AiController.class);
        var json=JsonMapper.builder().build();
        var controller=new AiStreamController(ai,json);
        String session="00000000-0000-0000-0000-000000000001";
        var request=new AiController.Message("00000000-0000-0000-0000-000000000002","Olá","chat",null,null,null);
        var complete=new AiController.TurnView(request.requestId(),request.text(),"Olá Rafa",List.of(),false);
        doAnswer(invocation->{
            Consumer<String> consumer=invocation.getArgument(2);
            consumer.accept("Olá ");
            consumer.accept("Rafa");
            return complete;
        }).when(ai).streamMessage(eq(session),eq(request),any());
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("fixture@example.invalid","",List.of()));
        try{
            var output=new ByteArrayOutputStream();
            controller.message(session,request).writeTo(output);
            String events=output.toString(StandardCharsets.UTF_8);
            assertTrue(events.contains("event: ready"));
            assertTrue(events.contains("event: delta\ndata: {\"text\":\"Olá \"}"));
            assertTrue(events.contains("event: complete"));
            assertTrue(events.contains("\"reply\":\"Olá Rafa\""));
        }finally{
            SecurityContextHolder.clearContext();
        }
    }

    @Test void demoFallbackKeepsChatAndPlanContracts(){
        var json=JsonMapper.builder().build();
        var gateway=new OpenAiGateway("key","model",json);
        var chat=gateway.fallback("{\"mode\":\"chat\"}","Ajude com meu orçamento");
        assertTrue(chat.reply().startsWith("Modo demonstrativo:"));
        assertTrue(chat.stops().isEmpty());
        var plan=gateway.fallback("{\"mode\":\"plan\",\"days\":2,\"places\":[{\"id\":10},{\"id\":11},{\"id\":12},{\"id\":13}]}","Planeje");
        assertEquals(4,plan.stops().size());
        assertEquals(List.of(1,2,1,2),plan.stops().stream().map(ItineraryController.Stop::day).toList());
        assertEquals(List.of(1,1,2,2),plan.stops().stream().map(ItineraryController.Stop::orderIndex).toList());
    }
}
