package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.ApartadoRequest;
import com.fitpass.dto.ApartadoResponse;
import com.fitpass.entity.Usuario;
import com.fitpass.security.SecurityUtils;
import com.fitpass.service.ApartadoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/apartados")
@Tag(name = "Apartados", description = "Gestión de productos apartados por socios para pago en recepción")
@SecurityRequirement(name = "BearerAuth")
public class ApartadoController {

    private final ApartadoService apartadoService;

    public ApartadoController(ApartadoService apartadoService) {
        this.apartadoService = apartadoService;
    }

    @GetMapping
    @Operation(summary = "Listar apartados pendientes", description = "Lista los apartados pendientes del usuario autenticado, de un socio si es ADMIN, o de todos los socios pendientes si es ADMIN sin usuarioId.")
    public ResponseEntity<ApiResponse<List<ApartadoResponse>>> listarPendientes(@RequestParam(required = false) Long usuarioId) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }

        if (SecurityUtils.esAdmin(autenticado) && usuarioId == null) {
            List<ApartadoResponse> todos = apartadoService.listarTodosPendientes();
            return ResponseEntity.ok(new ApiResponse<>(true, "Apartados pendientes recuperados correctamente", todos));
        }

        Long targetUserId = SecurityUtils.resolverUsuarioObjetivo(autenticado, usuarioId);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para consultar apartados de otro usuario", null));
        }

        List<ApartadoResponse> lista = apartadoService.listarPendientes(targetUserId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Apartados recuperados correctamente", lista));
    }

    @PostMapping
    @Operation(summary = "Crear o actualizar apartado", description = "Aparta un producto para el usuario autenticado validando existencias.")
    public ResponseEntity<ApiResponse<ApartadoResponse>> crearApartado(@Valid @RequestBody ApartadoRequest request) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }

        ApartadoResponse guardado = apartadoService.crearApartado(autenticado, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(true, "Producto apartado correctamente", guardado));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancelar apartado", description = "Cancela un apartado pendiente del usuario autenticado (o cualquiera si es ADMIN).")
    public ResponseEntity<ApiResponse<Void>> cancelarApartado(@PathVariable Long id) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }

        apartadoService.cancelarApartado(id, autenticado);
        return ResponseEntity.ok(new ApiResponse<>(true, "Apartado cancelado correctamente", null));
    }

    @PutMapping("/cobrar-socio/{usuarioId}")
    @Operation(summary = "Cobrar y entregar apartados de un socio", description = "Descuenta el stock de todos los apartados pendientes del socio y los marca como cobrados.")
    public ResponseEntity<ApiResponse<List<ApartadoResponse>>> cobrarApartadosSocio(@PathVariable Long usuarioId) {
        List<ApartadoResponse> respuesta = apartadoService.cobrarApartadosSocio(usuarioId);
        return ResponseEntity.ok(new ApiResponse<>(true, "Apartados cobrados y stock descontado correctamente", respuesta));
    }
}