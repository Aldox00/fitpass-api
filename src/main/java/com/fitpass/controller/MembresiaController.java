package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.MembresiaResponse;
import com.fitpass.dto.QrResponse;
import com.fitpass.entity.Usuario;
import com.fitpass.security.SecurityUtils;
import com.fitpass.service.MembresiaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/membresias")
@Tag(name = "Membresías", description = "Asignación, confirmación de pagos y generación de pase QR")
@SecurityRequirement(name = "BearerAuth")
public class MembresiaController {

    private final MembresiaService membresiaService;

    public MembresiaController(MembresiaService membresiaService) {
        this.membresiaService = membresiaService;
    }

    @PostMapping("/asignar")
    @Operation(summary = "Asignar membresía", description = "Genera una solicitud de membresía pendiente de pago para el usuario autenticado (o para un usuario indicado si es ADMIN).")
    public ResponseEntity<ApiResponse<MembresiaResponse>> asignarMembresia(
            @RequestParam(required = false) Long usuarioId,
            @RequestParam String tipoPase) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        Long targetUserId = SecurityUtils.resolverUsuarioObjetivo(autenticado, usuarioId);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para asignar membresía a otro usuario", null));
        }

        MembresiaResponse membresia = membresiaService.asignarMembresia(targetUserId, tipoPase);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(true, "Solicitud generada. Realiza tu pago en recepción por $" + membresia.getPrecio(), membresia));
    }

    @PutMapping("/confirmar-pago/{membresiaId}")
    @Operation(summary = "Confirmar pago por ID de membresía", description = "Activa una membresía pendiente mediante su ID.")
    public ResponseEntity<ApiResponse<MembresiaResponse>> confirmarPagoMembresia(@PathVariable Long membresiaId) {
        MembresiaResponse actualizada = membresiaService.confirmarPagoMembresia(membresiaId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Pago confirmado. Membresía activada correctamente.", actualizada));
    }

    @PutMapping("/confirmar-pago-usuario/{usuarioId}")
    @Operation(summary = "Confirmar pago por ID de usuario", description = "Activa la última membresía pendiente de un usuario.")
    public ResponseEntity<ApiResponse<MembresiaResponse>> confirmarPagoPorUsuarioId(@PathVariable Long usuarioId) {
        MembresiaResponse actualizada = membresiaService.confirmarPagoPorUsuarioId(usuarioId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Pago confirmado para el usuario #" + usuarioId + ". QR activado.", actualizada));
    }

    @PutMapping("/confirmar-pago-por-correo")
    @Operation(summary = "Confirmar pago por correo", description = "Activa la última membresía pendiente de un usuario buscando por email.")
    public ResponseEntity<ApiResponse<MembresiaResponse>> confirmarPagoPorCorreo(@RequestParam String email) {
        MembresiaResponse actualizada = membresiaService.confirmarPagoPorCorreo(email);
        return ResponseEntity.ok(new ApiResponse<>(true, "Pago confirmado por correo. Membresía activada correctamente.", actualizada));
    }

    @GetMapping("/generar-qr/{usuarioId}")
    @Operation(summary = "Generar pase QR", description = "Devuelve los datos del QR si el usuario autenticado (o admin) tiene una membresía activa y pagada.")
    public ResponseEntity<ApiResponse<QrResponse>> generarPaseQr(@PathVariable Long usuarioId) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!SecurityUtils.esAdminOPropietario(autenticado, usuarioId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para generar este QR", null));
        }

        QrResponse qrPayload = membresiaService.generarPaseQr(usuarioId);
        return ResponseEntity.ok(new ApiResponse<>(true, "QR generado exitosamente", qrPayload));
    }

    @GetMapping("/usuario/{usuarioId}")
    @Operation(summary = "Obtener membresía actual", description = "Consulta la membresía más reciente del usuario autenticado (o admin).")
    public ResponseEntity<ApiResponse<MembresiaResponse>> obtenerMembresiaActivaUsuario(@PathVariable Long usuarioId) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!SecurityUtils.esAdminOPropietario(autenticado, usuarioId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para consultar esta membresía", null));
        }

        MembresiaResponse membresia = membresiaService.obtenerMembresiaActual(usuarioId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Membresía recuperada con éxito", membresia));
    }

    @GetMapping("/usuario/{usuarioId}/historial")
    @Operation(summary = "Historial de membresías", description = "Lista las membresías del usuario autenticado (o admin).")
    public ResponseEntity<ApiResponse<List<MembresiaResponse>>> obtenerHistorialMembresias(@PathVariable Long usuarioId) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!SecurityUtils.esAdminOPropietario(autenticado, usuarioId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para consultar este historial", null));
        }

        List<MembresiaResponse> membresias = membresiaService.obtenerHistorialMembresias(usuarioId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Historial de membresías recuperado", membresias));
    }
}
