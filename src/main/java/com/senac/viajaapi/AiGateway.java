package com.senac.viajaapi;
import java.util.List;
import java.util.Map;
public interface AiGateway {
    boolean configured();
    Result respond(String context,String prompt,List<Map<String,String>> history);
    record Result(String reply,List<ItineraryController.Stop> stops){
    }
}
