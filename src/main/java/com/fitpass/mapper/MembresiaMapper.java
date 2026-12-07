package com.fitpass.mapper;

import com.fitpass.dto.MembresiaResponse;
import com.fitpass.dto.QrResponse;
import com.fitpass.entity.Membresia;

public final class MembresiaMapper {

    private MembresiaMapper() {
    }

    public static MembresiaResponse toResponse(Membresia membresia) {
        Long usuarioId = membresia.getUsuario() != null ? membresia.getUsuario().getId() : null;
        String nombre = membresia.getUsuario() != null ? membresia.getUsuario().getNombre() : null;
        String email = membresia.getUsuario() != null ? membresia.getUsuario().getEmail() : null;
        return new MembresiaResponse(
                membresia.getId(),
                usuarioId,
                nombre,
                email,
                membresia.getTipoPase(),
                membresia.getFechaInicio(),
                membresia.getFechaFin(),
                membresia.getActiva(),
                membresia.getPrecio(),
                membresia.getEstadoPago()
        );
    }

    public static QrResponse toQrResponse(Membresia membresia, Long usuarioId) {
        return new QrResponse(
                usuarioId,
                membresia.getId(),
                membresia.getTipoPase(),
                membresia.getFechaFin(),
                membresia.getPrecio(),
                membresia.getEstadoPago()
        );
    }
}
