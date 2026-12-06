package com.fitpass.dto;

import java.util.List;

public class PerfilResponse {
    private UsuarioResponse usuario;
    private int totalCheckIns;
    private String ultimoCheckIn;
    private List<PaseResponse> historial;

    public PerfilResponse() {
    }

    public PerfilResponse(UsuarioResponse usuario, int totalCheckIns, String ultimoCheckIn, List<PaseResponse> historial) {
        this.usuario = usuario;
        this.totalCheckIns = totalCheckIns;
        this.ultimoCheckIn = ultimoCheckIn;
        this.historial = historial;
    }

    public UsuarioResponse getUsuario() { return usuario; }
    public void setUsuario(UsuarioResponse usuario) { this.usuario = usuario; }
    public int getTotalCheckIns() { return totalCheckIns; }
    public void setTotalCheckIns(int totalCheckIns) { this.totalCheckIns = totalCheckIns; }
    public String getUltimoCheckIn() { return ultimoCheckIn; }
    public void setUltimoCheckIn(String ultimoCheckIn) { this.ultimoCheckIn = ultimoCheckIn; }
    public List<PaseResponse> getHistorial() { return historial; }
    public void setHistorial(List<PaseResponse> historial) { this.historial = historial; }
}
