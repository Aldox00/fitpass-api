package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.GimnasioRequest;
import com.fitpass.dto.GimnasioResponse;
import com.fitpass.entity.Gimnasio;
import com.fitpass.service.GimnasioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/gimnasios")
public class GimnasioController {

    private final GimnasioService gimnasioService;

    public GimnasioController(GimnasioService gimnasioService) {
        this.gimnasioService = gimnasioService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<GimnasioResponse>>> listarGimnasios(
            @RequestParam(required = false) String ciudad) {
        List<Gimnasio> lista;
        if (ciudad != null && !ciudad.isBlank()) {
            lista = gimnasioService.buscarPorCiudad(ciudad);
        } else {
            lista = gimnasioService.obtenerTodosActivos();
        }
        List<GimnasioResponse> resp = lista.stream().map(this::toResponse).collect(Collectors.toList());
        return ResponseEntity.ok(new ApiResponse<>(true, "Gimnasios recuperados exitosamente", resp));
    }

    @GetMapping("/cercanos")
    public ResponseEntity<ApiResponse<List<GimnasioResponse>>> obtenerCercanos(
            @RequestParam(required = false, defaultValue = "Suchiapa") String ciudad,
            @RequestParam(required = false) Double latitud,
            @RequestParam(required = false) Double longitud) {

        List<GimnasioResponse> cercanos = gimnasioService.buscarCercanos(ciudad, latitud, longitud)
                .stream().map(this::toResponse).collect(Collectors.toList());
        return ResponseEntity.ok(new ApiResponse<>(true, "Gimnasios cercanos encontrados correctamente", cercanos));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<GimnasioResponse>> crearGimnasio(@Valid @RequestBody GimnasioRequest request) {
        Gimnasio nuevoGimnasio = gimnasioService.registrarGimnasio(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ApiResponse<>(true, "Gimnasio registrado correctamente", toResponse(nuevoGimnasio)));
    }

    private GimnasioResponse toResponse(Gimnasio g) {
        return new GimnasioResponse(g.getId(), g.getNombre(), g.getCiudad(), g.getDireccion(),
                g.getLatitud(), g.getLongitud(), g.getEsActivo());
    }
}
