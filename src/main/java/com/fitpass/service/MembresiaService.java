package com.fitpass.service;

import com.fitpass.dto.MembresiaResponse;
import com.fitpass.dto.QrResponse;
import com.fitpass.entity.Membresia;
import com.fitpass.entity.Usuario;
import com.fitpass.enums.TipoPase;
import com.fitpass.exception.BusinessRuleException;
import com.fitpass.exception.ConflictException;
import com.fitpass.exception.ResourceNotFoundException;
import com.fitpass.mapper.MembresiaMapper;
import com.fitpass.repository.MembresiaRepository;
import com.fitpass.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class MembresiaService {

    private final MembresiaRepository membresiaRepository;
    private final UsuarioRepository usuarioRepository;

    public MembresiaService(MembresiaRepository membresiaRepository, UsuarioRepository usuarioRepository) {
        this.membresiaRepository = membresiaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public MembresiaResponse asignarMembresia(Long targetUserId, String tipoPase) {
        Usuario usuario = usuarioRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + targetUserId));

        LocalDate hoy = LocalDate.now();

        // Bloqueo para evitar doble solicitud/activación concurrente
        List<Membresia> pendientes = membresiaRepository.findByUsuarioIdAndEstadoPagoForUpdate(targetUserId, "PENDIENTE");
        if (!pendientes.isEmpty()) {
            throw new BusinessRuleException("Ya cuentas con una solicitud de membresía pendiente de pago en recepción");
        }

        if (membresiaRepository.existsByUsuarioIdAndActivaTrueAndEstadoPagoIgnoreCaseAndFechaFinGreaterThanEqual(targetUserId, "PAGADO", hoy)) {
            throw new BusinessRuleException("El usuario ya tiene una membresía activa vigente");
        }

        TipoPase tipo = TipoPase.desde(tipoPase)
                .orElseThrow(() -> new BusinessRuleException("Tipo de pase no válido: " + tipoPase));

        LocalDate fechaFin = tipo.calcularFechaFin(hoy);
        Double precio = tipo.getPrecio();

        Membresia nueva = new Membresia(usuario, tipo.name(), hoy, fechaFin, false);
        nueva.setPrecio(precio);
        nueva.setEstadoPago("PENDIENTE");

        return MembresiaMapper.toResponse(membresiaRepository.save(nueva));
    }

    @Transactional
    public MembresiaResponse confirmarPagoMembresia(Long membresiaId) {
        Membresia membresia = membresiaRepository.findByIdForUpdate(membresiaId)
                .orElseThrow(() -> new ResourceNotFoundException("Membresía no encontrada con ID: " + membresiaId));

        if ("PAGADO".equalsIgnoreCase(membresia.getEstadoPago()) && Boolean.TRUE.equals(membresia.getActiva())) {
            throw new ConflictException("Esta membresía ya tiene un pago confirmado");
        }

        activarMembresia(membresia);
        return MembresiaMapper.toResponse(membresiaRepository.save(membresia));
    }

    @Transactional
    public MembresiaResponse confirmarPagoPorUsuarioId(Long usuarioId) {
        List<Membresia> pendientes = membresiaRepository.findByUsuarioIdAndEstadoPagoForUpdate(usuarioId, "PENDIENTE");
        Membresia membresia = pendientes.stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró una membresía pendiente para el usuario ID: " + usuarioId));

        activarMembresia(membresia);
        return MembresiaMapper.toResponse(membresiaRepository.save(membresia));
    }

    @Transactional
    public MembresiaResponse confirmarPagoPorCorreo(String email) {
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email == null ? "" : email.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con el correo: " + email));

        List<Membresia> pendientes = membresiaRepository.findByUsuarioIdAndEstadoPagoForUpdate(usuario.getId(), "PENDIENTE");
        Membresia membresia = pendientes.stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró una membresía pendiente para este usuario"));

        activarMembresia(membresia);
        return MembresiaMapper.toResponse(membresiaRepository.save(membresia));
    }

    @Transactional(readOnly = true)
    public QrResponse generarPaseQr(Long usuarioId) {
        Optional<Membresia> membresiaOpt = membresiaRepository
                .findFirstByUsuarioIdAndActivaTrueAndFechaFinGreaterThanEqualOrderByIdDesc(usuarioId, LocalDate.now());
        if (membresiaOpt.isEmpty()) {
            throw new BusinessRuleException("No tienes una membresía activa vigente");
        }

        Membresia membresia = membresiaOpt.get();
        if (!"PAGADO".equalsIgnoreCase(membresia.getEstadoPago())) {
            throw new BusinessRuleException("Debes liquidar tu membresía en recepción para obtener el Pase QR");
        }

        return MembresiaMapper.toQrResponse(membresia, usuarioId);
    }

    @Transactional(readOnly = true)
    public MembresiaResponse obtenerMembresiaActual(Long usuarioId) {
        List<Membresia> membresias = membresiaRepository.findByUsuarioIdOrderByIdDesc(usuarioId);
        if (membresias.isEmpty()) {
            throw new ResourceNotFoundException("No se encontró una membresía registrada para este usuario");
        }
        return MembresiaMapper.toResponse(membresias.get(0));
    }

    @Transactional(readOnly = true)
    public List<MembresiaResponse> obtenerHistorialMembresias(Long usuarioId) {
        return membresiaRepository.findByUsuarioIdOrderByIdDesc(usuarioId)
                .stream()
                .map(MembresiaMapper::toResponse)
                .collect(Collectors.toList());
    }

    private void activarMembresia(Membresia membresia) {
        TipoPase tipo = TipoPase.desde(membresia.getTipoPase())
                .orElseThrow(() -> new BusinessRuleException("Tipo de membresía no válido"));

        LocalDate fechaPago = LocalDate.now();
        membresia.setFechaInicio(fechaPago);
        membresia.setFechaFin(tipo.calcularFechaFin(fechaPago));
        membresia.setActiva(true);
        membresia.setEstadoPago("PAGADO");
    }
}
