package com.fitpass.mapper;

import com.fitpass.dto.PaseResponse;
import com.fitpass.entity.Pase;

public final class PaseMapper {

    private PaseMapper() {
    }

    public static PaseResponse toResponse(Pase pase) {
        Long usuarioId = pase.getUsuario() != null ? pase.getUsuario().getId() : null;
        String nombreUsuario = pase.getUsuario() != null ? pase.getUsuario().getNombre() : null;
        Long gimnasioId = pase.getGimnasio() != null ? pase.getGimnasio().getId() : null;
        String nombreGimnasio = pase.getGimnasio() != null ? pase.getGimnasio().getNombre() : null;
        Long membresiaId = pase.getMembresia() != null ? pase.getMembresia().getId() : null;
        String tipoPase = pase.getMembresia() != null ? pase.getMembresia().getTipoPase() : null;
        return new PaseResponse(
                pase.getId(),
                usuarioId,
                nombreUsuario,
                gimnasioId,
                nombreGimnasio,
                membresiaId,
                tipoPase,
                pase.getFechaCheckIn(),
                pase.getFechaCheckOut(),
                pase.getEstado()
        );
    }
}
