package com.senac.viajaapi;

import jakarta.servlet.http.HttpServletRequest;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springdoc.webmvc.ui.SwaggerIndexPageTransformer;
import org.springdoc.webmvc.ui.SwaggerWelcomeCommon;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.resource.ResourceTransformerChain;
import org.springframework.web.servlet.resource.TransformedResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
final class ViajaSwaggerIndexTransformer extends SwaggerIndexPageTransformer {
    private final Resource theme = new ClassPathResource("swagger/viaja.css");

    ViajaSwaggerIndexTransformer(SwaggerUiConfigProperties config, SwaggerUiOAuthProperties oauth,
            SwaggerWelcomeCommon welcome, ObjectMapperProvider objectMapperProvider) {
        super(config, oauth, welcome, objectMapperProvider);
    }

    @Override
    public Resource transform(HttpServletRequest request, Resource resource,
            ResourceTransformerChain transformerChain) throws IOException {
        Resource transformed = super.transform(request, resource, transformerChain);
        if (!"swagger-ui.css".equals(resource.getFilename())) {
            return transformed;
        }
        String original = new String(transformed.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String branding = new String(theme.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new TransformedResource(transformed,
                (original + System.lineSeparator() + branding).getBytes(StandardCharsets.UTF_8));
    }
}
