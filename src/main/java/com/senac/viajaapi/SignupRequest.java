package com.senac.viajaapi;

public class SignupRequest {

    @jakarta.validation.constraints.NotBlank
    @jakarta.validation.constraints.Size(max=120)
    private String name;
    @jakarta.validation.constraints.NotBlank
    @jakarta.validation.constraints.Email
    @jakarta.validation.constraints.Size(max=254)
    private String email;
    @jakarta.validation.constraints.NotBlank
    @jakarta.validation.constraints.Size(min=8,max=72)
    private String senha;

    public SignupRequest() {
    }

    public SignupRequest(String name, String email, String senha) {
        this.name = name;
        this.email = email;
        this.senha = senha;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getSenha() { return senha; }
    public void setSenha(String senha) { this.senha = senha; }
}
