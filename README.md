# Proyecto Integrador: Onboarding de Clientes Personas Físicas y Backend GestoPago

**Docente:** Francisco Hasaní Barrera Portilla

**Materia:** Aplicaciones Web Progresivas

**Alumno:** Carlos Manuel Palma Muñoz

**Matrícula:** 1222100814

---

# Proyecto de Integración Backend - GestoPago

Este repositorio contiene el backend de GPago, con PostgreSQL y un perfil de pagos simulados activo por defecto. El código conserva una integración opcional con GestoPago, pero el perfil de simulación no depende del proveedor ni de Redis.

---

## 1. Descripción General de la Solución

El objetivo principal del módulo es consumir el endpoint de catálogo de productos externo (`GET /sistema/service/getProductList.do`) administrado por GestoPago.

El flujo de integración está completamente automatizado y protegido:
* **Autenticación Dinámica:** El consumo del catálogo requiere un *Bearer Token*, el cual no está quemado (hardcoded) en el código. El sistema cuenta con un *Scheduler* que solicita dinámicamente el token utilizando las credenciales base parametrizadas en `application.properties`.
* **Sincronización Nocturna:** Un proceso Cron (job) se ejecuta de madrugada para refrescar de forma proactiva el catálogo.

![alt text](image-7.png)

---

## 2. Arquitectura de Capas e Implementación

El proyecto sigue una arquitectura limpia (Clean Architecture) dividida en las siguientes capas lógicas:

* **Controller:** Expone los endpoints internos para el consumo del frontend o aplicaciones satélites.
* **Service (`service` y `service.impl`):** Contiene la lógica de negocio, validación y persistencia de base de datos.
* **Client / Integration (`client`):** Capa de comunicación HTTP declarativa utilizando **Spring Cloud OpenFeign** para dialogar con los endpoints de GestoPago.
* **DTOs (`model` y `entity`):** Mapeo de objetos de transferencia de datos (JSON) y entidades JPA.
* **Configuración (`config`):** Ajustes de Beans, seguridad y base de datos.

### Persistencia sin Redis
El proyecto ya no requiere un servidor Redis. El perfil `simulacion` (activo por defecto) usa tablas `simulacion_*` y no consulta GestoPago. Si se habilitara el perfil externo, sus catálogos y tokens se persisten en PostgreSQL.
![alt text](image-8.png)
![alt text](image-9.png)
![alt text](image-10.png)

---

## 3. Configuración y Manejo de Credenciales

Toda la configuración sensible, URLs de endpoints, IDs de distribuidor, códigos de dispositivo y cron jobs se externalizaron en `application.properties`.
* **Protección de Secretos:** Ningún *password* o *token* se encuentra embebido en el código fuente de Java.
* **Manejo del token externo:** La integración opcional persiste su token en PostgreSQL. El perfil de simulación no lo solicita ni lo necesita.

---

## 4. Manejo de Excepciones y Resiliencia

El backend está preparado para fallos de red y caídas del proveedor externo:

* **ErrorDecoder Feign (`GestoPagoErrorDecoder`):** Intercepta respuestas HTTP (400, 401, 403, 404, 500, 503) desde GestoPago y las traduce en excepciones controladas.
* **GlobalExceptionHandler:** Utilizando `@RestControllerAdvice`, el sistema captura las fallas de comunicación, *Timeouts* de conexión y errores de autenticación, traduciéndolas en respuestas JSON homogéneas (`GenericResponse`). Nunca se exponen *Stack Traces* al usuario final.
* **Tolerancia a Fallos en Schedulers:** El job de sincronización nocturna envuelve su llamado en bloques *try-catch* para garantizar que un fallo en la API externa no congele o destruya el hilo principal de tareas de Spring Boot.

---

## 5. Estrategia de Logging y Monitoreo

