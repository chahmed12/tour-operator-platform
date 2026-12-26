package com.demo.booking.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;
import java.net.URI;

/** 401 au format RFC 9457 ProblemDetail plutot que la reponse vide par defaut. */
public class ProblemDetailAuthEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                "Authentification requise");
        body.setTitle("Unauthorized");
        body.setInstance(URI.create(request.getRequestURI()));
        body.setProperty("timestamp", java.time.OffsetDateTime.now().toString());
        body.setProperty("path", request.getRequestURI());
        String corr = MDC.get("correlationId");
        if (corr != null) body.setProperty("correlationId", corr);
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader("WWW-Authenticate", "Basic realm=\"bookings\"");
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("type", body.getType());
        map.put("title", body.getTitle());
        map.put("status", body.getStatus());
        map.put("detail", body.getDetail());
        map.put("instance", body.getInstance());
        map.put("timestamp", body.getProperties() == null ? null : body.getProperties().get("timestamp"));
        map.put("path", body.getProperties() == null ? null : body.getProperties().get("path"));
        map.put("correlationId", corr);
        response.getWriter().write(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(map));
    }
}
