package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.CheckInRequest;
import com.fitpass.dto.EscanearQrRequest;
import com.fitpass.dto.PaseResponse;
import com.fitpass.entity.Pase;
import com.fitpass.entity.Usuario;
import com.fitpass.mapper.PaseMapper;
import com.fitpass.security.SecurityUtils;
import com.fitpass.service.PaseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, "No autenticado", null));
        }
        Pase pase = paseService.registrarCheckIn(autenticado.getId(), request.getGimnasioId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(true, "Check-In realizado exitosamente en FitPass", PaseMapper.toResponse(pase)));
    }

    @GetMapping("/estado-qr/{usuarioId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> obtenerEstadoQr(@PathVariable Long usuarioId) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!SecurityUtils.esAdminOPropietario(autenticado, usuarioId)) {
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
        return ResponseEntity.ok(new ApiResponse<>(true, msg, PaseMapper.toResponse(resultado)));
    }

    @GetMapping("/gimnasio/{gimnasioId}/reporte-hoy")
    public ResponseEntity<ApiResponse<Map<String, Object>>> obtenerReporteDiario(@PathVariable Long gimnasioId) {
        Map<String, Object> reporte = paseService.obtenerReporteDiarioGimnasio(gimnasioId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Reporte diario generado exitosamente", reporte));
    }

    @GetMapping("/usuario/{usuarioId}")
    public ResponseEntity<ApiResponse<List<PaseResponse>>> obtenerHistorialUsuario(@PathVariable Long usuarioId) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!SecurityUtils.esAdminOPropietario(autenticado, usuarioId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ApiResponse<>(false, "No tienes permisos para consultar este historial", null));
        }
        List<PaseResponse> historial = paseService.obtenerHistorialUsuario(usuarioId)
                .stream().map(PaseMapper::toResponse).collect(Collectors.toList());
        return ResponseEntity.ok(new ApiResponse<>(true, "Historial de pases recuperado correctamente", historial));
    }
}
