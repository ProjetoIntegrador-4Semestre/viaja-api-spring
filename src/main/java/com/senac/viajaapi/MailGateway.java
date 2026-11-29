package com.senac.viajaapi;
public interface MailGateway {
    boolean configured();
    void recovery(String email,String token);
}
