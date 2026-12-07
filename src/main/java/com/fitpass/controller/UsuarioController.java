package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.PerfilResponse;
import com.fitpass.dto.UsuarioResponse;
import com.fitpass.entity.Usuario;
import com.fitpass.security.SecurityUtils;
import com.fitpass.service.UsuarioService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping("/perfil/{id}")
    public ResponseEntity<ApiResponse<PerfilResponse>> obtenerPerfil(@PathVariable Long id) {
        Usuario autenticado = SecurityUtils.obtenerUsuarioAutenticado();
        if (autenticado == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, "No autenticado", null));
        }
        if (!SecurityUtils.esAdminOPropietario(autenticado, id)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ApiResponse<>(false, "No tienes permisos para ver este perfil", null));
        }

        PerfilResponse perfilData = usuarioService.obtenerPerfil(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Perfil del usuario cargado exitosamente", perfilData));
    }

    @PutMapping("/hacer-admin")
    public ResponseEntity<ApiResponse<UsuarioResponse>> promoverAdmin(@RequestParam String email) {
        UsuarioResponse usuario = usuarioService.promoverAdmin(email);
        return ResponseEntity.ok(new ApiResponse<>(true, "Usuario promovido a Administrador con éxito", usuario));
    }
}
