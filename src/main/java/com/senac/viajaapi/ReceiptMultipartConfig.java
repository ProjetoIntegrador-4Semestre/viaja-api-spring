package com.senac.viajaapi;
import jakarta.servlet.MultipartConfigElement;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration
public class ReceiptMultipartConfig {
    @Bean
    public MultipartConfigElement multipartConfigElement() {
        return new MultipartConfigElement("", 6L * 1024 * 1024, 7L * 1024 * 1024, 0);
    }
}
