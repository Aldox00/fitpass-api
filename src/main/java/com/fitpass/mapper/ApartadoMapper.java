package com.fitpass.mapper;

import com.fitpass.dto.ApartadoResponse;
import com.fitpass.entity.Apartado;

public final class ApartadoMapper {

    private ApartadoMapper() {
    }

    public static ApartadoResponse toResponse(Apartado apartado) {
        return new ApartadoResponse(
                apartado.getId(),
                apartado.getUsuarioId(),
                apartado.getNombreUsuario(),
                apartado.getProductoId(),
                apartado.getNombreProducto(),
                apartado.getCantidad(),
                apartado.getPrecioUnitario(),
                apartado.getEstado(),
                apartado.getCreadoEn()
        );
    }
}
