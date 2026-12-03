package com.fitpass.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitpass.dto.LoginRequest;
import com.fitpass.dto.RegisterRequest;
import com.fitpass.dto.UsuarioResponse;
import com.fitpass.entity.Usuario;
import com.fitpass.repository.UsuarioRepository;
import com.fitpass.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Value("${BREVO_API_KEY:}")
    private String brevoApiKey;

    @Value("${BREVO_SENDER_EMAIL:fitpass.oficial@gmail.com}")
    private String brevoSenderEmail;

    private static class CodigoOtpInfo {
        final String codigo;
        final long expiraEnMillis;
        int intentosFallidos;

        CodigoOtpInfo(String codigo, long expiraEnMillis) {
            this.codigo = codigo;
            this.expiraEnMillis = expiraEnMillis;
            this.intentosFallidos = 0;
        }
    }

    private final Map<String, CodigoOtpInfo> codigosRecuperacion = new ConcurrentHashMap<>();

    public UsuarioService(
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            ObjectMapper objectMapper
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public UsuarioResponse registrar(RegisterRequest request) {
        String emailLimpio = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : "";

        if (usuarioRepository.existsByEmailIgnoreCase(emailLimpio)) {
            throw new IllegalArgumentException("El correo ya está registrado en FitPass");
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(request.getNombre());
        usuario.setEmail(emailLimpio);
        usuario.setPassword(passwordEncoder.encode(request.getPassword()));
        // Seguridad: todo registro público nace como SOCIO
        usuario.setRol("SOCIO");

        Usuario guardado = usuarioRepository.save(usuario);
        return mapToResponseConToken(guardado);
    }

    public UsuarioResponse login(LoginRequest request) {
        String emailLimpio = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : "";

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(emailLimpio)
                .orElseThrow(() -> new IllegalArgumentException("Credenciales inválidas"));

        if (!passwordEncoder.matches(request.getPassword(), usuario.getPassword())) {
            throw new IllegalArgumentException("Credenciales inválidas");
        }

        return mapToResponseConToken(usuario);
    }

    public UsuarioResponse loginORegistrarGoogle(String idToken) {
        String emailGoogle = (idToken != null && idToken.contains("@"))
                ? idToken.trim().toLowerCase()
                : "usuario.google@fitpass.com";

        String nombreGenerado = emailGoogle.split("@")[0];
        String nombreGoogle = nombreGenerado.substring(0, 1).toUpperCase() + nombreGenerado.substring(1);

        Optional<Usuario> usuarioOpt = usuarioRepository.findByEmailIgnoreCase(emailGoogle);
        Usuario usuario;

        if (usuarioOpt.isPresent()) {
            usuario = usuarioOpt.get();
        } else {
            usuario = new Usuario();
            usuario.setNombre(nombreGoogle);
            usuario.setEmail(emailGoogle);
            usuario.setPassword(passwordEncoder.encode("GOOGLE_AUTH_SECURE_TOKEN"));
            usuario.setRol("SOCIO");
            usuario = usuarioRepository.save(usuario);
        }

        return mapToResponseConToken(usuario);
    }

    public void enviarCodigoRecuperacion(String email) {
        String emailLimpio = email != null ? email.trim().toLowerCase() : "";

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(emailLimpio)
                .orElseThrow(() -> new IllegalArgumentException("El correo no está registrado en FitPass"));

        if (brevoApiKey == null || brevoApiKey.isBlank()) {
            throw new IllegalStateException("Falta configurar la variable de entorno BREVO_API_KEY");
        }

        String codigo = String.format("%06d", new Random().nextInt(999999));
        long expiraEn15Min = System.currentTimeMillis() + (15 * 60 * 1000L);
        codigosRecuperacion.put(emailLimpio, new CodigoOtpInfo(codigo, expiraEn15Min));

        String nombreUsuario = (usuario.getNombre() != null && !usuario.getNombre().isBlank())
                ? usuario.getNombre().trim()
                : "Usuario";

        String plainText = """
                Hola %s,

                Recibimos una solicitud para restablecer tu contraseña en FitPass.
                Tu código de verificación es: %s

                Este código es válido por 15 minutos y tiene un máximo de 5 intentos. Si no solicitaste este cambio, ignora este correo.

                Equipo FitPass
                """.formatted(nombreUsuario, codigo);

        String htmlContent = """
                <div style="background-color: #f4f5f7; padding: 32px 16px; font-family: Arial, Helvetica, sans-serif;">
                    <div style="max-width: 480px; margin: 0 auto; background-color: #ffffff; border-radius: 12px; padding: 32px; border: 1px solid #e5e7eb;">
                        <h2 style="color: #FF5722; margin: 0 0 4px 0; font-size: 24px;">FitPass</h2>
                        <p style="color: #6b7280; font-size: 13px; margin: 0 0 24px 0;">Acceso a Gimnasios</p>

                        <p style="color: #111827; font-size: 16px; margin: 0 0 12px 0;">Hola <strong>%s</strong>,</p>
                        <p style="color: #374151; font-size: 14px; line-height: 1.6; margin: 0 0 24px 0;">
                            Recibimos una solicitud para restablecer la contraseña de tu cuenta. Usa el siguiente código de verificación en la aplicación:
                        </p>

                        <div style="background-color: #fff7ed; border: 1px solid #fdba74; border-radius: 10px; padding: 18px; text-align: center; margin-bottom: 24px;">
                            <span style="color: #ea580c; font-size: 32px; font-weight: bold; letter-spacing: 6px;">%s</span>
                        </div>

                        <p style="color: #6b7280; font-size: 12px; line-height: 1.5; margin: 0;">
                            Este código caduca en 15 minutos y tiene un máximo de 5 intentos. Si no solicitaste este cambio, puedes ignorar este mensaje de forma segura.
                        </p>
                    </div>
                </div>
                """.formatted(nombreUsuario, codigo);

        try {
            Map<String, Object> payload = Map.of(
                    "sender", Map.of("name", "FitPass", "email", brevoSenderEmail.trim()),
                    "to", List.of(Map.of("email", emailLimpio, "name", nombreUsuario)),
                    "subject", "Tu código de verificación de FitPass: " + codigo,
                    "textContent", plainText,
                    "htmlContent", htmlContent
            );

            String jsonBody = objectMapper.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(10))
                    .header("accept", "application/json")
                    .header("content-type", "application/json")
                    .header("api-key", brevoApiKey.trim())
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                codigosRecuperacion.remove(emailLimpio);
                throw new RuntimeException("Brevo rechazó el envío (" + response.statusCode() + "): " + response.body());
            }

        } catch (Exception e) {
            codigosRecuperacion.remove(emailLimpio);
            throw new RuntimeException("Error al enviar el correo de recuperación: " + e.getMessage(), e);
        }
    }

    public void verificarCodigoRecuperacion(String email, String codigoIngresado) {
        String emailLimpio = email != null ? email.trim().toLowerCase() : "";
        String codigoLimpio = codigoIngresado != null ? codigoIngresado.trim() : "";

        CodigoOtpInfo info = codigosRecuperacion.get(emailLimpio);

        if (info == null) {
            throw new IllegalArgumentException("No hay una solicitud de recuperación activa para este correo");
        }

        if (System.currentTimeMillis() > info.expiraEnMillis) {
            codigosRecuperacion.remove(emailLimpio);
            throw new IllegalArgumentException("El código de verificación ha expirado. Solicita uno nuevo");
        }

        if (!info.codigo.equals(codigoLimpio)) {
            info.intentosFallidos++;
            if (info.intentosFallidos >= 5) {
                codigosRecuperacion.remove(emailLimpio);
                throw new IllegalArgumentException("Demasiados intentos fallidos. Solicita un código nuevo");
            }
            throw new IllegalArgumentException("Código de verificación incorrecto");
        }
    }

    public void restablecerContrasena(String email, String codigoIngresado, String nuevaPassword) {
        String emailLimpio = email != null ? email.trim().toLowerCase() : "";
        String codigoLimpio = codigoIngresado != null ? codigoIngresado.trim() : "";
        CodigoOtpInfo info = codigosRecuperacion.get(emailLimpio);

        if (info == null) {
            throw new IllegalArgumentException("No hay una solicitud de recuperación activa para este correo");
        }

        if (System.currentTimeMillis() > info.expiraEnMillis) {
            codigosRecuperacion.remove(emailLimpio);
            throw new IllegalArgumentException("El código de verificación ha expirado. Solicita uno nuevo");
        }

        if (!info.codigo.equals(codigoLimpio)) {
            info.intentosFallidos++;
            if (info.intentosFallidos >= 5) {
                codigosRecuperacion.remove(emailLimpio);
                throw new IllegalArgumentException("Demasiados intentos fallidos. Solicita un código nuevo");
            }
            throw new IllegalArgumentException("Código de verificación incorrecto");
        }

        if (nuevaPassword == null || nuevaPassword.trim().length() < 6) {
            throw new IllegalArgumentException("La nueva contraseña debe tener al menos 6 caracteres");
        }

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(emailLimpio)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

        usuario.setPassword(passwordEncoder.encode(nuevaPassword.trim()));
        usuarioRepository.save(usuario);

        codigosRecuperacion.remove(emailLimpio);
    }

    public List<UsuarioResponse> obtenerTodos() {
        return usuarioRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public UsuarioResponse obtenerPorId(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado con ID: " + id));
        return mapToResponse(usuario);
    }

    public List<UsuarioResponse> buscarPorNombreOEmail(String criterio) {
        return usuarioRepository.findAll().stream()
                .filter(u -> u.getNombre().toLowerCase().contains(criterio.toLowerCase()) ||
                        u.getEmail().toLowerCase().contains(criterio.toLowerCase()))
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public UsuarioResponse actualizar(Long id, RegisterRequest request) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado con ID: " + id));

        usuario.setNombre(request.getNombre());
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        if (request.getRol() != null) {
            usuario.setRol(request.getRol());
        }

        Usuario actualizado = usuarioRepository.save(usuario);
        return mapToResponse(actualizado);
    }

    public void eliminar(Long id) {
        if (!usuarioRepository.existsById(id)) {
            throw new RuntimeException("Usuario no encontrado con ID: " + id);
        }
        usuarioRepository.deleteById(id);
    }

    private UsuarioResponse mapToResponse(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getRol()
        );
    }

    private UsuarioResponse mapToResponseConToken(Usuario usuario) {
        String token = jwtService.generarToken(usuario);
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getRol(),
                token
        );
    }
}