package com.fitpass;

import com.fitpass.dto.ApartadoRequest;
import com.fitpass.dto.ApartadoResponse;
import com.fitpass.dto.CrearProductoRequest;
import com.fitpass.dto.MembresiaResponse;
import com.fitpass.dto.PerfilResponse;
import com.fitpass.dto.ProductoResponse;
import com.fitpass.dto.QrResponse;
import com.fitpass.dto.UsuarioResponse;
import com.fitpass.entity.Usuario;
import com.fitpass.repository.UsuarioRepository;
import com.fitpass.service.ApartadoService;
import com.fitpass.service.MembresiaService;
import com.fitpass.service.ProductoService;
import com.fitpass.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FlujosNegocioTests {

    @Autowired
    private MembresiaService membresiaService;

    @Autowired
    private ProductoService productoService;

    @Autowired
    private ApartadoService apartadoService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private Usuario crearUsuario(String email) {
        Usuario usuario = new Usuario();
        usuario.setNombre("Socio de Prueba");
        usuario.setEmail(email);
        usuario.setPassword("password-de-prueba");
        usuario.setRol("SOCIO");
        return usuarioRepository.save(usuario);
    }

    @Test
    void membresia_flujo_completo_asignar_pagar_y_generar_qr() {
        Usuario usuario = crearUsuario("membresia@test.com");

        MembresiaResponse pendiente = membresiaService.asignarMembresia(usuario.getId(), "MENSUAL");
        assertFalse(pendiente.getActiva());
        assertEquals("PENDIENTE", pendiente.getEstadoPago());
        assertEquals(450.0, pendiente.getPrecio(), 0.001);

        MembresiaResponse pagada = membresiaService.confirmarPagoMembresia(pendiente.getId());
        assertTrue(pagada.getActiva());
        assertEquals("PAGADO", pagada.getEstadoPago());

        QrResponse qr = membresiaService.generarPaseQr(usuario.getId());
        assertEquals(pendiente.getId(), qr.getMembresiaId());
        assertEquals("PAGADO", qr.getEstadoPago());
    }

    @Test
    void apartado_descuenta_stock_al_cobrar() {
        ProductoResponse producto = productoService.crearProducto(
                new CrearProductoRequest("Proteína de prueba", new BigDecimal("100.00"), 10)
        );
        Usuario usuario = crearUsuario("apartado@test.com");

        ApartadoResponse apartado = apartadoService.crearApartado(
                usuario, new ApartadoRequest(producto.getId(), 3)
        );
        assertEquals("PENDIENTE", apartado.getEstado());
        assertEquals(3, apartado.getCantidad());

        List<ApartadoResponse> cobrados = apartadoService.cobrarApartadosSocio(usuario.getId());
        assertEquals(1, cobrados.size());
        assertEquals("COBRADO", cobrados.get(0).getEstado());

        ProductoResponse actualizado = productoService.listar(0, 100).stream()
                .filter(p -> p.getId().equals(producto.getId()))
                .findFirst()
                .orElseThrow();
        assertEquals(7, actualizado.getStock());
    }

    @Test
    void perfil_y_promocion_a_admin() {
        Usuario usuario = crearUsuario("perfil@test.com");

        PerfilResponse perfil = usuarioService.obtenerPerfil(usuario.getId());
        assertEquals(usuario.getEmail(), perfil.getUsuario().getEmail());
        assertEquals(0, perfil.getTotalCheckIns());
        assertEquals("Sin registro", perfil.getUltimoCheckIn());

        UsuarioResponse admin = usuarioService.promoverAdmin(usuario.getEmail());
        assertEquals("ADMIN", admin.getRol());
    }
}