La aplicación implementa SLF4J con estrategias claras de trazabilidad:
* **Trazabilidad de inicio a fin:** Se emiten logs (`log.info`) al arrancar una petición a GestoPago y al finalizarla, midiendo la cantidad de productos recuperados y persistidos.
* **Protección de Datos Sensibles:** La impresión del *Bearer Token* se ha omitido explícitamente en todos los niveles de log (incluso en nivel `DEBUG` de Feign) para cumplir con normativas de seguridad de la información.
* **Diagnóstico de Errores:** Excepciones externas generan trazas de error (`log.error`) detallando el código HTTP o causa de la falla para facilitar la tarea del equipo de soporte.

---

# Módulo 2: Onboarding de Clientes Personas Físicas

## 1. Objetivo del Proyecto
Desarrollar una aplicación backend robusta y segura mediante Java y Spring Boot que permita gestionar el registro (onboarding) de clientes personas físicas. El sistema valida estrictamente las reglas de negocio, persiste la información de manera relacional, crea automáticamente cuentas bancarias con saldo de $0.00, y genera credenciales de acceso seguras para los usuarios.

## 2. Arquitectura y Tecnologías Utilizadas
Para asegurar la escalabilidad, mantenibilidad y seguridad, la solución fue implementada bajo una arquitectura basada en capas (Controller, Service, Repository, Entity, DTO):

*   **Lenguaje:** Java 21 (o 17+)
*   **Framework:** Spring Boot 3.3.x
*   **Seguridad:** Spring Security (Stateless) con encriptación BCrypt y autenticación mediante JWT (JSON Web Tokens).
*   **Persistencia:** Spring Data JPA (Hibernate) conectado a PostgreSQL.
*   **Migraciones:** Flyway para el versionado seguro y automático del esquema de base de datos (DDL).
*   **Validaciones:** Spring Boot Starter Validation (Regex estrictas para CURP, RFC, Correos y contraseñas).

## 3. Diseño de la Base de Datos (Modelo Relacional)
Se diseñó un modelo de datos normalizado contemplando las siguientes entidades principales:
*   **clientes:** Contiene la información general, validada con llaves únicas (UK) en CURP y RFC.
*   **usuarios:** Entidad generada automáticamente al registrar el cliente. Almacena el correo y la contraseña cifrada (hash). Relación 1:1 con el cliente.
*   **cuentas:** Generada automáticamente al onboarding, vinculada al cliente (1:N).
*   **domicilios:** Almacena la ubicación física vinculada (1:N) al cliente.

*(Ver diagrama Entidad-Relación adjunto en los entregables del proyecto).*

## 4. Implementación de Reglas de Negocio
El sistema cumple con el 100% de las validaciones solicitadas:
1.  **Mayoría de edad:** Se calcula y rechaza mediante `ClienteService` si el usuario tiene menos de 18 años.
2.  **Unicidad:** La base de datos y el código previenen CURPs, RFCs y Correos duplicados.
3.  **Contraseñas Fuertes:** Se implementó una expresión regular que exige mínimo 8 caracteres, mayúscula, minúscula, número y carácter especial. Almacenada exclusivamente como Hash (BCrypt).
4.  **Cuentas Bancarias:** Al registrarse un cliente, se genera su cuenta en estatus `ACTIVA` y con saldo base de `$0.00` validado por anotaciones `@PositiveOrZero`.
5.  **Baja Lógica:** El endpoint `DELETE` inactiva al cliente y sus cuentas/usuarios en cascada lógica, sin borrar el registro físico.

## 5. Endpoints Principales (API REST)

### 5.1 Clientes
*   `POST /api/v1/clientes` - Registro de un nuevo cliente.
*   `GET /api/v1/clientes` - Obtener lista de clientes activos.
*   `GET /api/v1/clientes/{id}` - Búsqueda por ID.
*   `GET /api/v1/clientes/curp/{curp}` - Búsqueda por CURP.
*   `GET /api/v1/clientes/rfc/{rfc}` - Búsqueda por RFC.
*   `PUT /api/v1/clientes/{id}` - Actualización de datos (excepto CURP, RFC y Cuenta).
*   `DELETE /api/v1/clientes/{id}` - Baja lógica del cliente.

### 5.2 Cuentas
*   `GET /api/v1/cuentas/{numeroCuenta}` - Búsqueda de cuenta específica.
*   `GET /api/v1/cuentas/activas` - Lista de cuentas activas.
*   `GET /api/v1/cuentas/{numeroCuenta}/saldo` - Obtener saldo actual.

