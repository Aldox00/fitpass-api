package com.fitpass.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class EscanearQrRequest {
    @NotBlank(message = "El código QR es obligatorio")
    private String codigoQr;

    @NotNull(message = "El gimnasioId es obligatorio")
    private Long gimnasioId;

    public EscanearQrRequest() {}
    public String getCodigoQr() { return codigoQr; }
    public void setCodigoQr(String codigoQr) { this.codigoQr = codigoQr; }
    public Long getGimnasioId() { return gimnasioId; }
    public void setGimnasioId(Long gimnasioId) { this.gimnasioId = gimnasioId; }
}
