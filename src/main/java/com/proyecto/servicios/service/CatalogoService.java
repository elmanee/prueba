package com.proyecto.servicios.service;

import com.proyecto.servicios.dto.AsentamientoDTO;
import com.proyecto.servicios.dto.OpcionCatalogoDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CatalogoService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<OpcionCatalogoDTO> sexos() { return opciones("cat_sexos"); }
    @Transactional(readOnly = true)
    public List<OpcionCatalogoDTO> nacionalidades() { return opciones("cat_nacionalidades"); }
    @Transactional(readOnly = true)
    public List<OpcionCatalogoDTO> paises() { return opciones("cat_paises"); }
    @Transactional(readOnly = true)
    public List<OpcionCatalogoDTO> estadosCiviles() { return opciones("cat_estados_civiles"); }
    @Transactional(readOnly = true)
    public List<OpcionCatalogoDTO> ocupaciones() { return opciones("cat_ocupaciones"); }

    public String sexo(Short id) { return descripcion("cat_sexos", id); }
    public String nacionalidad(Short id) { return descripcion("cat_nacionalidades", id); }
    public String estadoCivil(Short id) { return descripcion("cat_estados_civiles", id); }

    @Transactional(readOnly = true)
    public String ocupacion(String value) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La ocupación es obligatoria.");
        }
        try {
            return jdbc.queryForObject(
                    "SELECT descripcion FROM cat_ocupaciones WHERE LOWER(TRIM(descripcion)) = LOWER(TRIM(?)) AND activo = TRUE",
                    String.class, value);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Selecciona una ocupación disponible en el catálogo.");
        }
    }

    @Transactional(readOnly = true)
    public AsentamientoDTO asentamiento(Integer id, String codigoPostal) {
        if (id == null || codigoPostal == null || !codigoPostal.matches("[0-9]{5}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Asentamiento y código postal son obligatorios.");
        }
        try {
            return jdbc.queryForObject("""
                    SELECT a.id, a.codigo_postal, a.descripcion AS colonia, a.tipo,
                           m.id AS municipio_id, m.descripcion AS municipio,
                           e.id AS estado_id, e.descripcion AS estado
                      FROM cat_asentamientos a
                      JOIN cat_municipios m ON m.id = a.municipio_id
                      JOIN cat_estados e ON e.id = m.estado_id
                     WHERE a.id = ? AND a.codigo_postal = ?
                    """, (rs, row) -> new AsentamientoDTO(rs.getInt("id"), rs.getString("codigo_postal").trim(),
                    rs.getString("colonia"), rs.getString("tipo"), rs.getInt("municipio_id"),
                    rs.getString("municipio"), rs.getShort("estado_id"), rs.getString("estado")), id, codigoPostal);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El asentamiento no corresponde al código postal indicado.");
        }
    }

    public String pais(Short id) { return descripcion("cat_paises", id); }

    @Transactional(readOnly = true)
    public List<AsentamientoDTO> asentamientosPorCodigoPostal(String codigoPostal) {
        if (codigoPostal == null || !codigoPostal.matches("[0-9]{5}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código postal debe contener cinco dígitos.");
        }
        return jdbc.query("""
                SELECT a.id, a.codigo_postal, a.descripcion AS colonia, a.tipo,
                       m.id AS municipio_id, m.descripcion AS municipio,
                       e.id AS estado_id, e.descripcion AS estado
                  FROM cat_asentamientos a
                  JOIN cat_municipios m ON m.id = a.municipio_id
                  JOIN cat_estados e ON e.id = m.estado_id
                 WHERE a.codigo_postal = ?
                 ORDER BY a.descripcion
                """, (rs, row) -> new AsentamientoDTO(rs.getInt("id"), rs.getString("codigo_postal").trim(),
                rs.getString("colonia"), rs.getString("tipo"), rs.getInt("municipio_id"),
                rs.getString("municipio"), rs.getShort("estado_id"), rs.getString("estado")), codigoPostal);
    }

    private List<OpcionCatalogoDTO> opciones(String tabla) {
        return jdbc.query("SELECT id, descripcion FROM " + tabla + " WHERE activo = TRUE ORDER BY descripcion",
                (rs, row) -> new OpcionCatalogoDTO(rs.getShort("id"), rs.getString("descripcion")));
    }

    private String descripcion(String tabla, Short id) {
        if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La opción de catálogo es obligatoria.");
        try {
            return jdbc.queryForObject("SELECT descripcion FROM " + tabla + " WHERE id = ? AND activo = TRUE",
                    String.class, id);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La opción seleccionada no existe o está inactiva.");
        }
    }
}