### 5.3 Seguridad y Autenticación
*   `POST /auth/login` - Inicio de sesión y emisión de JWT.
*   `GET /api/v1/usuarios/{id}` - Búsqueda de usuario.
*   `PUT /api/v1/usuarios/{id}/password` - Actualización de contraseña.

## 6. Evidencias de Pruebas Realizadas (Testing)
*(Añadir aquí capturas de pantalla)*

*   Postman: Registro Exitoso de Cliente (201 Created).
        ![alt text](image-1.png)
        ![alt text](image.png)
*   Postman: Error 409 Conflict por RFC/CURP Duplicado.
        ![alt text](image-2.png)
*   Postman: Error 400 Bad Request por contraseña débil.
        ![alt text](image-3.png)
*   Postman: Login exitoso devolviendo Token JWT.
        ![alt text](image-4.png)
*   JMeter: Prueba de Concurrencia (Summary Report y Results Tree comprobando 20 hilos simultáneos y bloqueos correctos).
        ![alt text](image-5.png)
        ![alt text](image-6.png)

---

# Módulo 3: Integración de Pagos de Servicios (GestoPago sendTx.do)

## 1. Descripción de la Solución Transaccional
Este módulo orquesta el ciclo de vida completo del pago de servicios y recargas electrónicas mediante la pasarela externa **GestoPago** (`POST /sistema/service/sendTx.do`).
Asegura la protección del saldo del cliente, previene duplicados e inconsistencias por caídas de red, y garantiza la trazabilidad bancaria de punta a punta.

## 2. Flujo de Operación y Arquitectura
1. **Autenticación y Autorización del Cliente:** La ruta `/api/v1/servicios/**` requiere autenticación JWT. Se valida que el cliente titular de la cuenta esté activo y que el usuario autenticado en `SecurityContextHolder` tenga autorización para operar la cuenta bancaria origen.
2. **Validación de Catálogo y Parámetros:** Se verifica que el producto exista, esté disponible, y que su categoría coincida con el `idServicio`. Si el producto tiene precio fijo, se valida estrictamente contra el monto enviado.
3. **Idempotencia y Prevención de Doble Clic:**
   - Se valida la clave única de idempotencia `referenciaCliente` (o UUID asignado).
   - Se comprueba una ventana temporal de 60 segundos en base de datos para bloquear ráfagas accidentales (doble clic) sobre el mismo servicio.
4. **Control de Concurrencia y Débito Preventivo (Hold-and-Settle):**
   - Se aplica `LockModeType.PESSIMISTIC_WRITE` (`SELECT FOR UPDATE`) sobre la cuenta.
   - Se verifica saldo suficiente y se realiza el débito preventivo registrando la transacción en estado `PENDIENTE`.
5. **Comunicación Externa con GestoPago:**
   - Invocación con `GestoPagoTxClient` mediante Bearer Token inyectado dinámicamente.
   - Si la respuesta es exitosa (`codigo: 0` o `status: SUCCESS`), se asienta el estado `EXITOSA` y se almacena el folio del proveedor (`201 Created`).
   - Si el proveedor rechaza la operación, se marca como `FALLIDA` y se **reversa el saldo** íntegro a la cuenta (`422 Unprocessable Entity`).
   - Si ocurre `GatewayTimeout` o `RetryableException`, se marca como `TIMEOUT` y **NO se reversa el saldo** para evitar pérdidas financieras (`202 Accepted`), enviándola a revisión/conciliación.
6. **Módulo de Consulta y Conciliación:**
   - `GET /api/v1/servicios/transacciones/{referencia}`: Consulta el estado de transacciones en curso o en `TIMEOUT`.
   - `POST /api/v1/servicios/transacciones/{referencia}/conciliar`: Permite conciliar operaciones indeterminadas y aplicar reembolsos cuando proceda.

