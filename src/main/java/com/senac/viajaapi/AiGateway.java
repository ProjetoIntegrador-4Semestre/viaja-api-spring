package com.senac.viajaapi;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
public interface AiGateway {
    boolean configured();
    Result respond(String context,String prompt,List<Map<String,String>> history);
    default Result respondStreaming(String context,String prompt,List<Map<String,String>> history,Consumer<String> onDelta){
        Result result=respond(context,prompt,history);
        onDelta.accept(result.reply());
        return result;
    }
    record Result(String reply,List<ItineraryController.Stop> stops){
    }
}
