package com.fitpass.dto;

import java.time.LocalDate;

public class QrResponse {
    private Long usuarioId;
    private Long membresiaId;
    private String tipoPase;
    private LocalDate fechaFin;
    private Double precio;
    private String estadoPago;

    public QrResponse() {
    }

    public QrResponse(Long usuarioId, Long membresiaId, String tipoPase, LocalDate fechaFin, Double precio, String estadoPago) {
        this.usuarioId = usuarioId;
        this.membresiaId = membresiaId;
        this.tipoPase = tipoPase;
        this.fechaFin = fechaFin;
        this.precio = precio;
        this.estadoPago = estadoPago;
    }

    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }
    public Long getMembresiaId() { return membresiaId; }
    public void setMembresiaId(Long membresiaId) { this.membresiaId = membresiaId; }
    public String getTipoPase() { return tipoPase; }
    public void setTipoPase(String tipoPase) { this.tipoPase = tipoPase; }
    public LocalDate getFechaFin() { return fechaFin; }
    public void setFechaFin(LocalDate fechaFin) { this.fechaFin = fechaFin; }
    public Double getPrecio() { return precio; }
    public void setPrecio(Double precio) { this.precio = precio; }
    public String getEstadoPago() { return estadoPago; }
    public void setEstadoPago(String estadoPago) { this.estadoPago = estadoPago; }
}
