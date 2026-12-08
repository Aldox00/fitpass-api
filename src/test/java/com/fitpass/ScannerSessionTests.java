package com.fitpass;

import com.fitpass.entity.Usuario;
import com.fitpass.repository.UsuarioRepository;
import com.fitpass.security.ScannerSessionCookie;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ScannerSessionTests {

    private static final String PASSWORD = "ScannerTestPassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void paginaDelEscanerEsPublica() throws Exception {
        mockMvc.perform(get("/escaner.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/auth/scanner/session")));
    }

    @Test
    void soloAdminObtieneCookieHttpOnlyYLaCookieAutorizaElEscaneo() throws Exception {
        crearUsuario("admin.scanner@test.com", "ADMIN");

        MvcResult login = mockMvc.perform(post("/api/auth/scanner/session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin.scanner@test.com\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andExpect(header().string("Set-Cookie", containsString("Path=" + ScannerSessionCookie.PATH)))
                .andExpect(jsonPath("$.datos").value(org.hamcrest.Matchers.nullValue()))
                .andReturn();

        String cookieHeader = login.getResponse().getHeader("Set-Cookie");
        assertNotNull(cookieHeader);
        assertTrue(cookieHeader.contains("Secure"));
        String cookieValue = cookieHeader.substring(cookieHeader.indexOf('=') + 1).split(";", 2)[0];
        assertTrue(cookieValue.contains("."));

        mockMvc.perform(post("/api/v1/pases/escanear")
                        .cookie(new Cookie(ScannerSessionCookie.NAME, cookieValue))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigoQr\":\"qr-no-valido\",\"gimnasioId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("Token JWT"))));
    }

    @Test
    void socioNoPuedeCrearSesionDeEscaner() throws Exception {
        crearUsuario("socio.scanner@test.com", "SOCIO");

        mockMvc.perform(post("/api/auth/scanner/session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"socio.scanner@test.com\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void cerrarSesionExpiraLaCookieHttpOnly() throws Exception {
        mockMvc.perform(post("/api/auth/scanner/session/logout"))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("Path=" + ScannerSessionCookie.PATH)));
    }

    private void crearUsuario(String email, String rol) {
        Usuario usuario = new Usuario();
        usuario.setNombre("Usuario de prueba");
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(PASSWORD));
        usuario.setRol(rol);
        usuarioRepository.save(usuario);
    }
}
