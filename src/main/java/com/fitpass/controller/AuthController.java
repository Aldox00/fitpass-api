package com.fitpass.controller;

import com.fitpass.dto.ApiResponse;
import com.fitpass.dto.ForgotPasswordRequest;
import com.fitpass.dto.GoogleLoginRequest;
import com.fitpass.dto.LoginRequest;
import com.fitpass.dto.RegisterRequest;
import com.fitpass.dto.ResetPasswordRequest;
import com.fitpass.dto.UsuarioResponse;
import com.fitpass.dto.VerifyCodeRequest;
import com.fitpass.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UsuarioService usuarioService;

    public AuthController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UsuarioResponse>> registrar(@Valid @RequestBody RegisterRequest request) {
        UsuarioResponse usuario = usuarioService.registrar(request);
        return new ResponseEntity<>(ApiResponse.ok("Usuario registrado exitosamente", usuario), HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<UsuarioResponse>> login(@Valid @RequestBody LoginRequest request) {
        UsuarioResponse usuario = usuarioService.login(request);
        return ResponseEntity.ok(ApiResponse.ok("Inicio de sesión exitoso", usuario));
    }

    @PostMapping("/google")
    public ResponseEntity<ApiResponse<UsuarioResponse>> loginConGoogle(@Valid @RequestBody GoogleLoginRequest request) {
        UsuarioResponse usuario = usuarioService.loginORegistrarGoogle(request.getIdToken());
        return ResponseEntity.ok(ApiResponse.ok("Acceso con Google exitoso", usuario));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> solicitarRecuperacion(@Valid @RequestBody ForgotPasswordRequest request) {
        usuarioService.enviarCodigoRecuperacion(request.getEmail());
        return ResponseEntity.ok(ApiResponse.ok("Código de recuperación enviado a tu correo", null));
    }

    @PostMapping("/verify-code")
    public ResponseEntity<ApiResponse<Void>> verificarCodigo(@Valid @RequestBody VerifyCodeRequest request) {
        usuarioService.verificarCodigoRecuperacion(request.getEmail(), request.getCodigo());
        return ResponseEntity.ok(ApiResponse.ok("Código verificado correctamente", null));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> restablecerPassword(@Valid @RequestBody ResetPasswordRequest request) {
        usuarioService.restablecerContrasena(request.getEmail(), request.getCodigo(), request.getNuevaPassword());
        return ResponseEntity.ok(ApiResponse.ok("Contraseña actualizada con éxito", null));
    }
}