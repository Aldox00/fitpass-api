package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.CrearProductoRequest;
import com.fitpass.dto.ProductoResponse;
import com.fitpass.service.ProductoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/productos")
@Tag(name = "Productos", description = "Gestión del catálogo y stock de la tienda FitPass")
@SecurityRequirement(name = "BearerAuth")
public class ProductoController {

    private final ProductoService productoService;

    public ProductoController(ProductoService productoService) {
        this.productoService = productoService;
    }

    @GetMapping
    @Operation(summary = "Listar productos", description = "Obtiene productos disponibles en el inventario.")
    public ResponseEntity<ApiResponse<List<ProductoResponse>>> obtenerProductos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        List<ProductoResponse> productos = productoService.listar(page, size);
        return ResponseEntity.ok(new ApiResponse<>(true, "Productos recuperados correctamente", productos));
    }

    @PostMapping
    @Operation(summary = "Crear producto", description = "Registra un nuevo producto validando nombre único, precio positivo y stock no negativo.")
    public ResponseEntity<ApiResponse<ProductoResponse>> crearProducto(@Valid @RequestBody CrearProductoRequest request) {
        ProductoResponse guardado = productoService.crearProducto(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(true, "Producto creado exitosamente", guardado));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar producto", description = "Actualiza los datos y existencias de un producto existente por su ID.")
    public ResponseEntity<ApiResponse<ProductoResponse>> actualizarProducto(
            @PathVariable Long id,
            @Valid @RequestBody CrearProductoRequest datos) {
        ProductoResponse actualizado = productoService.actualizarProducto(id, datos);
        return ResponseEntity.ok(new ApiResponse<>(true, "Producto actualizado correctamente", actualizado));
    }

    @PutMapping("/{id}/descontar-stock")
    @Operation(summary = "Descontar stock por venta", description = "Resta la cantidad vendida al stock actual del producto.")
    public ResponseEntity<ApiResponse<ProductoResponse>> descontarStock(
            @PathVariable Long id,
            @RequestParam int cantidad) {
        ProductoResponse actualizado = productoService.descontarStock(id, cantidad);
        return ResponseEntity.ok(new ApiResponse<>(true, "Stock descontado correctamente", actualizado));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar producto", description = "Elimina un producto del catálogo por su ID.")
    public ResponseEntity<ApiResponse<Void>> eliminarProducto(@PathVariable Long id) {
        productoService.eliminarProducto(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Producto eliminado exitosamente", null));
    }
}