## 3. Endpoints REST
* `POST /api/v1/servicios/pagar` - Procesa el pago debitando de la cuenta del cliente e interactuando con GestoPago.
* `GET /api/v1/servicios/transacciones/{referencia}` - Consulta el estado actual de una transacción.
* `POST /api/v1/servicios/transacciones/{referencia}/conciliar` - Concilia una transacción en estado TIMEOUT o PENDIENTE.

## 4. Análisis de Riesgos y Escenarios de Fallo
1. **Timeout con el Proveedor Externo:** Mitigado manteniendo el saldo en retención preventiva (`TIMEOUT`) y derivándolo a conciliación; nunca se asume fallo inmediato.
2. **Doble Clic en Frontend:** Mitigado por filtro de ventana temporal (60 segundos) y llaves de idempotencia.
3. **Concurrencia de Múltiples Solicitudes Simultáneas:** Mitigado por bloqueo pesimista en base de datos (`PESSIMISTIC_WRITE`).
4. **Manipulación de Montos:** Mitigado cotejando el importe enviado contra el precio oficial del catálogo en base de datos.
5. **Suplantación de Identidad:** Mitigado verificando la relación entre el JWT del usuario en sesión y la titularidad de la cuenta.

## 5. Pruebas Realizadas 

### 5.1 Catálogo de Servicios y Productos en Base de Datos (PostgreSQL)
El catálogo de productos se encuentra sincronizado físicamente en la base de datos PostgreSQL, garantizando la persistencia y permitiendo la validación cruzada de IDs, categorías y montos permitidos.

![alt text](image-11.png)

---

### 5.2 Petición de Pago de Servicio (¡Recórcholis! $640.00)
Operación ejecutada con autenticación Bearer JWT del cliente titular:

```bash
curl -X 'POST' \
  'http://localhost:8080/api/v1/servicios/pagar' \
  -H 'accept: application/json' \
  -H 'Authorization: Bearer <TOKEN_JWT_DEL_CLIENTE>' \
  -H 'Content-Type: application/json' \
  -d '{
  "numeroCuenta": "58758505556076",
  "idServicio": "¡Recorcholis!", 
  "idProducto": "36cc2e07-74ed-420e-842e-7a7651721127",
  "referenciaServicio": "1234567890",
  "monto": 640.00,
  "referenciaCliente": "RECORCHOLIS-001"
}'
```

---

### 5.3 Respuesta de la Pasarela GestoPago y Manejo Resiliente (HTTP 422)
GestoPago recibió la solicitud y retornó el XML de respuesta con el estado del carrier:
```xml
<?xml version='1.0' encoding='UTF-8'?>
<AUTORIZACION>
  <NUM_AUTORIZACION>-1</NUM_AUTORIZACION>
  <CODIGO_MENSAJE>03</CODIGO_MENSAJE>
  <MENSAJE>Por el momento el carrier no responde, favor de intentar mas tarde.</MENSAJE>
</AUTORIZACION>
```

El backend capturó y parseó la respuesta del proveedor, traduciéndola en la respuesta HTTP correspondiente y **reversando automáticamente el saldo debitado de vuelta a la cuenta del cliente**:

```json
{
  "folio": "RECORCHOLIS-001",
  "estatus": "FALLIDA",
  "mensaje": "Por el momento el carrier no responde, favor de intentar mas tarde.",
  "idServicio": "¡Recorcholis!",
  "idProducto": "36cc2e07-74ed-420e-842e-7a7651721127",
  "monto": 640,
  "saldoActualizado": 1050,
  "fechaOperacion": "2026-10-29T11:36:47.0167627",
  "folioProveedor": null
}
```
![alt text](image-12.png)

---

### 5.4 Registro y Trazabilidad en Base de Datos (transacciones_servicio)
Cada operación queda registrada en la tabla `transacciones_servicio` con su estado final (`FALLIDA`), mensaje original del switch y auditoría para fines de conciliación contable.

![alt text](image-13.png)

---

### 5.5 Endpoint de Conciliación de Transacciones
Para operaciones que queden en estado `TIMEOUT` o `PENDIENTE`, se cuenta con el endpoint de conciliación que permite asentar el folio definitivo del proveedor o reembolsar el saldo congelado:
* `POST /api/v1/servicios/transacciones/{referencia}/conciliar`

