package com.fitpass.dto;

public class GimnasioResponse {
    private Long id;
    private String nombre;
    private String ciudad;
    private String direccion;
    private Double latitud;
    private Double longitud;
    private Boolean esActivo;

    public GimnasioResponse() {}
    public GimnasioResponse(Long id, String nombre, String ciudad, String direccion, Double latitud, Double longitud, Boolean esActivo) {
        this.id = id; this.nombre = nombre; this.ciudad = ciudad; this.direccion = direccion;
        this.latitud = latitud; this.longitud = longitud; this.esActivo = esActivo;
    }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public Double getLatitud() { return latitud; }
    public void setLatitud(Double latitud) { this.latitud = latitud; }
    public Double getLongitud() { return longitud; }
    public void setLongitud(Double longitud) { this.longitud = longitud; }
    public Boolean getEsActivo() { return esActivo; }
    public void setEsActivo(Boolean esActivo) { this.esActivo = esActivo; }
}
