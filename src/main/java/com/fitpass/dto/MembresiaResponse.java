package com.fitpass.dto;

import java.time.LocalDate;

public class MembresiaResponse {
    private Long id;
    private Long usuarioId;
    private String nombreUsuario;
    private String emailUsuario;
    private String tipoPase;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private Boolean activa;
    private Double precio;
    private String estadoPago;

    public MembresiaResponse() {
    }

    public MembresiaResponse(Long id, Long usuarioId, String nombreUsuario, String emailUsuario, String tipoPase,
                             LocalDate fechaInicio, LocalDate fechaFin, Boolean activa, Double precio, String estadoPago) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.nombreUsuario = nombreUsuario;
        this.emailUsuario = emailUsuario;
        this.tipoPase = tipoPase;
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
        this.activa = activa;
        this.precio = precio;
        this.estadoPago = estadoPago;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }
    public String getNombreUsuario() { return nombreUsuario; }
    public void setNombreUsuario(String nombreUsuario) { this.nombreUsuario = nombreUsuario; }
    public String getEmailUsuario() { return emailUsuario; }
    public void setEmailUsuario(String emailUsuario) { this.emailUsuario = emailUsuario; }
    public String getTipoPase() { return tipoPase; }
    public void setTipoPase(String tipoPase) { this.tipoPase = tipoPase; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDate fechaInicio) { this.fechaInicio = fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
    public void setFechaFin(LocalDate fechaFin) { this.fechaFin = fechaFin; }
    public Boolean getActiva() { return activa; }
    public void setActiva(Boolean activa) { this.activa = activa; }
    public Double getPrecio() { return precio; }
    public void setPrecio(Double precio) { this.precio = precio; }
    public String getEstadoPago() { return estadoPago; }
    public void setEstadoPago(String estadoPago) { this.estadoPago = estadoPago; }
}
