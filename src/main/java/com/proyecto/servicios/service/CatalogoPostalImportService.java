package com.proyecto.servicios.service;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
@RequiredArgsConstructor
public class CatalogoPostalImportService {
    private static final Charset SEPOMEX_CHARSET = Charset.forName("windows-1252");
    private final JdbcTemplate jdbc;
    private final ResourceLoader resourceLoader;

    @Transactional
    public void cargarSiHaceFalta(String ubicacion) {
        Integer existentes = jdbc.queryForObject("SELECT COUNT(*) FROM cat_postal_version", Integer.class);
        if (existentes != null && existentes > 0) return;
        Resource resource = resourceLoader.getResource(ubicacion);
        if (!resource.exists()) throw new IllegalStateException("No se encontró el catálogo postal: " + ubicacion);
        try {
            String sha256 = sha256(resource);
            List<Estado> estados = new ArrayList<>();
            Map<Short, Estado> estadoPorId = new LinkedHashMap<>();
            Map<Integer, Municipio> municipioPorId = new LinkedHashMap<>();
            List<Asentamiento> asentamientos = new ArrayList<>(160_000);
            try (InputStream raw = resource.getInputStream(); ZipInputStream zip = new ZipInputStream(raw, SEPOMEX_CHARSET)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null && !entry.getName().equalsIgnoreCase("CPdescarga.txt")) {
                    zip.closeEntry();
                }
                if (entry == null) throw new IllegalStateException("El ZIP no contiene CPdescarga.txt");
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(zip, SEPOMEX_CHARSET))) {
                    reader.readLine();
                    reader.readLine();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String[] f = line.split("\\|", -1);
                        if (f.length < 15 || f[0].length() != 5) continue;
                        short stateId = Short.parseShort(f[7]);
                        int municipalityCode = Integer.parseInt(f[11]);
                        int settlementCode = Integer.parseInt(f[12]);
                        int municipalityId = stateId * 1000 + municipalityCode;
                        int settlementId = stateId * 10_000_000 + municipalityCode * 1000 + settlementCode;
                        Estado state = new Estado(stateId, f[4].trim());
                        if (!estadoPorId.containsKey(stateId)) {
                            estadoPorId.put(stateId, state);
                            estados.add(state);
                        }
                        municipioPorId.putIfAbsent(municipalityId,
                                new Municipio(municipalityId, stateId, f[3].trim()));
                        asentamientos.add(new Asentamiento(settlementId, municipalityId,
                                f[0], f[1].trim(), f[2].trim()));
                    }
                }
            }
            if (asentamientos.isEmpty()) throw new IllegalStateException("El catálogo postal no contiene registros válidos");
            jdbc.batchUpdate("INSERT INTO cat_estados(id, descripcion) VALUES (?, ?) ON CONFLICT (id) DO NOTHING",
                    estados, 500, (ps, e) -> { ps.setShort(1, e.id); ps.setString(2, e.descripcion); });
            jdbc.batchUpdate("INSERT INTO cat_municipios(id, estado_id, descripcion) VALUES (?, ?, ?) ON CONFLICT (id) DO NOTHING",
                    new ArrayList<>(municipioPorId.values()), 1000,
                    (ps, m) -> { ps.setInt(1, m.id); ps.setShort(2, m.estadoId); ps.setString(3, m.descripcion); });
            jdbc.batchUpdate("INSERT INTO cat_asentamientos(id, municipio_id, codigo_postal, descripcion, tipo) " +
                            "VALUES (?, ?, ?, ?, ?) ON CONFLICT (id) DO NOTHING", asentamientos, 1000,
                    (ps, a) -> { ps.setInt(1, a.id); ps.setInt(2, a.municipioId); ps.setString(3, a.codigoPostal);
                        ps.setString(4, a.descripcion); ps.setString(5, a.tipo); });
            jdbc.update("INSERT INTO cat_postal_version(id, sha256, asentamientos) VALUES (1, ?, ?)",
                    sha256, asentamientos.size());
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo importar el catálogo SEPOMEX", ex);
        }
    }

    private String sha256(Resource resource) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = resource.getInputStream()) {
            byte[] block = new byte[8192];
            int count;
            while ((count = in.read(block)) > 0) digest.update(block, 0, count);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private record Estado(short id, String descripcion) {}
    private record Municipio(int id, short estadoId, String descripcion) {}
    private record Asentamiento(int id, int municipioId, String codigoPostal, String descripcion, String tipo) {}
}
