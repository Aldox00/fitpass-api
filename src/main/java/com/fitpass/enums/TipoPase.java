package com.fitpass.enums;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;


public enum TipoPase {

    VISITA(50.0) {
        @Override
        public LocalDate calcularFechaFin(LocalDate fechaInicio) {
            return fechaInicio;
        }
    },

    SEMANAL(150.0) {
        @Override
        public LocalDate calcularFechaFin(LocalDate fechaInicio) {
            return fechaInicio.plusDays(7);
        }
    },

    MENSUAL(450.0) {
        @Override
        public LocalDate calcularFechaFin(LocalDate fechaInicio) {
            return fechaInicio.plusMonths(1);
        }
    },

    ANUAL(4200.0) {
        @Override
        public LocalDate calcularFechaFin(LocalDate fechaInicio) {
            return fechaInicio.plusYears(1);
        }
    };

    private final Double precio;

    TipoPase(Double precio) {
        this.precio = precio;
    }

    public Double getPrecio() {
        return precio;
    }

    public abstract LocalDate calcularFechaFin(LocalDate fechaInicio);

    public static Optional<TipoPase> desde(String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(TipoPase.valueOf(valor.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
