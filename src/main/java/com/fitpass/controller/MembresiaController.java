package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.MembresiaResponse;
import com.fitpass.dto.QrResponse;
import com.fitpass.entity.Membresia;
import com.fitpass.entity.Usuario;
import com.fitpass.exception.BusinessRuleException;
import com.fitpass.exception.ConflictException;
import com.fitpass.exception.ResourceNotFoundException;
import com.fitpass.repository.MembresiaRepository;
import com.fitpass.repository.UsuarioRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/membresias")
@Tag(name = "Membresías", description = "Asignación, confirmación de pagos y generación de pase QR")
@SecurityRequirement(name = "BearerAuth")
public class MembresiaController {

    private final MembresiaRepository membresiaRepository;
    private final UsuarioRepository usuarioRepository;

    public MembresiaController(MembresiaRepository membresiaRepository, UsuarioRepository usuarioRepository) {
        this.membresiaRepository = membresiaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @PostMapping("/asignar")
    @Transactional
    @Operation(summary = "Asignar membresía", description = "Genera una solicitud de membresía pendiente de pago para el usuario autenticado (o para un usuario indicado si es ADMIN).")
    public ResponseEntity<ApiResponse<MembresiaResponse>> asignarMembresia(
            @RequestParam(required = false) Long usuarioId,
            @RequestParam String tipoPase) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        Long targetUserId = resolverUsuarioObjetivo(autenticado, usuarioId);
        if (targetUserId == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para asignar membresía a otro usuario", null));
        }

        Usuario usuario = usuarioRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + targetUserId));

        LocalDate hoy = LocalDate.now();
        // Bloqueo para evitar doble solicitud/activación concurrente
        List<Membresia> pendientes = membresiaRepository.findByUsuarioIdAndEstadoPagoForUpdate(targetUserId, "PENDIENTE");
        if (!pendientes.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiResponse<>(false, "Ya cuentas con una solicitud de membresía pendiente de pago en recepción", null));
        }

        if (membresiaRepository.existsByUsuarioIdAndActivaTrueAndEstadoPagoIgnoreCaseAndFechaFinGreaterThanEqual(targetUserId, "PAGADO", hoy)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiResponse<>(false, "El usuario ya tiene una membresía activa vigente", null));
        }

        LocalDate fechaFin;
        Double precio;
        String tipoNormalizado = tipoPase == null ? "" : tipoPase.trim().toUpperCase();
        switch (tipoNormalizado) {
            case "VISITA":
                fechaFin = hoy;
                precio = 50.0;
                break;
            case "SEMANAL":
                fechaFin = hoy.plusDays(7);
                precio = 150.0;
                break;
            case "MENSUAL":
                fechaFin = hoy.plusMonths(1);
                precio = 450.0;
                break;
            case "ANUAL":
                fechaFin = hoy.plusYears(1);
                precio = 4200.0;
                break;
            default:
                throw new BusinessRuleException("Tipo de pase no válido: " + tipoPase);
        }

        Membresia nueva = new Membresia(usuario, tipoNormalizado, hoy, fechaFin, false);
        nueva.setPrecio(precio);
        nueva.setEstadoPago("PENDIENTE");
        Membresia guardada = membresiaRepository.save(nueva);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(true, "Solicitud generada. Realiza tu pago en recepción por $" + precio, toResponse(guardada)));
    }

    @PutMapping("/confirmar-pago/{membresiaId}")
    @Transactional
    @Operation(summary = "Confirmar pago por ID de membresía", description = "Activa una membresía pendiente mediante su ID.")
    public ResponseEntity<ApiResponse<MembresiaResponse>> confirmarPagoMembresia(@PathVariable Long membresiaId) {
        Membresia membresia = membresiaRepository.findByIdForUpdate(membresiaId)
                .orElseThrow(() -> new ResourceNotFoundException("Membresía no encontrada con ID: " + membresiaId));

        if ("PAGADO".equalsIgnoreCase(membresia.getEstadoPago()) && Boolean.TRUE.equals(membresia.getActiva())) {
            throw new ConflictException("Esta membresía ya tiene un pago confirmado");
        }

        activarMembresia(membresia);
        Membresia actualizada = membresiaRepository.save(membresia);
        return ResponseEntity.ok(new ApiResponse<>(true, "Pago confirmado. Membresía activada correctamente.", toResponse(actualizada)));
    }

    @PutMapping("/confirmar-pago-usuario/{usuarioId}")
    @Transactional
    @Operation(summary = "Confirmar pago por ID de usuario", description = "Activa la última membresía pendiente de un usuario.")
    public ResponseEntity<ApiResponse<MembresiaResponse>> confirmarPagoPorUsuarioId(@PathVariable Long usuarioId) {
        List<Membresia> pendientes = membresiaRepository.findByUsuarioIdAndEstadoPagoForUpdate(usuarioId, "PENDIENTE");
        Membresia membresia = pendientes.stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró una membresía pendiente para el usuario ID: " + usuarioId));

        activarMembresia(membresia);
        Membresia actualizada = membresiaRepository.save(membresia);
        return ResponseEntity.ok(new ApiResponse<>(true, "Pago confirmado para el usuario #" + usuarioId + ". QR activado.", toResponse(actualizada)));
    }

    @PutMapping("/confirmar-pago-por-correo")
    @Transactional
    @Operation(summary = "Confirmar pago por correo", description = "Activa la última membresía pendiente de un usuario buscando por email.")
    public ResponseEntity<ApiResponse<MembresiaResponse>> confirmarPagoPorCorreo(@RequestParam String email) {
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email == null ? "" : email.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con el correo: " + email));

        List<Membresia> pendientes = membresiaRepository.findByUsuarioIdAndEstadoPagoForUpdate(usuario.getId(), "PENDIENTE");
        Membresia membresia = pendientes.stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró una membresía pendiente para este usuario"));

        activarMembresia(membresia);
        Membresia actualizada = membresiaRepository.save(membresia);
        return ResponseEntity.ok(new ApiResponse<>(true, "Pago confirmado por correo. Membresía activada correctamente.", toResponse(actualizada)));
    }

    @GetMapping("/generar-qr/{usuarioId}")
    @Operation(summary = "Generar pase QR", description = "Devuelve los datos del QR si el usuario autenticado (o admin) tiene una membresía activa y pagada.")
    public ResponseEntity<ApiResponse<QrResponse>> generarPaseQr(@PathVariable Long usuarioId) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!esAdminOPropietario(autenticado, usuarioId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para generar este QR", null));
        }

        Optional<Membresia> membresiaOpt = membresiaRepository
                .findFirstByUsuarioIdAndActivaTrueAndFechaFinGreaterThanEqualOrderByIdDesc(usuarioId, LocalDate.now());
        if (membresiaOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiResponse<>(false, "No tienes una membresía activa vigente", null));
        }

        Membresia membresia = membresiaOpt.get();
        if (!"PAGADO".equalsIgnoreCase(membresia.getEstadoPago())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiResponse<>(false, "Debes liquidar tu membresía en recepción para obtener el Pase QR", null));
        }

        QrResponse qrPayload = new QrResponse(usuarioId, membresia.getId(), membresia.getTipoPase(),
                membresia.getFechaFin(), membresia.getPrecio(), membresia.getEstadoPago());
        return ResponseEntity.ok(new ApiResponse<>(true, "QR generado exitosamente", qrPayload));
    }

    @GetMapping("/usuario/{usuarioId}")
    @Operation(summary = "Obtener membresía actual", description = "Consulta la membresía más reciente del usuario autenticado (o admin).")
    public ResponseEntity<ApiResponse<MembresiaResponse>> obtenerMembresiaActivaUsuario(@PathVariable Long usuarioId) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!esAdminOPropietario(autenticado, usuarioId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para consultar esta membresía", null));
        }

        List<Membresia> membresias = membresiaRepository.findByUsuarioIdOrderByIdDesc(usuarioId);
        if (membresias.isEmpty()) {
            throw new ResourceNotFoundException("No se encontró una membresía registrada para este usuario");
        }
        return ResponseEntity.ok(new ApiResponse<>(true, "Membresía recuperada con éxito", toResponse(membresias.get(0))));
    }

    @GetMapping("/usuario/{usuarioId}/historial")
    @Operation(summary = "Historial de membresías", description = "Lista las membresías del usuario autenticado (o admin).")
    public ResponseEntity<ApiResponse<List<MembresiaResponse>>> obtenerHistorialMembresias(@PathVariable Long usuarioId) {
        Usuario autenticado = obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!esAdminOPropietario(autenticado, usuarioId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiResponse<>(false, "No tienes permisos para consultar este historial", null));
        }

        List<MembresiaResponse> membresias = membresiaRepository.findByUsuarioIdOrderByIdDesc(usuarioId)
                .stream().map(this::toResponse).collect(Collectors.toList());
        return ResponseEntity.ok(new ApiResponse<>(true, "Historial de membresías recuperado", membresias));
    }

    private void activarMembresia(Membresia membresia) {
        LocalDate fechaPago = LocalDate.now();
        LocalDate fechaFin;
        switch (membresia.getTipoPase().trim().toUpperCase()) {
            case "VISITA":
                fechaFin = fechaPago;
                break;
            case "SEMANAL":
                fechaFin = fechaPago.plusDays(7);
                break;
            case "MENSUAL":
                fechaFin = fechaPago.plusMonths(1);
                break;
            case "ANUAL":
                fechaFin = fechaPago.plusYears(1);
                break;
            default:
                throw new BusinessRuleException("Tipo de membresía no válido");
        }
        membresia.setFechaInicio(fechaPago);
        membresia.setFechaFin(fechaFin);
        membresia.setActiva(true);
        membresia.setEstadoPago("PAGADO");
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

    private Long resolverUsuarioObjetivo(Usuario autenticado, Long usuarioIdSolicitado) {
        String rol = autenticado.getRol() == null ? "USER" : autenticado.getRol().replaceFirst("^ROLE_", "").toUpperCase();
        if ("ADMIN".equals(rol)) {
            return (usuarioIdSolicitado != null && usuarioIdSolicitado > 0) ? usuarioIdSolicitado : autenticado.getId();
        }
        if (usuarioIdSolicitado != null && !usuarioIdSolicitado.equals(autenticado.getId())) {
            return null;
        }
        return autenticado.getId();
    }

    private MembresiaResponse toResponse(Membresia m) {
        Long usuarioId = m.getUsuario() != null ? m.getUsuario().getId() : null;
        String nombre = m.getUsuario() != null ? m.getUsuario().getNombre() : null;
        String email = m.getUsuario() != null ? m.getUsuario().getEmail() : null;
        return new MembresiaResponse(m.getId(), usuarioId, nombre, email, m.getTipoPase(), m.getFechaInicio(),
                m.getFechaFin(), m.getActiva(), m.getPrecio(), m.getEstadoPago());
    }
}
