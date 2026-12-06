package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.CrearProductoRequest;
import com.fitpass.dto.ErrorResponseDto;
import com.fitpass.dto.ProductoResponse;
import com.fitpass.entity.Producto;
import com.fitpass.exception.BusinessRuleException;
import com.fitpass.exception.ConflictException;
import com.fitpass.exception.ResourceNotFoundException;
import com.fitpass.repository.ProductoRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/productos")
@Tag(name = "Productos", description = "Gestión del catálogo y stock de la tienda FitPass")
@SecurityRequirement(name = "BearerAuth")
public class ProductoController {

    private final ProductoRepository productoRepository;

    public ProductoController(ProductoRepository productoRepository) {
        this.productoRepository = productoRepository;
    }

    @GetMapping
    @Operation(summary = "Listar productos", description = "Obtiene productos disponibles en el inventario.")
    public ResponseEntity<ApiResponse<List<ProductoResponse>>> obtenerProductos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 200);
        List<ProductoResponse> productos = productoRepository.findAll(
                org.springframework.data.domain.PageRequest.of(safePage, safeSize,
                        org.springframework.data.domain.Sort.by("nombre").ascending())
        ).getContent().stream().map(this::toResponse).collect(Collectors.toList());
        return ResponseEntity.ok(new ApiResponse<>(true, "Productos recuperados correctamente", productos));
    }

    @PostMapping
    @Operation(summary = "Crear producto", description = "Registra un nuevo producto validando nombre único, precio positivo y stock no negativo.")
    public ResponseEntity<ApiResponse<ProductoResponse>> crearProducto(@Valid @RequestBody CrearProductoRequest request) {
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

        Producto guardado = productoRepository.save(nuevo);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(true, "Producto creado exitosamente", toResponse(guardado)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar producto", description = "Actualiza los datos y existencias de un producto existente por su ID.")
    public ResponseEntity<ApiResponse<ProductoResponse>> actualizarProducto(
            @PathVariable Long id,
            @Valid @RequestBody CrearProductoRequest datos) {

        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + id));

        if (datos.precio() == null || datos.precio().compareTo(BigDecimal.ZERO) <= 0
                || datos.stock() == null || datos.stock() < 0) {
            throw new BusinessRuleException("Precio debe ser mayor a 0 y stock no puede ser negativo");
        }

        producto.setNombre(datos.nombre().trim());
        producto.setPrecio(datos.precio().doubleValue());
        producto.setStock(datos.stock());

        Producto actualizado = productoRepository.save(producto);
        return ResponseEntity.ok(new ApiResponse<>(true, "Producto actualizado correctamente", toResponse(actualizado)));
    }

    @PutMapping("/{id}/descontar-stock")
    @Operation(summary = "Descontar stock por venta", description = "Resta la cantidad vendida al stock actual del producto.")
    public ResponseEntity<ApiResponse<ProductoResponse>> descontarStock(
            @PathVariable Long id,
            @RequestParam int cantidad) {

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
        Producto actualizado = productoRepository.save(producto);
        return ResponseEntity.ok(new ApiResponse<>(true, "Stock descontado correctamente", toResponse(actualizado)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar producto", description = "Elimina un producto del catálogo por su ID.")
    public ResponseEntity<ApiResponse<Void>> eliminarProducto(@PathVariable Long id) {
        if (!productoRepository.existsById(id)) {
            throw new ResourceNotFoundException("Producto no encontrado con ID: " + id);
        }
        productoRepository.deleteById(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Producto eliminado exitosamente", null));
    }

    private ProductoResponse toResponse(Producto p) {
        return new ProductoResponse(p.getId(), p.getNombre(), p.getPrecio(), p.getStock());
    }
}
