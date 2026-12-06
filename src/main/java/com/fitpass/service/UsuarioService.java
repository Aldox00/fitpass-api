package com.fitpass.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitpass.dto.LoginRequest;
import com.fitpass.dto.RegisterRequest;
import com.fitpass.dto.UsuarioResponse;
import com.fitpass.entity.Usuario;
import com.fitpass.exception.BusinessRuleException;
import com.fitpass.exception.ResourceNotFoundException;
import com.fitpass.repository.UsuarioRepository;
import com.fitpass.security.JwtService;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final SecureRandom secureRandom;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;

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
            ObjectMapper objectMapper,
            @Value("${GOOGLE_CLIENT_ID:}") String googleClientId
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.objectMapper = objectMapper;
        this.secureRandom = new SecureRandom();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        if (googleClientId == null || googleClientId.isBlank()) {
            this.googleIdTokenVerifier = null;
        } else {
            this.googleIdTokenVerifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                    .setAudience(Collections.singletonList(googleClientId.trim()))
                    .build();
        }
    }

    public UsuarioResponse registrar(RegisterRequest request) {
        String emailLimpio = request.getEmail() != null ? request.getEmail().trim().toLowerCase() : "";

        if (usuarioRepository.existsByEmailIgnoreCase(emailLimpio)) {
            throw new BusinessRuleException("El correo ya está registrado en FitPass");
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
                .orElseThrow(() -> new BusinessRuleException("Credenciales inválidas"));

        if (!passwordEncoder.matches(request.getPassword(), usuario.getPassword())) {
            throw new BusinessRuleException("Credenciales inválidas");
        }

        return mapToResponseConToken(usuario);
    }

    public UsuarioResponse loginORegistrarGoogle(String idToken) {
        if (idToken == null || idToken.isBlank()) {
            throw new BusinessRuleException("El idToken de Google es obligatorio");
        }
        if (googleIdTokenVerifier == null) {
            throw new IllegalStateException("Falta configurar la variable de entorno GOOGLE_CLIENT_ID");
        }

        final GoogleIdToken googleIdToken;
        try {
            googleIdToken = googleIdTokenVerifier.verify(idToken.trim());
        } catch (GeneralSecurityException | java.io.IOException e) {
            throw new BusinessRuleException("No se pudo validar el token de Google");
        }

        if (googleIdToken == null) {
            throw new BusinessRuleException("Token de Google inválido");
        }

        GoogleIdToken.Payload payload = googleIdToken.getPayload();
        Boolean emailVerified = payload.getEmailVerified();
        String email = payload.getEmail();
        if (emailVerified == null || !emailVerified || email == null || email.isBlank()) {
            throw new BusinessRuleException("La cuenta de Google no tiene un correo verificado");
        }

        String emailGoogle = email.trim().toLowerCase();
        String nombreGoogle = payload.get("name") instanceof String n && !n.isBlank()
                ? n.trim()
                : generarNombreDesdeEmail(emailGoogle);

        Optional<Usuario> usuarioOpt = usuarioRepository.findByEmailIgnoreCase(emailGoogle);
        Usuario usuario;

        if (usuarioOpt.isPresent()) {
            usuario = usuarioOpt.get();
        } else {
            usuario = new Usuario();
            usuario.setNombre(nombreGoogle);
            usuario.setEmail(emailGoogle);
            // Contraseña aleatoria no utilizable para login por password; la cuenta se autentica via Google.
            usuario.setPassword(passwordEncoder.encode(UUID.randomUUID().toString() + UUID.randomUUID()));
            usuario.setRol("SOCIO");
            usuario = usuarioRepository.save(usuario);
        }

        return mapToResponseConToken(usuario);
    }

    private String generarNombreDesdeEmail(String email) {
        String base = email.split("@")[0];
        if (base.isBlank()) {
            return "Usuario";
        }
        return base.substring(0, 1).toUpperCase() + base.substring(1);
    }

    public void enviarCodigoRecuperacion(String email) {
        String emailLimpio = email != null ? email.trim().toLowerCase() : "";

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(emailLimpio)
                .orElseThrow(() -> new ResourceNotFoundException("El correo no está registrado en FitPass"));

        if (brevoApiKey == null || brevoApiKey.isBlank()) {
            throw new IllegalStateException("Falta configurar la variable de entorno BREVO_API_KEY");
        }

        String codigo = String.format("%06d", secureRandom.nextInt(1_000_000));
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
                throw new IllegalStateException("No se pudo enviar el correo de recuperación en este momento");
            }

        } catch (IllegalArgumentException | IllegalStateException | ResourceNotFoundException | BusinessRuleException e) {
            codigosRecuperacion.remove(emailLimpio);
            throw e;
        } catch (Exception e) {
            codigosRecuperacion.remove(emailLimpio);
            throw new IllegalStateException("Error al enviar el correo de recuperación");
        }
    }

    public void verificarCodigoRecuperacion(String email, String codigoIngresado) {
        String emailLimpio = email != null ? email.trim().toLowerCase() : "";
        String codigoLimpio = codigoIngresado != null ? codigoIngresado.trim() : "";

        CodigoOtpInfo info = codigosRecuperacion.get(emailLimpio);

        if (info == null) {
            throw new BusinessRuleException("No hay una solicitud de recuperación activa para este correo");
        }

        if (System.currentTimeMillis() > info.expiraEnMillis) {
            codigosRecuperacion.remove(emailLimpio);
            throw new BusinessRuleException("El código de verificación ha expirado. Solicita uno nuevo");
        }

        if (!info.codigo.equals(codigoLimpio)) {
            info.intentosFallidos++;
            if (info.intentosFallidos >= 5) {
                codigosRecuperacion.remove(emailLimpio);
                throw new BusinessRuleException("Demasiados intentos fallidos. Solicita un código nuevo");
            }
            throw new BusinessRuleException("Código de verificación incorrecto");
        }
    }

    public void restablecerContrasena(String email, String codigoIngresado, String nuevaPassword) {
        String emailLimpio = email != null ? email.trim().toLowerCase() : "";
        String codigoLimpio = codigoIngresado != null ? codigoIngresado.trim() : "";
        CodigoOtpInfo info = codigosRecuperacion.get(emailLimpio);

        if (info == null) {
            throw new BusinessRuleException("No hay una solicitud de recuperación activa para este correo");
        }

        if (System.currentTimeMillis() > info.expiraEnMillis) {
            codigosRecuperacion.remove(emailLimpio);
            throw new BusinessRuleException("El código de verificación ha expirado. Solicita uno nuevo");
        }

        if (!info.codigo.equals(codigoLimpio)) {
            info.intentosFallidos++;
            if (info.intentosFallidos >= 5) {
                codigosRecuperacion.remove(emailLimpio);
                throw new BusinessRuleException("Demasiados intentos fallidos. Solicita un código nuevo");
            }
            throw new BusinessRuleException("Código de verificación incorrecto");
        }

        if (nuevaPassword == null || nuevaPassword.trim().length() < 6) {
            throw new BusinessRuleException("La nueva contraseña debe tener al menos 6 caracteres");
        }

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(emailLimpio)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

        usuario.setPassword(passwordEncoder.encode(nuevaPassword.trim()));
        usuarioRepository.save(usuario);

        codigosRecuperacion.remove(emailLimpio);
    }

    public List<UsuarioResponse> obtenerTodos() {
        return usuarioRepository.findAll(org.springframework.data.domain.PageRequest.of(0, 200)).getContent()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public UsuarioResponse obtenerPorId(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + id));
        return mapToResponse(usuario);
    }

    public List<UsuarioResponse> buscarPorNombreOEmail(String criterio) {
        String q = criterio == null ? "" : criterio.trim();
        return usuarioRepository.findByNombreContainingIgnoreCaseOrEmailContainingIgnoreCase(q, q)
                .stream()
                .limit(100)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public UsuarioResponse actualizar(Long id, RegisterRequest request) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + id));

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
            throw new ResourceNotFoundException("Usuario no encontrado con ID: " + id);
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
