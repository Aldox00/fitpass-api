# Escáner de accesos

El escáner se sirve desde `/escaner.html` en el mismo dominio que la API. No debe abrirse como archivo `file://`, porque la sesión segura depende de una cookie del backend.

El personal administrador inicia sesión con sus credenciales. El backend devuelve una cookie `HttpOnly`, `Secure` y `SameSite=Strict`, limitada a `/api/v1/pases`; el JWT no se incluye en la respuesta JSON ni se guarda en el JavaScript. Las cuentas sin rol `ADMIN` no pueden iniciar una sesión del escáner. La sesión dura lo mismo que `JWT_EXPIRATION_MS`; cerrar sesión elimina la cookie.

En producción, `SCANNER_COOKIE_SECURE` debe permanecer en `true` y el sitio debe usarse con HTTPS. Para desarrollo local por HTTP, se puede establecer `SCANNER_COOKIE_SECURE=false` únicamente en el `.env` local, que no se versiona.
