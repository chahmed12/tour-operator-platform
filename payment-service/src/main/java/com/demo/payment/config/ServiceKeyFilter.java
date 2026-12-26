package com.demo.payment.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Verifie la cle inter-services X-Service-Key sur les API metier (/api/**).
 * Le bon vieux filtre : apres le filtre de correlation, avant les controllers.
 * Actif seulement si app.security.service-key-required=true.
 */
@Component
@Order(2)
public class ServiceKeyFilter extends OncePerRequestFilter {

    private final String serviceKey;
    private final boolean required;

    public ServiceKeyFilter(@Value("${app.security.service-key:dev-service-key}") String serviceKey,
                            @Value("${app.security.service-key-required:true}") boolean required) {
        this.serviceKey = serviceKey;
        this.required = required;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (required && request.getRequestURI().startsWith("/api/")) {
            String provided = request.getHeader("X-Service-Key");
            if (provided == null || provided.isBlank() || !constantEquals(provided, serviceKey)) {
                response.setStatus(HttpStatus.UNAUTHORIZED.value());
                response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Unauthorized\","
                        + "\"status\":401,\"detail\":\"Cle de service invalide ou absente\","
                        + "\"correlationId\":\"" + String.valueOf(MDC.get("correlationId")) + "\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean constantEquals(String a, String b) {
        return java.security.MessageDigest.isEqual(a.getBytes(), b.getBytes());
    }
}
