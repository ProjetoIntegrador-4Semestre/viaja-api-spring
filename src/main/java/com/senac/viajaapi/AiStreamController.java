package com.senac.viajaapi;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/ai")
public class AiStreamController {
    private final AiController ai;
    private final ObjectMapper json;

    public AiStreamController(AiController ai,ObjectMapper json){
        this.ai=ai;
        this.json=json;
    }

    @PostMapping(value="/sessions/{id}/messages/stream",produces=MediaType.TEXT_EVENT_STREAM_VALUE)
    public StreamingResponseBody message(@PathVariable String id,@Valid @RequestBody AiController.Message request){
        Authentication authentication=SecurityContextHolder.getContext().getAuthentication();
        return output->{
            var context=SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            try{
                write(output,"ready",new Ready(request.requestId()));
                var turn=ai.streamMessage(id,request,delta->{
                    try{
                        write(output,"delta",new Delta(delta));
                    }catch(IOException failure){
                        throw new StreamClosedException(failure);
                    }
                });
                write(output,"complete",turn);
            }catch(StreamClosedException failure){
                throw failure.cause;
            }catch(ResponseStatusException failure){
                write(output,"error",new StreamError(failure.getStatusCode().value(),failure.getReason()));
            }catch(Exception failure){
                write(output,"error",new StreamError(503,"Assistant stream unavailable"));
            }finally{
                SecurityContextHolder.clearContext();
            }
        };
    }

    private void write(OutputStream output,String event,Object value)throws IOException{
        String frame="event: "+event+"\ndata: "+json.writeValueAsString(value)+"\n\n";
        output.write(frame.getBytes(StandardCharsets.UTF_8));
        output.flush();
    }

    private record Ready(String requestId){
    }
    private record Delta(String text){
    }
    private record StreamError(int status,String message){
    }
    private static final class StreamClosedException extends RuntimeException{
        private final IOException cause;
        private StreamClosedException(IOException cause){
            this.cause=cause;
        }
    }
}
