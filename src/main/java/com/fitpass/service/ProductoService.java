package com.fitpass.service;

import com.fitpass.dto.CrearProductoRequest;
import com.fitpass.dto.ProductoResponse;
import com.fitpass.entity.Producto;
import com.fitpass.exception.BusinessRuleException;
import com.fitpass.exception.ConflictException;
import com.fitpass.exception.ResourceNotFoundException;
import com.fitpass.mapper.ProductoMapper;
import com.fitpass.repository.ApartadoRepository;
import com.fitpass.repository.ProductoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final ApartadoRepository apartadoRepository;

    public ProductoService(ProductoRepository productoRepository, ApartadoRepository apartadoRepository) {
        this.productoRepository = productoRepository;
        this.apartadoRepository = apartadoRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listar(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);
        return productoRepository.findAll(
                        PageRequest.of(safePage, safeSize, Sort.by("nombre").ascending())
                ).getContent()
                .stream()
                .map(ProductoMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public ProductoResponse crearProducto(CrearProductoRequest request) {
        String nombreLimpio = request.nombre().trim();

        if (request.precio() == null || request.precio().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("El precio del producto debe ser mayor a 0");
        }
        if (request.stock() == null || request.stock() < 0) {
            throw new BusinessRuleException("El stock del producto no puede ser negativo");
        }
        if (productoRepository.existsByNombreIgnoreCase(nombreLimpio)) {
            throw new ConflictException("El producto ya se encuentra registrado");
        }

        Producto nuevo = new Producto();
        nuevo.setId(null);
        nuevo.setNombre(nombreLimpio);
        nuevo.setPrecio(request.precio().doubleValue());
        nuevo.setStock(request.stock());

        return ProductoMapper.toResponse(productoRepository.save(nuevo));
    }

    @Transactional
    public ProductoResponse actualizarProducto(Long id, CrearProductoRequest datos) {
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + id));

        if (datos.precio() == null || datos.precio().compareTo(BigDecimal.ZERO) <= 0
                || datos.stock() == null || datos.stock() < 0) {
            throw new BusinessRuleException("Precio debe ser mayor a 0 y stock no puede ser negativo");
        }

        String nombreLimpio = datos.nombre().trim();
        if (productoRepository.existsByNombreIgnoreCaseAndIdNot(nombreLimpio, id)) {
            throw new ConflictException("Ya existe otro producto con ese nombre");
        }

        producto.setNombre(nombreLimpio);
        producto.setPrecio(datos.precio().doubleValue());
        producto.setStock(datos.stock());

        return ProductoMapper.toResponse(productoRepository.save(producto));
    }

    @Transactional
    public ProductoResponse descontarStock(Long id, int cantidad) {
        if (cantidad <= 0) {
            throw new BusinessRuleException("La cantidad a descontar debe ser mayor a 0");
        }

        Producto producto = productoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + id));

        int stockActual = producto.getStock() != null ? producto.getStock() : 0;
        if (stockActual < cantidad) {
            throw new BusinessRuleException("Stock insuficiente. Disponible: " + stockActual + ", solicitado: " + cantidad);
        }

        producto.setStock(stockActual - cantidad);
        return ProductoMapper.toResponse(productoRepository.save(producto));
    }

    @Transactional
    public void eliminarProducto(Long id) {
        if (!productoRepository.existsById(id)) {
            throw new ResourceNotFoundException("Producto no encontrado con ID: " + id);
        }
        if (apartadoRepository.existsByProductoIdAndEstado(id, "PENDIENTE")) {
            throw new BusinessRuleException("No se puede eliminar el producto porque tiene apartados pendientes");
        }
        productoRepository.deleteById(id);
    }
}
