package com.proyecto.servicios.service.simulacion;

import com.proyecto.servicios.dto.SimulacionDtos.*;
import com.proyecto.servicios.exception.AccesoDenegadoException;
import com.proyecto.servicios.exception.CuentaNoEncontradaException;
import com.proyecto.servicios.exception.SaldoInsuficienteException;
import com.proyecto.servicios.exception.TransaccionDuplicadaException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@Profile("simulacion")
@RequiredArgsConstructor
public class PagoSimuladoService {
    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9_-]{8,128}");

    private final JdbcTemplate jdbc;

    public List<ProductoSimulado> productos() {
        return jdbc.query("""
                SELECT id_servicio, id_producto, nombre, descripcion, categoria, destino,
                       monto_minimo, monto_maximo, monto_fijo, disponible
                  FROM simulacion_productos
                 WHERE disponible = TRUE
                 ORDER BY categoria, nombre, id_producto
                """, (rs, row) -> new ProductoSimulado(
                rs.getString("id_servicio"),
                rs.getString("id_producto"),
                rs.getString("nombre"),
                rs.getString("descripcion"),
                rs.getString("categoria"),
                rs.getString("destino"),
                rs.getBigDecimal("monto_minimo"),
                rs.getBigDecimal("monto_maximo"),
                rs.getBigDecimal("monto_fijo"),
                rs.getBoolean("disponible")));
    }

    @Transactional(readOnly = true)
    public ProductoSimulado producto(String idProducto) {
        return productos().stream()
                .filter(producto -> producto.idProducto().equals(idProducto))
                .findFirst()
                .orElseThrow(() -> new CuentaNoEncontradaException("No se encontró el producto del catálogo simulado."));
    }

    @Transactional(readOnly = true)
    public List<ClienteDestinoFondeo> clientesParaFondeo(String correo) {
        ejecutivoIdConPermiso(correo);
        return jdbc.query("""
                SELECT cl.id AS cliente_id,
                       CONCAT_WS(' ', NULLIF(TRIM(cl.nombre), ''), NULLIF(TRIM(cl.segundo_nombre), ''),
                                 NULLIF(TRIM(cl.apellido_paterno), ''), NULLIF(TRIM(cl.apellido_materno), '')) AS nombre
                  FROM clientes cl
                 WHERE cl.activo = TRUE
                   AND EXISTS (
                       SELECT 1
                         FROM cuentas c
                         JOIN usuarios u ON u.cliente_id = cl.id
                        WHERE c.cliente_id = cl.id AND c.activo = TRUE AND u.estatus = 'ACTIVO'
                   )
                 ORDER BY cl.apellido_paterno, cl.apellido_materno, cl.nombre, cl.id
                """, (rs, row) -> new ClienteDestinoFondeo(
                rs.getLong("cliente_id"), rs.getString("nombre")));
    }

    @Transactional(readOnly = true)
    public List<CuentaDestinoFondeo> cuentasParaFondeo(String correo, long clienteId) {
        ejecutivoIdConPermiso(correo);
        return jdbc.query("""
                SELECT c.id, RIGHT(c.numero_cuenta, 4) AS terminacion, c.moneda, c.tipo_cuenta
                  FROM cuentas c
                  JOIN clientes cl ON cl.id = c.cliente_id
                  JOIN usuarios u ON u.cliente_id = cl.id
                 WHERE c.cliente_id = ? AND c.activo = TRUE AND cl.activo = TRUE AND u.estatus = 'ACTIVO'
                 ORDER BY c.id
                """, (rs, row) -> new CuentaDestinoFondeo(
                rs.getLong("id"), rs.getString("terminacion"), rs.getString("moneda"), rs.getString("tipo_cuenta")),
                clienteId);
    }

    @Transactional(readOnly = true)
    public List<CuentaSimulada> cuentas(String correo) {
        long clienteId = clienteId(correo);
        return jdbc.query("""
                SELECT id, RIGHT(numero_cuenta, 4) AS terminacion, moneda
                  FROM cuentas
                 WHERE cliente_id = ? AND activo = TRUE
                 ORDER BY id
                """, (rs, row) -> new CuentaSimulada(
                rs.getLong("id"), rs.getString("terminacion"), rs.getString("moneda")), clienteId);
    }

    @Transactional
    public SaldoSimulado saldo(String correo, long cuentaId) {
        Account account = requireAccount(correo, cuentaId, false);
        ensureBalance(cuentaId);
        return balance(account);
    }

    @Transactional
    public SaldoSimulado fondearComoEjecutivo(String correo, long cuentaId, FondeoRequest request) {
        Long actorId = ejecutivoIdConPermiso(correo);
        List<Account> rows = jdbc.query("""
                SELECT RIGHT(c.numero_cuenta, 4) AS terminacion, c.moneda, c.cliente_id
                  FROM cuentas c
                  JOIN clientes cl ON cl.id = c.cliente_id
                  JOIN usuarios u ON u.cliente_id = cl.id
                 WHERE c.id = ? AND c.activo = TRUE AND cl.activo = TRUE AND u.estatus = 'ACTIVO'
                 FOR UPDATE OF c
                """, (rs, row) -> new Account(cuentaId, rs.getString("terminacion"),
                rs.getString("moneda"), rs.getLong("cliente_id")), cuentaId);
        if (rows.isEmpty()) {
            throw new CuentaNoEncontradaException("No se encontró una cuenta activa.");
        }
        Account account = rows.get(0);
        ensureBalance(cuentaId);
        jdbc.update("UPDATE simulacion_saldos SET contabilizado = contabilizado + ? WHERE cuenta_id = ?",
                request.monto(), cuentaId);
        jdbc.update("INSERT INTO simulacion_movimientos(cuenta_id, tipo, monto) VALUES (?, 'FONDEO', ?)",
                cuentaId, request.monto());
        jdbc.update("""
                INSERT INTO auditoria_eventos(actor_usuario_id, accion, objetivo_tipo, objetivo_id, resultado, folio)
                VALUES (?, 'FONDEO_DEMO', 'CLIENTE', ?, 'OK', ?)
                """, actorId, account.clienteId(), UUID.randomUUID());
        return balance(account);
    }

    @Transactional
    public PagoSimulado crear(String correo, String idempotencia, CrearPagoRequest request) {
        validarClave(idempotencia);
        ProductoSimulado producto = producto(request.idServicio(), request.idProducto());
        validarDestinoYMonto(producto, request);

        long clienteId = clienteId(correo);
        lockCliente(clienteId);
        Account account = requireAccount(correo, request.cuentaId(), true);
        ensureBalance(request.cuentaId());

        String huella = huella(request);
        PagoSimulado anterior = buscarPorClave(clienteId, idempotencia);
        if (anterior != null) {
            String huellaAnterior = jdbc.queryForObject(
                    "SELECT huella FROM simulacion_pagos WHERE cliente_id = ? AND idempotencia = ?",
                    String.class, clienteId, idempotencia);
            if (!huella.equals(huellaAnterior)) {
                throw new TransaccionDuplicadaException("La clave de idempotencia ya se usó con otros datos.");
            }
            return anterior;
        }

        Balance before = balanceForUpdate(request.cuentaId());
        if (before.disponible().compareTo(request.monto()) < 0) {
            throw new SaldoInsuficienteException("Saldo ficticio insuficiente.");
        }

        UUID id = UUID.randomUUID();
        String estado = "RESERVADO";
        jdbc.update("""
                INSERT INTO simulacion_pagos
                    (id, cliente_id, cuenta_id, idempotencia, huella, id_servicio, id_producto,
                     destino_ultimos4, monto, escenario, estado)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, clienteId, request.cuentaId(), idempotencia, huella,
                request.idServicio(), request.idProducto(), ultimosCuatro(request.destino()),
                request.monto(), request.escenario().name(), estado);
        jdbc.update("INSERT INTO simulacion_outbox(pago_id) VALUES (?)", id);
        jdbc.update("UPDATE simulacion_saldos SET reservado = reservado + ? WHERE cuenta_id = ?",
                request.monto(), request.cuentaId());
        jdbc.update("INSERT INTO simulacion_movimientos(cuenta_id, pago_id, tipo, monto) VALUES (?, ?, 'RESERVA', ?)",
                request.cuentaId(), id, request.monto());
        registrarEvento(id, estado);
        return buscarPago(id, clienteId);
    }

    @Transactional
    public PagoSimulado procesar(String correo, UUID id) {
        long clienteId = clienteId(correo);
        PagoInterno pago = pagoForUpdate(id, clienteId);
        if (!"RESERVADO".equals(pago.estado())) {
            return buscarPago(id, clienteId);
        }

        jdbc.update("INSERT INTO simulacion_proveedor(pago_id, aplicado, monto) VALUES (?, ?, ?)",
                id, pago.escenario().equals("EXITO") || pago.escenario().equals("TIMEOUT_APLICADO"), pago.monto());
        jdbc.update("UPDATE simulacion_outbox SET estado = 'DONE' WHERE pago_id = ? AND estado = 'PENDING'", id);

        String estado;
        if (pago.escenario().equals("EXITO")) {
            capturar(pago);
            estado = "CAPTURADO";
        } else if (pago.escenario().equals("RECHAZO")) {
            liberar(pago);
            estado = "FALLIDO";
        } else {
            // Los timeouts mantienen la reserva hasta la conciliación ficticia.
            estado = "UNKNOWN";
        }
        actualizarEstado(id, estado);
        return buscarPago(id, clienteId);
    }

    @Transactional
    public PagoSimulado consultar(String correo, UUID id) {
        return buscarPago(id, clienteId(correo));
    }

    @Transactional(readOnly = true)
    public List<PagoSimulado> historial(String correo, boolean historialAjeno) {
        if (historialAjeno) {
            return jdbc.query("""
                    SELECT p.id, p.estado, p.id_servicio, p.id_producto,
                           COALESCE(sp.nombre, 'Producto simulado') AS nombre_producto,
                           COALESCE(sp.descripcion, '') AS leyenda_producto, t.referencia_interna_upc,
                           p.destino_ultimos4,
                           p.monto, s.contabilizado - s.reservado AS disponible, p.creado_en
                      FROM simulacion_pagos p
                      JOIN simulacion_saldos s ON s.cuenta_id = p.cuenta_id
                      LEFT JOIN simulacion_productos sp ON sp.id_producto = p.id_producto
                      LEFT JOIN simulacion_tickets t ON t.pago_id = p.id
                     WHERE p.estado = 'CAPTURADO'
                     ORDER BY p.creado_en DESC
                     LIMIT 100
                    """, PAGO_ROW_MAPPER);
        }
        long clienteId = clienteId(correo);
        return jdbc.query("""
                SELECT p.id, p.estado, p.id_servicio, p.id_producto,
                       COALESCE(sp.nombre, 'Producto simulado') AS nombre_producto,
                       COALESCE(sp.descripcion, '') AS leyenda_producto, t.referencia_interna_upc,
                       p.destino_ultimos4,
                       p.monto, s.contabilizado - s.reservado AS disponible, p.creado_en
                  FROM simulacion_pagos p
                  JOIN simulacion_saldos s ON s.cuenta_id = p.cuenta_id
                  LEFT JOIN simulacion_productos sp ON sp.id_producto = p.id_producto
                  LEFT JOIN simulacion_tickets t ON t.pago_id = p.id
                 WHERE p.cliente_id = ? AND p.estado = 'CAPTURADO'
                 ORDER BY p.creado_en DESC
                 LIMIT 100
                """, PAGO_ROW_MAPPER, clienteId);
    }

    @Transactional
    public PagoSimulado conciliar(String correo, UUID id) {
        long clienteId = clienteId(correo);
        PagoInterno pago = pagoForUpdate(id, clienteId);
        return conciliarReservado(pago, clienteId);
    }

    @Transactional
    public PagoSimulado conciliarComoEjecutivo(UUID id) {
        PagoInterno pago = pagoForUpdate(id);
        return conciliarReservado(pago, clienteIdDePago(id));
    }

    private PagoSimulado conciliarReservado(PagoInterno pago, long clienteId) {
        if (!"UNKNOWN".equals(pago.estado())) {
            return buscarPago(pago.id(), clienteId);
        }

        Boolean aplicado = jdbc.queryForObject(
                "SELECT aplicado FROM simulacion_proveedor WHERE pago_id = ?", Boolean.class, pago.id());
        if (Boolean.TRUE.equals(aplicado)) {
            capturar(pago);
            actualizarEstado(pago.id(), "CAPTURADO");
        } else {
            liberar(pago);
            actualizarEstado(pago.id(), "FALLIDO");
        }
        return buscarPago(pago.id(), clienteId);
    }

    @Transactional(readOnly = true)
    public TicketSimulado ticket(String correo, UUID pagoId) {
        long clienteId = clienteId(correo);
        List<TicketSimulado> tickets = jdbc.query("""
                SELECT t.folio, t.pago_id, t.resultado, p.id_servicio, p.id_producto,
                       COALESCE(sp.nombre, 'Producto simulado') AS nombre_producto,
                       COALESCE(sp.descripcion, '') AS leyenda_producto, t.referencia_interna_upc,
                       p.destino_ultimos4, p.monto, t.creado_en
                  FROM simulacion_tickets t
                  JOIN simulacion_pagos p ON p.id = t.pago_id
                  LEFT JOIN simulacion_productos sp ON sp.id_producto = p.id_producto
                 WHERE t.pago_id = ? AND t.cliente_id = ?
                """, (rs, row) -> new TicketSimulado(
                rs.getObject("folio", UUID.class),
                rs.getObject("pago_id", UUID.class),
                rs.getString("resultado"),
                rs.getString("id_servicio"),
                rs.getString("id_producto"),
                rs.getString("nombre_producto"),
                rs.getString("leyenda_producto"),
                rs.getString("referencia_interna_upc"),
                "****" + rs.getString("destino_ultimos4"),
                rs.getBigDecimal("monto"),
                rs.getTimestamp("creado_en").toLocalDateTime(),
                true), pagoId, clienteId);
        if (tickets.isEmpty()) {
            throw new CuentaNoEncontradaException("Aún no existe un comprobante para este pago simulado.");
        }
        return tickets.get(0);
    }

    private Account requireAccount(String correo, long cuentaId, boolean lock) {
        long clienteId = clienteId(correo);
        String sql = """
                SELECT RIGHT(c.numero_cuenta, 4) AS terminacion, c.moneda
                  FROM cuentas c
                  JOIN clientes cl ON cl.id = c.cliente_id
                  JOIN usuarios u ON u.cliente_id = cl.id
                 WHERE c.id = ? AND c.cliente_id = ? AND c.activo = TRUE
                   AND cl.activo = TRUE AND u.estatus = 'ACTIVO'
                """ + (lock ? " FOR UPDATE OF c" : "");
        List<Account> rows = jdbc.query(sql,
                (rs, row) -> new Account(cuentaId, rs.getString("terminacion"), rs.getString("moneda")),
                cuentaId, clienteId);
        if (rows.isEmpty()) {
            throw new CuentaNoEncontradaException("No se encontró una cuenta activa del usuario.");
        }
        return rows.get(0);
    }

    private long clienteId(String correo) {
        List<Long> ids = jdbc.query("""
                SELECT c.id
                  FROM clientes c JOIN usuarios u ON u.cliente_id = c.id
                 WHERE LOWER(u.correo) = LOWER(?) AND u.estatus = 'ACTIVO' AND c.activo = TRUE
                """, (rs, row) -> rs.getLong(1), correo);
        if (ids.isEmpty()) {
            throw new AccesoDenegadoException("La cuenta de usuario no está activa.");
        }
        return ids.get(0);
    }

    private void ensureBalance(long cuentaId) {
        jdbc.update("INSERT INTO simulacion_saldos(cuenta_id) VALUES (?) ON CONFLICT (cuenta_id) DO NOTHING",
                cuentaId);
    }

    private void lockCliente(long clienteId) {
        jdbc.queryForObject("SELECT id FROM clientes WHERE id = ? FOR UPDATE", Long.class, clienteId);
    }

    private SaldoSimulado balance(Account account) {
        Balance b = jdbc.queryForObject("""
                SELECT contabilizado, reservado, contabilizado - reservado AS disponible
                  FROM simulacion_saldos WHERE cuenta_id = ?
                """, (rs, row) -> new Balance(
                rs.getBigDecimal("contabilizado"), rs.getBigDecimal("reservado"), rs.getBigDecimal("disponible")),
                account.id());
        return new SaldoSimulado(account.id(), account.terminacion(), account.moneda(),
                b.contabilizado(), b.reservado(), b.disponible(), true);
    }

    private Balance balanceForUpdate(long cuentaId) {
        return jdbc.queryForObject("""
                SELECT contabilizado, reservado, contabilizado - reservado AS disponible
                  FROM simulacion_saldos WHERE cuenta_id = ? FOR UPDATE
                """, (rs, row) -> new Balance(
                rs.getBigDecimal("contabilizado"), rs.getBigDecimal("reservado"), rs.getBigDecimal("disponible")),
                cuentaId);
    }

    private PagoSimulado buscarPorClave(long clienteId, String key) {
        List<UUID> ids = jdbc.query("SELECT id FROM simulacion_pagos WHERE cliente_id = ? AND idempotencia = ?",
                (rs, row) -> rs.getObject(1, UUID.class), clienteId, key);
        return ids.isEmpty() ? null : buscarPago(ids.get(0), clienteId);
    }

    private PagoSimulado buscarPago(UUID id, long clienteId) {
        List<PagoSimulado> rows = jdbc.query("""
                SELECT p.id, p.estado, p.id_servicio, p.id_producto,
                       COALESCE(sp.nombre, 'Producto simulado') AS nombre_producto,
                       COALESCE(sp.descripcion, '') AS leyenda_producto, t.referencia_interna_upc,
                       p.destino_ultimos4,
                       p.monto, s.contabilizado - s.reservado AS disponible, p.creado_en
                  FROM simulacion_pagos p
                  JOIN simulacion_saldos s ON s.cuenta_id = p.cuenta_id
                  LEFT JOIN simulacion_productos sp ON sp.id_producto = p.id_producto
                  LEFT JOIN simulacion_tickets t ON t.pago_id = p.id
                 WHERE p.id = ? AND p.cliente_id = ?
                """, PAGO_ROW_MAPPER, id, clienteId);
        if (rows.isEmpty()) {
            throw new CuentaNoEncontradaException("No se encontró el pago simulado.");
        }
        return rows.get(0);
    }

    private PagoInterno pagoForUpdate(UUID id, long clienteId) {
        List<PagoInterno> rows = jdbc.query("""
                SELECT id, cuenta_id, monto, escenario, estado
                  FROM simulacion_pagos WHERE id = ? AND cliente_id = ? FOR UPDATE
                """, (rs, row) -> new PagoInterno(rs.getObject("id", UUID.class), rs.getLong("cuenta_id"),
                rs.getBigDecimal("monto"), rs.getString("escenario"), rs.getString("estado")), id, clienteId);
        if (rows.isEmpty()) {
            throw new CuentaNoEncontradaException("No se encontró el pago simulado.");
        }
        return rows.get(0);
    }

    private PagoInterno pagoForUpdate(UUID id) {
        List<PagoInterno> rows = jdbc.query("""
                SELECT id, cuenta_id, monto, escenario, estado
                  FROM simulacion_pagos WHERE id = ? FOR UPDATE
                """, (rs, row) -> new PagoInterno(rs.getObject("id", UUID.class), rs.getLong("cuenta_id"),
                rs.getBigDecimal("monto"), rs.getString("escenario"), rs.getString("estado")), id);
        if (rows.isEmpty()) {
            throw new CuentaNoEncontradaException("No se encontró el pago simulado.");
        }
        return rows.get(0);
    }

    private long clienteIdDePago(UUID pagoId) {
        List<Long> ids = jdbc.query("SELECT cliente_id FROM simulacion_pagos WHERE id = ?",
                (rs, row) -> rs.getLong(1), pagoId);
        if (ids.isEmpty()) {
            throw new CuentaNoEncontradaException("No se encontró el pago simulado.");
        }
        return ids.get(0);
    }

    private void capturar(PagoInterno pago) {
        jdbc.update("UPDATE simulacion_saldos SET contabilizado = contabilizado - ?, reservado = reservado - ? WHERE cuenta_id = ?",
                pago.monto(), pago.monto(), pago.cuentaId());
        jdbc.update("INSERT INTO simulacion_movimientos(cuenta_id, pago_id, tipo, monto) VALUES (?, ?, 'CAPTURA', ?)",
                pago.cuentaId(), pago.id(), pago.monto());
    }

    private void liberar(PagoInterno pago) {
        jdbc.update("UPDATE simulacion_saldos SET reservado = reservado - ? WHERE cuenta_id = ?",
                pago.monto(), pago.cuentaId());
        jdbc.update("INSERT INTO simulacion_movimientos(cuenta_id, pago_id, tipo, monto) VALUES (?, ?, 'LIBERACION', ?)",
                pago.cuentaId(), pago.id(), pago.monto());
    }

    private void actualizarEstado(UUID id, String estado) {
        jdbc.update("UPDATE simulacion_pagos SET estado = ?, actualizado_en = CURRENT_TIMESTAMP WHERE id = ?",
                estado, id);
        registrarEvento(id, estado);
        if ("CAPTURADO".equals(estado) || "FALLIDO".equals(estado)) {
            jdbc.update("""
                    INSERT INTO simulacion_tickets(pago_id, cliente_id, folio, resultado)
                    SELECT id, cliente_id, ?, ? FROM simulacion_pagos WHERE id = ?
                    ON CONFLICT (pago_id) DO NOTHING
                    """, UUID.randomUUID(), estado, id);
        }
    }

    private void registrarEvento(UUID id, String estado) {
        jdbc.update("INSERT INTO simulacion_eventos(pago_id, estado) VALUES (?, ?)", id, estado);
    }

    private ProductoSimulado producto(String servicio, String producto) {
        return productos().stream()
                .filter(p -> p.idServicio().equals(servicio) && p.idProducto().equals(producto))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("El producto no está habilitado en el catálogo simulado."));
    }

    private Long ejecutivoIdConPermiso(String correo) {
        Long actorId = jdbc.query("""
                SELECT id FROM usuarios
                 WHERE LOWER(correo) = LOWER(?) AND rol = 'EJECUTIVO'
                   AND permiso_fondeo_demo = TRUE AND estatus = 'ACTIVO'
                """, rs -> rs.next() ? rs.getLong(1) : null, correo);
        if (actorId == null) {
            throw new AccesoDenegadoException("No tiene permiso para gestionar fondeos de demostración.");
        }
        return actorId;
    }

    private void validarDestinoYMonto(ProductoSimulado producto, CrearPagoRequest request) {
        if (request.monto().compareTo(producto.montoMinimo()) < 0
                || request.monto().compareTo(producto.montoMaximo()) > 0) {
            throw new IllegalArgumentException("El monto está fuera del rango del producto simulado.");
        }
        String destino = request.destino().trim();
        if (producto.destino().equals("TELEFONO")) {
            if (!destino.matches("[0-9]{10}")) {
                throw new IllegalArgumentException("La recarga simulada requiere un teléfono de 10 dígitos.");
            }
        } else if (!destino.matches("SIM[0-9]{7}") || destino.equals("SIM0000000")) {
            throw new IllegalArgumentException("Usa una referencia simulada válida, por ejemplo SIM0000001.");
        }
    }

    private void validarClave(String key) {
        if (key == null || !IDEMPOTENCY_KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Idempotency-Key debe tener 8 a 128 caracteres alfanuméricos, guion o guion bajo.");
        }
    }

    private String huella(CrearPagoRequest request) {
        String input = String.join("|", request.cuentaId().toString(), request.idServicio(), request.idProducto(),
                request.destino().trim(), request.monto().stripTrailingZeros().toPlainString(), request.escenario().name());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo preparar la clave de idempotencia.");
        }
    }

    private String ultimosCuatro(String destino) {
        String normalizado = destino.trim();
        return normalizado.substring(Math.max(0, normalizado.length() - 4));
    }

    private record Account(long id, String terminacion, String moneda, long clienteId) {
        private Account(long id, String terminacion, String moneda) {
            this(id, terminacion, moneda, 0L);
        }
    }
    private record Balance(BigDecimal contabilizado, BigDecimal reservado, BigDecimal disponible) {}
    private record PagoInterno(UUID id, long cuentaId, BigDecimal monto, String escenario, String estado) {}

    private final RowMapper<PagoSimulado> PAGO_ROW_MAPPER = (rs, row) -> new PagoSimulado(
            rs.getObject("id", UUID.class),
            rs.getString("estado"),
            rs.getString("id_servicio"),
            rs.getString("id_producto"),
            rs.getString("nombre_producto"),
            rs.getString("leyenda_producto"),
            rs.getString("referencia_interna_upc"),
            "****" + rs.getString("destino_ultimos4"),
            rs.getBigDecimal("monto"),
            rs.getBigDecimal("disponible"),
            rs.getTimestamp("creado_en").toLocalDateTime(),
            true,
            mensaje(rs.getString("estado")));

    private static String mensaje(String estado) {
        return switch (estado) {
            case "CAPTURADO" -> "Pago ficticio aprobado. No se contactó a GestoPago.";
            case "FALLIDO" -> "Pago ficticio rechazado; la reserva fue liberada.";
            case "UNKNOWN" -> "Resultado simulado incierto; los fondos siguen reservados hasta conciliar.";
            default -> "Fondos ficticios reservados; procesa el escenario para obtener el resultado.";
        };
    }
}
