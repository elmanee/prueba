package com.proyecto.servicios.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.ArrayList;
import java.util.List;

public final class UsuarioPrincipal implements UserDetails {
    private final String correo;
    private final String passwordHash;
    private final String rol;
    private final long versionToken;
    private final Long usuarioId;
    private final boolean permisoEdicionClientes;
    private final boolean permisoHistorialAjeno;
    private final boolean permisoConsultaClientes;
    private final boolean permisoRestablecimiento;
    private final boolean permisoGestionRoles;
    private final boolean permisoFondeoDemo;

    public UsuarioPrincipal(String correo, String passwordHash, String rol, long versionToken, Long usuarioId,
                            boolean permisoEdicionClientes, boolean permisoHistorialAjeno,
                            boolean permisoConsultaClientes, boolean permisoRestablecimiento,
                            boolean permisoGestionRoles, boolean permisoFondeoDemo) {
        this.correo = correo;
        this.passwordHash = passwordHash;
        this.rol = rol;
        this.versionToken = versionToken;
        this.usuarioId = usuarioId;
        this.permisoEdicionClientes = permisoEdicionClientes;
        this.permisoHistorialAjeno = permisoHistorialAjeno;
        this.permisoConsultaClientes = permisoConsultaClientes;
        this.permisoRestablecimiento = permisoRestablecimiento;
        this.permisoGestionRoles = permisoGestionRoles;
        this.permisoFondeoDemo = permisoFondeoDemo;
    }

    public long getVersionToken() {
        return versionToken;
    }

    public Long getUsuarioId() { return usuarioId; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + rol));
        if (permisoEdicionClientes) authorities.add(new SimpleGrantedAuthority("PERM_EDICION_CLIENTES"));
        if (permisoHistorialAjeno) authorities.add(new SimpleGrantedAuthority("PERM_HISTORIAL_AJENO"));
        if (permisoConsultaClientes) authorities.add(new SimpleGrantedAuthority("PERM_CONSULTA_CLIENTES"));
        if (permisoRestablecimiento) authorities.add(new SimpleGrantedAuthority("PERM_RESTABLECIMIENTO"));
        if (permisoGestionRoles) authorities.add(new SimpleGrantedAuthority("PERM_GESTION_ROLES"));
        if (permisoFondeoDemo) authorities.add(new SimpleGrantedAuthority("PERM_FONDEO_DEMO"));
        return List.copyOf(authorities);
    }

    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return correo; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }
}
