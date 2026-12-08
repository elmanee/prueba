package com.proyecto.servicios.service;

import com.proyecto.servicios.dto.RestablecimientoCompletarDTO;
import com.proyecto.servicios.entity.Usuario;
import com.proyecto.servicios.exception.UsuarioNoEncontradoException;
import com.proyecto.servicios.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RestablecimientoPasswordService {
    private static final int SOLICITUDES_MAX = 3;
    private static final int TOKEN_INTENTOS_MAX = 5;
    private static final int TOKEN_MINUTOS = 30;
    private final JdbcTemplate jdbc;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final SecureRandom random = new SecureRandom();

    @Value("${app.otp.from:}")
    private String remitente;

    public void solicitarPublico(String correo, String origen) {
        validarCorreoConfigurado();
        String normalizado = correo.trim().toLowerCase(Locale.ROOT);
        String correoHash = sha256(normalizado);
        String origenHash = sha256(origen == null ? "desconocido" : origen);
        jdbc.update("DELETE FROM restablecimiento_solicitudes WHERE creado_en < CURRENT_TIMESTAMP - INTERVAL '5 minutes'");
        Integer recientes = jdbc.queryForObject("SELECT COUNT(*) FROM restablecimiento_solicitudes " +
                "WHERE correo_hash = ? AND origen_hash = ? AND creado_en >= CURRENT_TIMESTAMP - INTERVAL '5 minutes'",
                Integer.class, correoHash, origenHash);
        if (recientes != null && recientes >= SOLICITUDES_MAX) return;
        jdbc.update("INSERT INTO restablecimiento_solicitudes(correo_hash, origen_hash) VALUES (?, ?)", correoHash, origenHash);
        usuarioActivo(normalizado).ifPresent(u -> crearYEnviar(u, null));
    }

    @Transactional
    public void iniciarPorEjecutivo(Long usuarioId, String actorCorreo) {
        Usuario actor = usuarios.findByCorreoIgnoreCase(actorCorreo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No autorizado."));
        if (!"EJECUTIVO".equals(actor.getRol()) || !Boolean.TRUE.equals(actor.getPermisoRestablecimiento())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tiene permiso de restablecimiento.");
        }
        Usuario usuario = usuarios.findById(usuarioId)
                .filter(u -> "ACTIVO".equalsIgnoreCase(u.getEstatus()))
                .orElseThrow(() -> new UsuarioNoEncontradoException("Usuario activo no encontrado."));
        crearYEnviar(usuario, actor.getId());
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void completar(RestablecimientoCompletarDTO request) {
        validarPassword(request.passwordNueva());
        String[] partes = request.token().split("\\.", 2);
        if (partes.length != 2) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token de restablecimiento inválido o vencido.");
        UUID tokenId;
        try { tokenId = UUID.fromString(partes[0]); }
        catch (IllegalArgumentException ex) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token de restablecimiento inválido o vencido."); }
        String tokenHash = sha256(partes[1]);
        ResetRow reset;
        try {
            reset = jdbc.queryForObject("SELECT id, usuario_id, token_hash, expira_en, intentos, usado " +
                            "FROM restablecimientos_password WHERE id = ? FOR UPDATE",
                    (rs, row) -> new ResetRow(rs.getObject("id", UUID.class), rs.getLong("usuario_id"),
                            rs.getString("token_hash"), rs.getTimestamp("expira_en").toInstant(),
                            rs.getInt("intentos"), rs.getBoolean("usado")), tokenId);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token de restablecimiento inválido o vencido.");
        }
        if (reset.usado || reset.expira.isBefore(Instant.now()) || reset.intentos >= TOKEN_INTENTOS_MAX) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token de restablecimiento inválido o vencido.");
        }
        if (!MessageDigest.isEqual(reset.hash.getBytes(StandardCharsets.UTF_8),
                tokenHash.getBytes(StandardCharsets.UTF_8))) {
            int intentos = reset.intentos + 1;
            jdbc.update("UPDATE restablecimientos_password SET intentos = ?, usado = ? WHERE id = ?",
                    intentos, intentos >= TOKEN_INTENTOS_MAX, reset.id);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token de restablecimiento inválido o vencido.");
        }
        Usuario usuario = usuarios.findById(reset.usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token de restablecimiento inválido o vencido."));
        usuario.setPasswordHash(passwordEncoder.encode(request.passwordNueva()));
        usuario.setVersionToken(usuario.getVersionToken() + 1);
        usuarios.save(usuario);
        jdbc.update("UPDATE restablecimientos_password SET usado = TRUE WHERE id = ?", reset.id);
        jdbc.update("DELETE FROM usuario_sesiones_activas WHERE usuario_id = ?", reset.usuarioId);
        jdbc.update("UPDATE usuario_desafios_otp SET verificado = TRUE WHERE usuario_id = ?", reset.usuarioId);
        auditoria(reset.usuarioId, "RESTABLECIMIENTO_PASSWORD_COMPLETADO", reset.usuarioId);
    }

    private java.util.Optional<Usuario> usuarioActivo(String correoNormalizado) {
        return usuarios.findByCorreoIgnoreCase(correoNormalizado)
                .filter(u -> "ACTIVO".equalsIgnoreCase(u.getEstatus()));
    }

    private void crearYEnviar(Usuario usuario, Long actorId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        UUID id = UUID.randomUUID();
        String secreto = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String token = id + "." + secreto;
        String hash = sha256(secreto);
        Instant expira = Instant.now().plusSeconds(TOKEN_MINUTOS * 60L);
        jdbc.update("INSERT INTO restablecimientos_password(id, usuario_id, token_hash, expira_en) VALUES (?, ?, ?, ?)",
                id, usuario.getId(), hash, Timestamp.from(expira));
        if (actorId != null) auditoria(actorId, "RESTABLECIMIENTO_PASSWORD_INICIADO", usuario.getId());
        if (remitente == null || remitente.isBlank()) return;
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(remitente);
            mail.setTo(usuario.getCorreo());
            mail.setSubject("Restablecer contraseña");
            mail.setText("Usa este código de un solo uso para cambiar tu contraseña: " + token +
                    "\nVence en 30 minutos. Si no solicitaste el cambio, ignora este mensaje.");
            mailSender.send(mail);
        } catch (RuntimeException ignored) {
            // No se revela si el correo existe ni se registra el token en logs.
            jdbc.update("DELETE FROM restablecimientos_password WHERE id = ?", id);
        }
    }

    private void validarCorreoConfigurado() {
        if (remitente == null || remitente.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El servicio de correo no está disponible para restablecer la contraseña.");
        }
    }

    private void validarPassword(String password) {
        byte[] bytes = password.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 72 || password.length() < 8 || password.chars().anyMatch(Character::isWhitespace)
                || password.chars().noneMatch(Character::isUpperCase)
                || password.chars().noneMatch(Character::isLowerCase)
                || password.chars().noneMatch(Character::isDigit)
                || password.chars().noneMatch(c -> !Character.isLetterOrDigit(c))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La contraseña debe tener al menos 8 caracteres, mayúscula, minúscula, número y símbolo, sin espacios y hasta 72 bytes UTF-8.");
        }
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no está disponible", ex);
        }
    }

    private void auditoria(Long actorId, String accion, Long objetivoId) {
        jdbc.update("INSERT INTO auditoria_eventos(actor_usuario_id, accion, objetivo_tipo, objetivo_id, resultado, folio) " +
                        "VALUES (?, ?, 'USUARIO', ?, 'OK', ?)", actorId, accion, objetivoId, UUID.randomUUID());
    }

    private record ResetRow(UUID id, long usuarioId, String hash, Instant expira, int intentos, boolean usado) {}
}
