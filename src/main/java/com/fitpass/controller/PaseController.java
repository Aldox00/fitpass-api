package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.CheckInRequest;
import com.fitpass.dto.EscanearQrRequest;
import com.fitpass.dto.PaseResponse;
import com.fitpass.entity.Pase;
import com.fitpass.entity.Usuario;
import com.fitpass.service.PaseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/pases")
public class PaseController {

    private final PaseService paseService;

    public PaseController(PaseService paseService) {
        this.paseService = paseService;
    }

    @PostMapping("/checkin")
    public ResponseEntity<ApiResponse<PaseResponse>> realizarCheckIn(@Valid @RequestBody CheckInRequest request) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, "No autenticado", null));
        }
        Pase pase = paseService.registrarCheckIn(autenticado.getId(), request.getGimnasioId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(true, "Check-In realizado exitosamente en FitPass", toPaseResponse(pase)));
    }

    @GetMapping("/estado-qr/{usuarioId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> obtenerEstadoQr(@PathVariable Long usuarioId) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!esAdminOPropietario(autenticado, usuarioId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ApiResponse<>(false, "No tienes permisos para consultar este QR", null));
        }
        Map<String, Object> estado = paseService.obtenerEstadoQr(usuarioId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Estado QR obtenido", estado));
    }

    @PostMapping("/escanear")
    public ResponseEntity<ApiResponse<PaseResponse>> escanearQr(@Valid @RequestBody EscanearQrRequest request) {
        Pase resultado = paseService.procesarEscaneoQr(request.getCodigoQr(), request.getGimnasioId());
        String msg = resultado.getFechaCheckOut() == null
                ? "ENTRADA registrada correctamente"
                : "SALIDA registrada correctamente";
        return ResponseEntity.ok(new ApiResponse<>(true, msg, toPaseResponse(resultado)));
    }

    @GetMapping("/gimnasio/{gimnasioId}/reporte-hoy")
    public ResponseEntity<ApiResponse<Map<String, Object>>> obtenerReporteDiario(@PathVariable Long gimnasioId) {
        Map<String, Object> reporte = paseService.obtenerReporteDiarioGimnasio(gimnasioId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Reporte diario generado exitosamente", reporte));
    }

    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<ApiResponse<List<PaseResponse>>> obtenerHistorialUsuario(@PathVariable Long usuarioId) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!esAdminOPropietario(autenticado, usuarioId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ApiResponse<>(false, "No tienes permisos para consultar este historial", null));
        }
        List<PaseResponse> historial = paseService.obtenerHistorialUsuario(usuarioId)
                .stream().map(this::toPaseResponse).collect(Collectors.toList());
        return ResponseEntity.ok(new ApiResponse<>(true, "Historial de pases recuperado correctamente", historial));
    }

    private Usuario obtenerUsuarioAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Usuario usuario)) {
            return null;
        }
        return usuario;
    }

    private boolean esAdminOPropietario(Usuario autenticado, Long usuarioId) {
        String rol = autenticado.getRol() == null ? "USER" : autenticado.getRol().replaceFirst("^ROLE_", "").toUpperCase();
        return "ADMIN".equals(rol) || autenticado.getId().equals(usuarioId);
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
