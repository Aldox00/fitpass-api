package com.fitpass.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Solicitud para registrar un check-in en gimnasio")
public class CheckInRequest {

    @Schema(description = "ID del gimnasio", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "El ID del gimnasio es obligatorio")
    private Long gimnasioId;

    public CheckInRequest() {}

    public CheckInRequest(Long gimnasioId) {
        this.gimnasioId = gimnasioId;
    }

    public Long getGimnasioId() { return gimnasioId; }
    public void setGimnasioId(Long gimnasioId) { this.gimnasioId = gimnasioId; }
}
