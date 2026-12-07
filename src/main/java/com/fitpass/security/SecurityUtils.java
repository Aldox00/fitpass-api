package com.fitpass.security;

import com.fitpass.entity.Usuario;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Locale;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static Usuario obtenerUsuarioAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Usuario usuario)) {
            return null;
        }
        return usuario;
    }

    public static String normalizarRol(String rol) {
        if (rol == null) {
            return "USER";
        }
        return rol.replaceFirst("^ROLE_", "").toUpperCase(Locale.ROOT);
    }

    public static boolean esAdmin(Usuario usuario) {
        return usuario != null && "ADMIN".equals(normalizarRol(usuario.getRol()));
    }

    public static boolean esAdminOPropietario(Usuario autenticado, Long usuarioId) {
        return autenticado != null
                && (esAdmin(autenticado) || autenticado.getId().equals(usuarioId));
    }

    public static Long resolverUsuarioObjetivo(Usuario autenticado, Long usuarioIdSolicitado) {
        if (autenticado == null) {
            return null;
        }
        if (esAdmin(autenticado)) {
            return (usuarioIdSolicitado != null && usuarioIdSolicitado > 0)
                    ? usuarioIdSolicitado
                    : autenticado.getId();
        }
        if (usuarioIdSolicitado != null && !usuarioIdSolicitado.equals(autenticado.getId())) {
            return null;
        }
        return autenticado.getId();
    }
}
