package com.senac.viajaapi;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final UserDetailsService userDetailsService;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter, UserDetailsService userDetailsService) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.userDetailsService = userDetailsService;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Value("${viaja.rate-limit.auth-requests-per-minute}") int authRequestsPerMinute,
            @Value("${viaja.rate-limit.trust-forwarded-headers}") boolean trustForwardedHeaders) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/billing/stripe/webhook").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/billing/stripe/return").permitAll()
                        .requestMatchers("/auth/login", "/auth/signup", "/auth/recovery", "/auth/reset", "/auth/google/**").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/places/**", "/maps/**", "/cities/**", "/interests/**", "/discovery/**").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/places/import").authenticated()
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/places/**", "/cities/**", "/interests/**", "/medias/**").denyAll()
                        .requestMatchers(org.springframework.http.HttpMethod.PUT, "/places/**", "/cities/**", "/interests/**", "/medias/**").denyAll()
                        .requestMatchers(org.springframework.http.HttpMethod.DELETE, "/places/**", "/cities/**", "/interests/**", "/medias/**").denyAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html", "/h2-console/**").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/static/swagger-brand/**").permitAll()
                        .requestMatchers("/medias/**").denyAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST,"/locals/*/reviews/**").denyAll()
                        .requestMatchers(org.springframework.http.HttpMethod.PUT,"/locals/*/reviews/**").denyAll()
                        .requestMatchers(org.springframework.http.HttpMethod.DELETE,"/locals/*/reviews/**").denyAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(new RateLimitFilter(authRequestsPerMinute, trustForwardedHeaders), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(authProvider);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
