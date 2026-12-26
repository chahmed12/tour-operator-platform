package com.demo.booking.service;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Acces a l'identite du client authentifie (Basic auth). */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static String clientId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new IllegalStateException("Aucun client authentifie");
        }
        return auth.getName();
    }
}
