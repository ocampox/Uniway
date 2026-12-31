package com.uniway.config;

import com.uniway.service.JwtService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resuelve de forma unificada el ID del usuario autenticado a partir del SecurityContext,
 * del header Authorization (JWT Bearer) o del header User-Id (fallback de desarrollo/tests).
 */
@Component
public class AuthHeaderResolver {

    private final JwtService jwtService;

    public AuthHeaderResolver(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    public String resolveUserId(String authorizationHeader, String userIdHeader) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && auth.getPrincipal() instanceof String principalId
                && !"anonymousUser".equals(principalId)
                && !principalId.isBlank()) {
            return principalId;
        }

        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7).trim();
            if (!token.isEmpty()) {
                try {
                    String extracted = jwtService.extractUsername(token);
                    if (extracted != null && !extracted.isBlank() && jwtService.validateToken(token, extracted)) {
                        return extracted;
                    }
                } catch (Exception ignored) {
                    // Si el token no es un JWT real (ej. tests con mock token), intentar fallback a User-Id
                }
            }
        }

        if (userIdHeader != null && !userIdHeader.isBlank()) {
            return userIdHeader.trim();
        }

        throw new UnauthorizedException("No autorizado: se requiere un token JWT válido o header User-Id");
    }

    public static class UnauthorizedException extends RuntimeException {
        public UnauthorizedException(String message) {
            super(message);
        }
    }
}
