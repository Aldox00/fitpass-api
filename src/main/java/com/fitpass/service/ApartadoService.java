package com.fitpass.service;

import com.fitpass.dto.ApartadoRequest;
import com.fitpass.dto.ApartadoResponse;
import com.fitpass.entity.Apartado;
import com.fitpass.entity.Producto;
import com.fitpass.entity.Usuario;
import com.fitpass.exception.BusinessRuleException;
import com.fitpass.exception.ForbiddenException;
import com.fitpass.exception.ResourceNotFoundException;
import com.fitpass.mapper.ApartadoMapper;
import com.fitpass.repository.ApartadoRepository;
import com.fitpass.repository.ProductoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ApartadoService {

    private final ApartadoRepository apartadoRepository;
    private final ProductoRepository productoRepository;

    public ApartadoService(ApartadoRepository apartadoRepository, ProductoRepository productoRepository) {
        this.apartadoRepository = apartadoRepository;
        this.productoRepository = productoRepository;
    }

    @Transactional(readOnly = true)
    public List<ApartadoResponse> listarTodosPendientes() {
        return apartadoRepository.findByEstadoOrderByCreadoEnDesc("PENDIENTE")
                .stream()
                .map(ApartadoMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ApartadoResponse> listarPendientes(Long usuarioId) {
        return apartadoRepository.findByUsuarioIdAndEstadoOrderByCreadoEnDesc(usuarioId, "PENDIENTE")
                .stream()
                .map(ApartadoMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public ApartadoResponse crearApartado(Usuario autenticado, ApartadoRequest request) {
        Producto producto = productoRepository.findByIdForUpdate(request.productoId())
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado"));

        int stockDisponible = producto.getStock() != null ? producto.getStock() : 0;
        if (stockDisponible < request.cantidad()) {
            throw new BusinessRuleException("Stock insuficiente. Disponible: " + stockDisponible);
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

        return ApartadoMapper.toResponse(apartadoRepository.save(apartado));
    }

    @Transactional
    public void cancelarApartado(Long id, Usuario autenticado) {
        Apartado apartado = apartadoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Apartado no encontrado"));

        if (!esAdmin(autenticado) && !autenticado.getId().equals(apartado.getUsuarioId())) {
            throw new ForbiddenException("No tienes permisos para cancelar este apartado");
        }

        if (!"PENDIENTE".equalsIgnoreCase(apartado.getEstado())) {
            throw new BusinessRuleException("Solo se pueden cancelar apartados pendientes");
        }

        apartado.setEstado("CANCELADO");
        apartadoRepository.save(apartado);
    }

    @Transactional
    public List<ApartadoResponse> cobrarApartadosSocio(Long usuarioId) {
        List<Apartado> pendientes = apartadoRepository.findByUsuarioIdAndEstadoForUpdate(usuarioId, "PENDIENTE");
        if (pendientes.isEmpty()) {
            throw new BusinessRuleException("El socio #" + usuarioId + " no tiene apartados pendientes");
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

        return pendientes.stream().map(ApartadoMapper::toResponse).collect(Collectors.toList());
    }

    private boolean esAdmin(Usuario usuario) {
        String rol = usuario.getRol() == null ? "USER" : usuario.getRol().replaceFirst("^ROLE_", "").toUpperCase();
        return "ADMIN".equals(rol);
    }
}