package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.ApartadoRequest;
import com.fitpass.dto.ApartadoResponse;
import com.fitpass.entity.Apartado;
import com.fitpass.entity.Producto;
import com.fitpass.entity.Usuario;
import com.fitpass.exception.BusinessRuleException;
import com.fitpass.exception.ResourceNotFoundException;
import com.fitpass.repository.ApartadoRepository;
import com.fitpass.repository.ProductoRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/apartados")
@Tag(name = "Apartados", description = "Gestión de productos apartados por socios para pago en recepción")
@SecurityRequirement(name = "BearerAuth")
public class ApartadoController {

    private final ApartadoRepository apartadoRepository;
    private final ProductoRepository productoRepository;

    public ApartadoController(ApartadoRepository apartadoRepository, ProductoRepository productoRepository) {
        this.apartadoRepository = apartadoRepository;
        this.productoRepository = productoRepository;
    }

    @GetMapping
    @Operation(summary = "Listar apartados pendientes", description = "Lista los apartados pendientes del usuario autenticado (o de un socio si es ADMIN).")
    public ResponseEntity<ApiResponse<List<ApartadoResponse>>> listarPendientes(@RequestParam(required = false) Long usuarioId) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        Long targetUserId = resolverUsuarioObjetivo(autenticado, usuarioId);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para consultar apartados de otro usuario", null));
        }

        List<ApartadoResponse> lista = apartadoRepository.findByUsuarioIdAndEstadoOrderByCreadoEnDesc(targetUserId, "PENDIENTE")
                .stream().map(this::toResponse).collect(Collectors.toList());
        return ResponseEntity.ok(new ApiResponse<>(true, "Apartados recuperados correctamente", lista));
    }

    @PostMapping
    @Transactional
    @Operation(summary = "Crear o actualizar apartado", description = "Aparta un producto para el usuario autenticado validando existencias.")
    public ResponseEntity<ApiResponse<ApartadoResponse>> crearApartado(@Valid @RequestBody ApartadoRequest request) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }

        Producto producto = productoRepository.findByIdForUpdate(request.productoId())
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado"));

        int stockDisponible = producto.getStock() != null ? producto.getStock() : 0;
        if (stockDisponible < request.cantidad()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiResponse<>(false, "Stock insuficiente. Disponible: " + stockDisponible, null));
        }

        Apartado apartado = apartadoRepository
                .findByUsuarioIdAndProductoIdAndEstadoForUpdate(autenticado.getId(), request.productoId(), "PENDIENTE")
                .orElseGet(Apartado::new);

        apartado.setUsuarioId(autenticado.getId());
        apartado.setNombreUsuario(autenticado.getNombre() != null ? autenticado.getNombre() : "Socio #" + autenticado.getId());
        apartado.setProductoId(producto.getId());
        apartado.setNombreProducto(producto.getNombre());
        apartado.setCantidad(request.cantidad());
        apartado.setPrecioUnitario(producto.getPrecio() != null ? producto.getPrecio() : 0.0);
        apartado.setEstado("PENDIENTE");
        if (apartado.getCreadoEn() == null) {
            apartado.setCreadoEn(LocalDateTime.now());
        }

        Apartado guardado = apartadoRepository.save(apartado);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(true, "Producto apartado correctamente", toResponse(guardado)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @Operation(summary = "Cancelar apartado", description = "Cancela un apartado pendiente del usuario autenticado (o cualquiera si es ADMIN).")
    public ResponseEntity<ApiResponse<Void>> cancelarApartado(@PathVariable Long id) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        Apartado apartado = apartadoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Apartado no encontrado"));
        if (!esAdmin(autenticado) && !autenticado.getId().equals(apartado.getUsuarioId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ApiResponse<>(false, "No tienes permisos para cancelar este apartado", null));
        }
        if (!"PENDIENTE".equalsIgnoreCase(apartado.getEstado())) {
            throw new BusinessRuleException("Solo se pueden cancelar apartados pendientes");
        }
        apartado.setEstado("CANCELADO");
        apartadoRepository.save(apartado);
        return ResponseEntity.ok(new ApiResponse<>(true, "Apartado cancelado correctamente", null));
    }

    @PutMapping("/cobrar-socio/{usuarioId}")
    @Transactional
    @Operation(summary = "Cobrar y entregar apartados de un socio", description = "Descuenta el stock de todos los apartados pendientes del socio y los marca como cobrados.")
    public ResponseEntity<ApiResponse<List<ApartadoResponse>>> cobrarApartadosSocio(@PathVariable Long usuarioId) {
        List<Apartado> pendientes = apartadoRepository.findByUsuarioIdAndEstadoForUpdate(usuarioId, "PENDIENTE");
        if (pendientes.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiResponse<>(false, "El socio #" + usuarioId + " no tiene apartados pendientes", null));
        }

        for (Apartado item : pendientes) {
            Producto producto = productoRepository.findByIdForUpdate(item.getProductoId())
                    .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + item.getNombreProducto()));

            int stockActual = producto.getStock() != null ? producto.getStock() : 0;
            if (stockActual < item.getCantidad()) {
                throw new BusinessRuleException("Stock insuficiente para " + item.getNombreProducto() + " (disponible: " + stockActual + ")");
            }

            producto.setStock(stockActual - item.getCantidad());
            productoRepository.save(producto);

            item.setEstado("COBRADO");
            apartadoRepository.save(item);
        }

        List<ApartadoResponse> respuesta = pendientes.stream().map(this::toResponse).collect(Collectors.toList());
        return ResponseEntity.ok(new ApiResponse<>(true, "Apartados cobrados y stock descontado correctamente", respuesta));
    }

    private Usuario obtenerUsuarioAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Usuario usuario)) {
            return null;
        }
        return usuario;
    }

    private boolean esAdmin(Usuario usuario) {
        String rol = usuario.getRol() == null ? "USER" : usuario.getRol().replaceFirst("^ROLE_", "").toUpperCase();
        return "ADMIN".equals(rol);
    }

    private Long resolverUsuarioObjetivo(Usuario autenticado, Long usuarioIdSolicitado) {
        if (esAdmin(autenticado)) {
            return (usuarioIdSolicitado != null && usuarioIdSolicitado > 0) ? usuarioIdSolicitado : autenticado.getId();
        }
        if (usuarioIdSolicitado != null && !usuarioIdSolicitado.equals(autenticado.getId())) {
            return null;
        }
        return autenticado.getId();
    }

    private ApartadoResponse toResponse(Apartado a) {
        return new ApartadoResponse(a.getId(), a.getUsuarioId(), a.getNombreUsuario(), a.getProductoId(),
                a.getNombreProducto(), a.getCantidad(), a.getPrecioUnitario(), a.getEstado(), a.getCreadoEn());
    }
}
