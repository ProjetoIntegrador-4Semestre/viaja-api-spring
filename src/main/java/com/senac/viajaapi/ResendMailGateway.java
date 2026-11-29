package com.senac.viajaapi;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
@Component public class ResendMailGateway implements MailGateway {
    private final String key,from;
    public ResendMailGateway(@Value("${viaja.mail.key:}")String key,@Value("${viaja.mail.from:}")String from){
        this.key=key;
        this.from=from;
    }
    public boolean configured(){
        return !key.isBlank()&&!from.isBlank();
    }
    public void recovery(String email,String token){
        var f=new org.springframework.http.client.JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build());
        f.setReadTimeout(java.time.Duration.ofSeconds(8));
        org.springframework.web.client.RestClient.builder().baseUrl("https://api.resend.com").requestFactory(f).defaultHeader("Authorization","Bearer "+key).build().post().uri("/emails").body(Map.of("from",from,"to",java.util.List.of(email),"subject","Viajá — recuperação de acesso","text","Use este código na tela Redefinir senha do Viajá em até 20 minutos:\n\n"+token+"\n\nSe você não solicitou a recuperação, ignore esta mensagem.")).retrieve().toBodilessEntity();
    }
}
