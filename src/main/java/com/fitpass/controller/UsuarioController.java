package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.PaseResponse;
import com.fitpass.dto.PerfilResponse;
import com.fitpass.dto.UsuarioResponse;
import com.fitpass.entity.Pase;
import com.fitpass.entity.Usuario;
import com.fitpass.exception.ResourceNotFoundException;
import com.fitpass.repository.UsuarioRepository;
import com.fitpass.service.PaseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/usuarios")
public class UsuarioController {

    private final UsuarioRepository usuarioRepository;
    private final PaseService paseService;

    public UsuarioController(
            UsuarioRepository usuarioRepository,
            PaseService paseService) {
        this.usuarioRepository = usuarioRepository;
        this.paseService = paseService;
    }

    @GetMapping("/perfil/{id}")
    public ResponseEntity<ApiResponse<PerfilResponse>> obtenerPerfil(@PathVariable Long id) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, "No autenticado", null));
        }
        boolean esAdmin = "ADMIN".equalsIgnoreCase(normalizarRol(autenticado.getRol()));
        if (!esAdmin && !autenticado.getId().equals(id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ApiResponse<>(false, "No tienes permisos para ver este perfil", null));
        }

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + id));

        List<Pase> pases = paseService.obtenerHistorialUsuario(id);
        List<PaseResponse> historial = pases.stream().map(this::toPaseResponse).collect(Collectors.toList());
        PerfilResponse perfilData = new PerfilResponse(
                toUsuarioResponse(usuario),
                historial.size(),
                historial.isEmpty() || historial.get(0).getFechaCheckIn() == null ? "Sin registro" : historial.get(0).getFechaCheckIn().toString(),
                historial
        );

        return ResponseEntity.ok(new ApiResponse<>(true, "Perfil del usuario cargado exitosamente", perfilData));
    }

    @PutMapping("/hacer-admin")
    public ResponseEntity<ApiResponse<UsuarioResponse>> promoverAdmin(@RequestParam String email) {
        String emailLimpio = email == null ? "" : email.trim();
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(emailLimpio)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ese correo"));

        usuario.setRol("ADMIN");
        Usuario actualizado = usuarioRepository.save(usuario);

        return ResponseEntity.ok(new ApiResponse<>(true, "Usuario promovido a Administrador con éxito", toUsuarioResponse(actualizado)));
    }

    private Usuario obtenerUsuarioAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Usuario usuario)) {
            return null;
        }
        return usuario;
    }

    private String normalizarRol(String rol) {
        if (rol == null) return "USER";
        return rol.replaceFirst("^ROLE_", "").toUpperCase();
    }

    private UsuarioResponse toUsuarioResponse(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNombre(), usuario.getEmail(), usuario.getRol());
    }

    private PaseResponse toPaseResponse(Pase pase) {
        Long usuarioId = pase.getUsuario() != null ? pase.getUsuario().getId() : null;
        String nombreUsuario = pase.getUsuario() != null ? pase.getUsuario().getNombre() : null;
        Long gimnasioId = pase.getGimnasio() != null ? pase.getGimnasio().getId() : null;
        String nombreGimnasio = pase.getGimnasio() != null ? pase.getGimnasio().getNombre() : null;
        Long membresiaId = pase.getMembresia() != null ? pase.getMembresia().getId() : null;
        String tipoPase = pase.getMembresia() != null ? pase.getMembresia().getTipoPase() : null;
        return new PaseResponse(pase.getId(), usuarioId, nombreUsuario, gimnasioId, nombreGimnasio, membresiaId, tipoPase,
                pase.getFechaCheckIn(), pase.getFechaCheckOut(), pase.getEstado());
    }
}
