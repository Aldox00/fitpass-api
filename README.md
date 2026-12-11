# FitPass API

API backend para el sistema **FitPass** de gestión de membresías y control de acceso mediante códigos QR para gimnasios.

## Stack tecnológico
- Java / Spring Boot
- MySQL
- Docker

## Funciones principales
- Autenticación y control de sesión para endpoints protegidos.
- Gestión de membresías, vigencia y vinculación a gimnasio.
- Validación de códigos QR de acceso (`/api/v1/pases/escanear`) y escáner web para recepción.

## Ejecución
1. Configura las variables de entorno necesarias a partir de `.env.example` (sin subir secretos al repositorio).
2. Levanta la base de datos y ejecuta el servicio con Maven o Docker.
