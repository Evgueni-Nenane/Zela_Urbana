package mz.co.zelaurbana.config.security;

import java.util.List;
import java.util.Locale;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import mz.co.zelaurbana.entity.Role;

/**
 * Converte a role persistida no banco para o formato de authorities do
 * Spring Security (prefixo {@code ROLE_}).
 */
public final class RoleAuthorities {

    private RoleAuthorities() {
    }

    public static List<GrantedAuthority> from(Role role) {
        if (role == null || role.getName() == null || role.getName().isBlank()) {
            return List.of();
        }
        return List.of(new SimpleGrantedAuthority(toAuthority(role.getName())));
    }

    public static String toAuthority(String roleName) {
        String authority = roleName.trim().toUpperCase(Locale.ROOT);
        return authority.startsWith("ROLE_") ? authority : "ROLE_" + authority;
    }
}
