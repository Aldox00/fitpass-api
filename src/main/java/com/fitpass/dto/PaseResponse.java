package com.fitpass.dto;

import java.time.LocalDateTime;

public class PaseResponse {
    private Long id;
    private Long usuarioId;
    private String nombreUsuario;
    private Long gimnasioId;
    private String nombreGimnasio;
    private Long membresiaId;
    private String tipoPase;
    private LocalDateTime fechaCheckIn;
    private LocalDateTime fechaCheckOut;
    private String estado;

    public PaseResponse() {
    }

    public PaseResponse(Long id, Long usuarioId, String nombreUsuario, Long gimnasioId, String nombreGimnasio,
                        Long membresiaId, String tipoPase, LocalDateTime fechaCheckIn, LocalDateTime fechaCheckOut, String estado) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.nombreUsuario = nombreUsuario;
        this.gimnasioId = gimnasioId;
        this.nombreGimnasio = nombreGimnasio;
        this.membresiaId = membresiaId;
        this.tipoPase = tipoPase;
        this.fechaCheckIn = fechaCheckIn;
        this.fechaCheckOut = fechaCheckOut;
        this.estado = estado;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }
    public String getNombreUsuario() { return nombreUsuario; }
    public void setNombreUsuario(String nombreUsuario) { this.nombreUsuario = nombreUsuario; }
    public Long getGimnasioId() { return gimnasioId; }
    public void setGimnasioId(Long gimnasioId) { this.gimnasioId = gimnasioId; }
    public String getNombreGimnasio() { return nombreGimnasio; }
    public void setNombreGimnasio(String nombreGimnasio) { this.nombreGimnasio = nombreGimnasio; }
    public Long getMembresiaId() { return membresiaId; }
    public void setMembresiaId(Long membresiaId) { this.membresiaId = membresiaId; }
    public String getTipoPase() { return tipoPase; }
    public void setTipoPase(String tipoPase) { this.tipoPase = tipoPase; }
    public LocalDateTime getFechaCheckIn() { return fechaCheckIn; }
    public void setFechaCheckIn(LocalDateTime fechaCheckIn) { this.fechaCheckIn = fechaCheckIn; }
    public LocalDateTime getFechaCheckOut() { return fechaCheckOut; }
    public void setFechaCheckOut(LocalDateTime fechaCheckOut) { this.fechaCheckOut = fechaCheckOut; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
}