### 5.6 Modo de simulación local
El perfil `simulacion` queda activo por defecto para evitar llamadas accidentales a GestoPago. Para ejecutarlo explícitamente:

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=simulacion"
```

Este perfil desactiva las tareas programadas y las rutas que llaman al proveedor real. No requiere Redis. Las operaciones usan tablas `simulacion_*`; **no leen ni modifican `cuentas.saldo`**.

Después de iniciar sesión en `POST /auth/login`, envía el JWT como Bearer. `GET /auth/me` devuelve el rol y permisos de la sesión actual para que la app decida qué opciones mostrar. El flujo disponible es:

1. `GET /api/simulacion/productos` muestra dos productos ficticios con descripción, categoría, tipo de destino e importes permitidos. `GET /api/simulacion/productos/{idProducto}` consulta el detalle de uno.
2. `GET /api/simulacion/cuentas` muestra las cuentas propias y su terminación.
3. El cliente consulta su saldo ficticio y realiza pagos; no tiene una operación para fondear su cuenta.
4. `POST /api/simulacion/pagos` crea una reserva. Requiere el encabezado `Idempotency-Key` y un cuerpo como:

```json
{
  "cuentaId": 1,
  "idServicio": "9900",
  "idProducto": "990001",
  "destino": "SIM0000001",
  "monto": 100.00,
  "escenario": "TIMEOUT_APLICADO"
}
```

5. `POST /api/simulacion/pagos/{id}/procesar` resuelve `EXITO` y `RECHAZO`; los escenarios `TIMEOUT_APLICADO` y `TIMEOUT_NO_APLICADO` dejan el saldo reservado.
6. `POST /api/simulacion/pagos/{id}/conciliar` consulta únicamente el libro ficticio y captura o libera la reserva sin reenviar el pago.
7. `GET /api/simulacion/pagos/{id}/ticket` devuelve el comprobante simulado después de que el pago llega a `CAPTURADO` o `FALLIDO`; cada usuario solo puede consultar sus propios comprobantes.
8. `GET /api/simulacion/historial` devuelve hasta 100 compras exitosas (`CAPTURADO`), con fecha, importe, identificador y nombre del producto; un ejecutivo con `permiso_historial_ajeno` puede consultar las compras exitosas generales.

Un ejecutivo puede conciliar operaciones simuladas inciertas de cualquier cliente; el flujo de conciliación consulta el libro ficticio y no vuelve a enviar operaciones al proveedor.

Para fondear una cuenta, un ejecutivo con `permiso_fondeo_demo` consulta `GET /api/simulacion/ejecutivo/clientes` y después `GET /api/simulacion/ejecutivo/clientes/{clienteId}/cuentas`. Las respuestas muestran el nombre del cliente y la terminación de cada cuenta; el identificador se usa en `POST /api/simulacion/ejecutivo/cuentas/{cuentaId}/fondear`. Ambas consultas excluyen clientes o cuentas inactivos.

La recarga `78`/`219` requiere un teléfono de 10 dígitos y monto fijo de `$40.00`. El servicio de prueba acepta referencias `SIM` de siete dígitos, excepto `SIM0000000`. Los estados simulados no acreditan una respuesta ni un pago real de GestoPago.

El cliente no puede fondear su propio saldo. No se publica el endpoint de autofondeo. Solo un ejecutivo con `permiso_fondeo_demo` puede registrar abonos ficticios; cada operación queda auditada y solo afecta las tablas `simulacion_*`.

Para arrancar la administración de roles, ejecuta `scripts/asignar-ejecutivo.sql` desde DBeaver después de aplicar Flyway hasta V13 y proporciona el correo de una cuenta activa existente. El primer ejecutivo recibe las capacidades administrativas iniciales; los siguientes cambios se registran en `auditoria_eventos` y `usuario_cambios_rol`.

---
**Conclusión:** La solución implementada es una API REST escalable, fuertemente tipada y con una arquitectura segura que cumple íntegramente con los criterios funcionales solicitados en el proyecto integrador.
