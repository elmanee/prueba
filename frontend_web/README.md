# GPago Web

PWA de GPago para navegador. Usa JavaScript nativo y no requiere instalar dependencias.

## Uso local

1. Inicia el backend Spring Boot con PostgreSQL y Redis disponibles. El perfil `simulacion` se activa por defecto.
2. Desde esta carpeta ejecuta `npm run dev`.
3. Abre `http://localhost:4173`.

La interfaz guarda el JWT solo en la sesión de esa pestaña. Las solicitudes de API apuntan por defecto a `http://localhost:8080`. Para usar otra URL en el navegador, ejecuta en la consola del sitio `sessionStorage.setItem('gpago-api', 'https://tu-api')` y recarga la página. Para despliegue, agrega el origen web a `WEB_ALLOWED_ORIGINS` en el backend.

Los pagos son de demostración. El cliente usa `/api/simulacion/**`; nunca llama al endpoint de pago real.
