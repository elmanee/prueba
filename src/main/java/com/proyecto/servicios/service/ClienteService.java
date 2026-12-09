package com.proyecto.servicios.service;

import com.proyecto.servicios.dto.ClienteRegistroDTO;
import com.proyecto.servicios.dto.ClienteResponseDTO;
import com.proyecto.servicios.dto.ClienteSearchRequestDTO;
import com.proyecto.servicios.dto.ClienteUpdateDTO;
import com.proyecto.servicios.dto.CuentaResponseDTO;
import com.proyecto.servicios.dto.DomicilioResponseDTO;
import com.proyecto.servicios.entity.Cliente;
import com.proyecto.servicios.entity.Cuenta;
import com.proyecto.servicios.entity.Domicilio;
import com.proyecto.servicios.entity.Usuario;
import com.proyecto.servicios.exception.*;
import com.proyecto.servicios.repository.ClienteRepository;
import com.proyecto.servicios.repository.ClienteSpecification;
import com.proyecto.servicios.repository.CuentaRepository;
import com.proyecto.servicios.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.List;
import java.util.stream.Collectors;
import java.security.SecureRandom;

/**
 * Servicio de negocio para la administración de clientes.
 * Devuelve siempre DTOs de respuesta, nunca entidades JPA directamente.
 */
@Service
@RequiredArgsConstructor
public class ClienteService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final CuentaRepository cuentaRepository;
    private final PasswordEncoder passwordEncoder;
    private final CatalogoService catalogos;
    private final JdbcTemplate jdbc;

    // -------------------------------------------------------------------------
    // Registro
    // -------------------------------------------------------------------------

    @Transactional
    public ClienteResponseDTO registrarCliente(ClienteRegistroDTO dto) {
        if (Period.between(dto.getFechaNacimiento(), LocalDate.now()).getYears() < 18) {
            throw new IllegalArgumentException("El cliente debe ser mayor de 18 años.");
        }

        if (clienteRepository.existsByCurp(dto.getCurp())) {
            throw new CurpDuplicadaException("El CURP ya existe: " + dto.getCurp());
        }
        if (clienteRepository.existsByRfc(dto.getRfc())) {
            throw new RfcDuplicadaException("El RFC ya existe: " + dto.getRfc());
        }
        if (usuarioRepository.existsByCorreo(dto.getCorreo())) {
            throw new ClienteYaRegistradoException("El correo ya está registrado: " + dto.getCorreo());
        }

        Cliente nuevoCliente = Cliente.builder()
                .nombre(dto.getNombre())
                .segundoNombre(dto.getSegundoNombre())
                .apellidoPaterno(dto.getApellidoPaterno())
                .apellidoMaterno(dto.getApellidoMaterno())
                .curp(dto.getCurp())
                .rfc(dto.getRfc())
                .fechaNacimiento(dto.getFechaNacimiento())
                .entidadNacimiento(dto.getEntidadNacimiento())
                .sexo(catalogos.sexo(dto.getSexoId()))
                .sexoId(dto.getSexoId())
                .nacionalidad(catalogos.nacionalidad(dto.getNacionalidadId()))
                .nacionalidadId(dto.getNacionalidadId())
                .estadoCivil(catalogos.estadoCivil(dto.getEstadoCivilId()))
                .estadoCivilId(dto.getEstadoCivilId())
                .telefonoMovil(dto.getTelefonoMovil())
                .telefonoAlternativo(normalizarTelefonoAlternativo(dto.getTelefonoAlternativo()))
                .ocupacion(catalogos.ocupacion(dto.getOcupacion()))
                .empresa(dto.getEmpresa())
                .ingresoMensual(dto.getIngresoMensual())
                .activo(true)
                .build();

        ClienteRegistroDTO.DomicilioRegistroDTO domicilioDto = dto.getDomicilio();
        var asentamiento = catalogos.asentamiento(domicilioDto.getAsentamientoId(), domicilioDto.getCodigoPostal());
        String pais = catalogos.pais(domicilioDto.getPaisId());
        Domicilio domicilio = new Domicilio();
        domicilio.setCliente(nuevoCliente);
        domicilio.setCalle(domicilioDto.getCalle());
        domicilio.setNumeroExterior(domicilioDto.getNumeroExterior());
        domicilio.setNumeroInterior(domicilioDto.getNumeroInterior());
        domicilio.setColonia(asentamiento.colonia());
        domicilio.setCodigoPostal(asentamiento.codigoPostal());
        domicilio.setMunicipio(asentamiento.municipio());
        domicilio.setEstado(asentamiento.estado());
        domicilio.setPais(pais);
        domicilio.setAsentamientoId(asentamiento.id());
        domicilio.setPaisId(domicilioDto.getPaisId());
        nuevoCliente.setDomicilios(new java.util.ArrayList<>(List.of(domicilio)));

        nuevoCliente = clienteRepository.save(nuevoCliente);

        Usuario nuevoUsuario = Usuario.builder()
                .cliente(nuevoCliente)
                .correo(dto.getCorreo())
                .passwordHash(passwordEncoder.encode(dto.getRawPassword()))
                .estatus("ACTIVO")
                .build();
        usuarioRepository.save(nuevoUsuario);

        Cuenta nuevaCuenta = Cuenta.builder()
                .cliente(nuevoCliente)
                .numeroCuenta(generarNumeroCuenta())
                .moneda("MXN")
                .saldo(new BigDecimal("0.00"))
                .tipoCuenta("DEBITO")
                .build();
        cuentaRepository.save(nuevaCuenta);

        return toDTO(nuevoCliente, dto.getCorreo());
    }

    private String generarNumeroCuenta() {
        for (int intento = 0; intento < 10; intento++) {
            char[] digitos = new char[20];
            digitos[0] = (char) ('1' + RANDOM.nextInt(9));
            for (int i = 1; i < digitos.length; i++) digitos[i] = (char) ('0' + RANDOM.nextInt(10));
            String numero = new String(digitos);
            if (!cuentaRepository.existsByNumeroCuenta(numero)) return numero;
        }
        throw new IllegalStateException("No se pudo generar un número de cuenta único.");
    }

    // -------------------------------------------------------------------------
    // Búsqueda dinámica — UN ÚNICO endpoint para múltiples criterios
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ClienteResponseDTO> buscar(ClienteSearchRequestDTO req, Authentication authentication) {
        List<Cliente> resultados = clienteRepository.findAll(ClienteSpecification.fromSearchRequest(req));
        if (!esEjecutivo(authentication) || !tienePermiso(authentication, "PERM_CONSULTA_CLIENTES")) {
            resultados = resultados.stream()
                    .filter(cliente -> cliente.getUsuario() != null
                            && cliente.getUsuario().getCorreo().equalsIgnoreCase(authentication.getName()))
                    .toList();
        }
        return resultados
                .stream()
                .map(c -> toDTO(c, c.getUsuario() != null ? c.getUsuario().getCorreo() : null))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ClienteResponseDTO obtenerPropio(Authentication authentication) {
        Cliente cliente = clienteRepository.findByUsuarioCorreo(authentication.getName())
                .orElseThrow(() -> new ClienteNoEncontradoException("No se encontró el expediente del usuario."));
        return toDTO(cliente, authentication.getName());
    }

    @Transactional(readOnly = true)
    public List<CuentaResponseDTO> obtenerCuentasPropias(Authentication authentication) {
        Cliente cliente = clienteRepository.findByUsuarioCorreo(authentication.getName())
                .orElseThrow(() -> new ClienteNoEncontradoException("No se encontró el expediente del usuario."));
        return cliente.getCuentas().stream()
                .map(c -> new CuentaResponseDTO(c.getId(), c.getNumeroCuenta(), cliente.getId(), c.getSaldo(),
                        c.getMoneda(), c.getTipoCuenta(), Boolean.TRUE.equals(c.getActivo())))
                .toList();
    }

    // -------------------------------------------------------------------------
    // Baja lógica
    // -------------------------------------------------------------------------

    @Transactional
    public void darDeBaja(ClienteSearchRequestDTO req, Authentication authentication) {
        if (!esEjecutivo(authentication) || !tienePermiso(authentication, "PERM_EDICION_CLIENTES")) {
            throw new AccesoDenegadoException("No tiene permiso para dar de baja clientes.");
        }
        if (req.getId() == null) {
            throw new IllegalArgumentException("Se debe proporcionar el id del cliente para darlo de baja.");
        }
        Cliente cliente = clienteRepository.findById(req.getId())
                .orElseThrow(() -> new ClienteNoEncontradoException("Cliente no encontrado con id: " + req.getId()));
        cliente.setActivo(false);
        if (cliente.getUsuario() != null) {
            cliente.getUsuario().setEstatus("INACTIVO");
            cliente.getUsuario().setVersionToken(cliente.getUsuario().getVersionToken() + 1);
            jdbc.update("DELETE FROM usuario_sesiones_activas WHERE usuario_id = ?", cliente.getUsuario().getId());
            jdbc.update("UPDATE usuario_desafios_otp SET verificado = TRUE WHERE usuario_id = ?", cliente.getUsuario().getId());
        }
        if (cliente.getCuentas() != null) cliente.getCuentas().forEach(cuenta -> cuenta.setActivo(false));
        clienteRepository.save(cliente);
        auditoria(authentication, "DESACTIVAR_CLIENTE", cliente.getId());
    }

    @Transactional
    public void reactivar(ClienteSearchRequestDTO req, Authentication authentication) {
        if (!esEjecutivo(authentication) || !tienePermiso(authentication, "PERM_EDICION_CLIENTES")) {
            throw new AccesoDenegadoException("No tiene permiso para reactivar clientes.");
        }
        if (req.getId() == null) throw new IllegalArgumentException("Se requiere el id del cliente.");
        Cliente cliente = clienteRepository.findById(req.getId())
                .orElseThrow(() -> new ClienteNoEncontradoException("Cliente no encontrado."));
        cliente.setActivo(true);
        if (cliente.getUsuario() != null) {
            cliente.getUsuario().setEstatus("ACTIVO");
            cliente.getUsuario().setVersionToken(cliente.getUsuario().getVersionToken() + 1);
        }
        if (cliente.getCuentas() != null) cliente.getCuentas().forEach(cuenta -> cuenta.setActivo(true));
        clienteRepository.save(cliente);
        if (cliente.getUsuario() != null) {
            jdbc.update("DELETE FROM usuario_sesiones_activas WHERE usuario_id = ?", cliente.getUsuario().getId());
            jdbc.update("UPDATE usuario_desafios_otp SET verificado = TRUE WHERE usuario_id = ?", cliente.getUsuario().getId());
        }
        auditoria(authentication, "REACTIVAR_CLIENTE", cliente.getId());
    }

    // -------------------------------------------------------------------------
    // Actualización
    // -------------------------------------------------------------------------

    @Transactional
    public ClienteResponseDTO actualizarCliente(
            ClienteSearchRequestDTO busqueda, ClienteUpdateDTO dto, Long versionEsperada, Authentication authentication) {
        if (busqueda.getId() == null) {
            throw new IllegalArgumentException("Se debe proporcionar el id del cliente a actualizar.");
        }
        Cliente cliente = clienteRepository.findById(busqueda.getId())
                .orElseThrow(() -> new ClienteNoEncontradoException("Cliente no encontrado con id: " + busqueda.getId()));
        if (!versionEsperada.equals(cliente.getVersion())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT,
                    "CONFLICTO_VERSION: vuelve a consultar el expediente antes de actualizarlo.");
        }

        boolean esPropio = cliente.getUsuario() != null
                && cliente.getUsuario().getCorreo().equalsIgnoreCase(authentication.getName());
        if (!esPropio && (!esEjecutivo(authentication)
                || !tienePermiso(authentication, "PERM_EDICION_CLIENTES"))) {
            throw new ClienteNoEncontradoException("Cliente no encontrado con id: " + busqueda.getId());
        }

        if (dto.getNombre() != null) cliente.setNombre(dto.getNombre());
        if (dto.getSegundoNombre() != null) cliente.setSegundoNombre(dto.getSegundoNombre());
        if (dto.getApellidoPaterno() != null) cliente.setApellidoPaterno(dto.getApellidoPaterno());
        if (dto.getApellidoMaterno() != null) cliente.setApellidoMaterno(dto.getApellidoMaterno());
        if (dto.getSexo() != null) cliente.setSexo(dto.getSexo());
        if (dto.getNacionalidad() != null) cliente.setNacionalidad(dto.getNacionalidad());
        if (dto.getEstadoCivil() != null) cliente.setEstadoCivil(dto.getEstadoCivil());
        if (dto.getTelefonoMovil() != null) cliente.setTelefonoMovil(dto.getTelefonoMovil());
        if (dto.getTelefonoAlternativo() != null) {
            cliente.setTelefonoAlternativo(normalizarTelefonoAlternativo(dto.getTelefonoAlternativo()));
        }
        if (dto.getOcupacion() != null) cliente.setOcupacion(catalogos.ocupacion(dto.getOcupacion()));
        if (dto.getEmpresa() != null) cliente.setEmpresa(dto.getEmpresa());
        if (dto.getIngresoMensual() != null) cliente.setIngresoMensual(dto.getIngresoMensual());

        if (dto.getFechaNacimiento() != null) {
            if (Period.between(dto.getFechaNacimiento(), LocalDate.now()).getYears() < 18) {
                throw new IllegalArgumentException("El cliente debe ser mayor de 18 años.");
            }
            cliente.setFechaNacimiento(dto.getFechaNacimiento());
        }

        if (dto.getCorreo() != null && cliente.getUsuario() != null
                && !cliente.getUsuario().getCorreo().equals(dto.getCorreo())) {
            if (usuarioRepository.existsByCorreo(dto.getCorreo())) {
                throw new ClienteYaRegistradoException("El correo ya está registrado: " + dto.getCorreo());
            }
            cliente.getUsuario().setCorreo(dto.getCorreo());
        }

        if (hayCambioDomicilio(dto)) {
            Domicilio domicilio = cliente.getDomicilios() == null || cliente.getDomicilios().isEmpty()
                    ? null : cliente.getDomicilios().get(0);
            if (domicilio == null) {
                validarDomicilioCompleto(dto);
                domicilio = new Domicilio();
                domicilio.setCliente(cliente);
                if (cliente.getDomicilios() == null) cliente.setDomicilios(new java.util.ArrayList<>());
                cliente.getDomicilios().add(domicilio);
            }
            if (dto.getCalle() != null) domicilio.setCalle(dto.getCalle());
            if (dto.getNumeroExterior() != null) domicilio.setNumeroExterior(dto.getNumeroExterior());
            if (dto.getNumeroInterior() != null) domicilio.setNumeroInterior(dto.getNumeroInterior());
            if (dto.getColonia() != null) domicilio.setColonia(dto.getColonia());
            if (dto.getCodigoPostal() != null) domicilio.setCodigoPostal(dto.getCodigoPostal());
            if (dto.getMunicipio() != null) domicilio.setMunicipio(dto.getMunicipio());
            if (dto.getEstado() != null) domicilio.setEstado(dto.getEstado());
            if (dto.getPais() != null) domicilio.setPais(dto.getPais());
            if (dto.getAsentamientoId() != null || dto.getPaisId() != null) {
                if (dto.getAsentamientoId() == null || dto.getCodigoPostal() == null || dto.getPaisId() == null) {
                    throw new IllegalArgumentException("Para cambiar la ubicación se requieren asentamientoId, código postal y paisId.");
                }
                var asentamiento = catalogos.asentamiento(dto.getAsentamientoId(), dto.getCodigoPostal());
                domicilio.setAsentamientoId(asentamiento.id());
                domicilio.setCodigoPostal(asentamiento.codigoPostal());
                domicilio.setColonia(asentamiento.colonia());
                domicilio.setMunicipio(asentamiento.municipio());
                domicilio.setEstado(asentamiento.estado());
                domicilio.setPais(catalogos.pais(dto.getPaisId()));
                domicilio.setPaisId(dto.getPaisId());
            }
        }

        Cliente actualizado = clienteRepository.save(cliente);
        String correo = actualizado.getUsuario() != null ? actualizado.getUsuario().getCorreo() : null;
        if (!esPropio) auditoria(authentication, "EDITAR_CLIENTE", actualizado.getId());
        return toDTO(actualizado, correo);
    }

    private void auditoria(Authentication authentication, String accion, Long objetivoId) {
        usuarioRepository.findByCorreo(authentication.getName()).ifPresent(actor ->
                jdbc.update("INSERT INTO auditoria_eventos(actor_usuario_id, accion, objetivo_tipo, objetivo_id, resultado, folio) " +
                        "VALUES (?, ?, 'CLIENTE', ?, 'OK', ?)", actor.getId(), accion, objetivoId, java.util.UUID.randomUUID()));
    }

    // -------------------------------------------------------------------------
    // Mapeo entidad → DTO
    // -------------------------------------------------------------------------

    private ClienteResponseDTO toDTO(Cliente c, String correo) {
        return ClienteResponseDTO.builder()
                .id(c.getId())
                .version(c.getVersion())
                .nombre(c.getNombre())
                .segundoNombre(c.getSegundoNombre())
                .apellidoPaterno(c.getApellidoPaterno())
                .apellidoMaterno(c.getApellidoMaterno())
                .curp(c.getCurp())
                .rfc(c.getRfc())
                .fechaNacimiento(c.getFechaNacimiento())
                .entidadNacimiento(c.getEntidadNacimiento())
                .sexo(c.getSexo())
                .sexoId(c.getSexoId())
                .nacionalidad(c.getNacionalidad())
                .nacionalidadId(c.getNacionalidadId())
                .estadoCivil(c.getEstadoCivil())
                .estadoCivilId(c.getEstadoCivilId())
                .telefonoMovil(c.getTelefonoMovil())
                .telefonoAlternativo(c.getTelefonoAlternativo())
                .ocupacion(c.getOcupacion())
                .empresa(c.getEmpresa())
                .ingresoMensual(c.getIngresoMensual())
                .activo(c.getActivo())
                .creadoEn(c.getCreadoEn())
                .correo(correo)
                .domicilio(c.getDomicilios() == null || c.getDomicilios().isEmpty() ? null :
                        new DomicilioResponseDTO(c.getDomicilios().get(0).getId(),
                                c.getDomicilios().get(0).getCalle(), c.getDomicilios().get(0).getNumeroExterior(),
                                c.getDomicilios().get(0).getNumeroInterior(), c.getDomicilios().get(0).getColonia(),
                                c.getDomicilios().get(0).getCodigoPostal(), c.getDomicilios().get(0).getMunicipio(),
                                c.getDomicilios().get(0).getEstado(), c.getDomicilios().get(0).getPais(),
                                c.getDomicilios().get(0).getAsentamientoId(), c.getDomicilios().get(0).getPaisId()))
                .cuentas(c.getCuentas() == null ? List.of() : c.getCuentas().stream()
                        .map(a -> new CuentaResponseDTO(a.getId(), a.getNumeroCuenta(), c.getId(), a.getSaldo(),
                                a.getMoneda(), a.getTipoCuenta(), Boolean.TRUE.equals(a.getActivo())))
                        .toList())
                .build();
    }

    private boolean hayCambioDomicilio(ClienteUpdateDTO dto) {
        return dto.getCalle() != null || dto.getNumeroExterior() != null || dto.getNumeroInterior() != null
                || dto.getColonia() != null || dto.getCodigoPostal() != null || dto.getMunicipio() != null
                || dto.getEstado() != null || dto.getPais() != null || dto.getAsentamientoId() != null
                || dto.getPaisId() != null;
    }

    private void validarDomicilioCompleto(ClienteUpdateDTO dto) {
        if (dto.getCalle() == null || dto.getCalle().isBlank()
                || dto.getNumeroExterior() == null || dto.getNumeroExterior().isBlank()
                || dto.getCodigoPostal() == null || !dto.getCodigoPostal().matches("[0-9]{5}")
                || dto.getAsentamientoId() == null || dto.getPaisId() == null) {
            throw new IllegalArgumentException("Para agregar un domicilio se requieren calle, número exterior, código postal, asentamientoId y paisId.");
        }
    }

    private static String normalizarTelefonoAlternativo(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private boolean tienePermiso(Authentication authentication, String permiso) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> permiso.equals(authority.getAuthority()));
    }

    private boolean esEjecutivo(Authentication authentication) {
        return tienePermiso(authentication, "ROLE_EJECUTIVO");
    }
}
