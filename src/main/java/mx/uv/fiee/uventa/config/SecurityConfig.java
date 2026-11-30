package mx.uv.fiee.uventa.config;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import mx.uv.fiee.uventa.model.Usuario;
import mx.uv.fiee.uventa.repository.UsuarioRepository;
import mx.uv.fiee.uventa.validation.CorreoUv;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    private final MicrosoftLoginSuccessHandler microsoftLoginSuccessHandler;
    private final UsuarioRepository usuarios;

    public SecurityConfig(MicrosoftLoginSuccessHandler microsoftLoginSuccessHandler, UsuarioRepository usuarios) {
        this.microsoftLoginSuccessHandler = microsoftLoginSuccessHandler;
        this.usuarios = usuarios;
    }

    @Bean
    GrantedAuthoritiesMapper userAuthoritiesMapper(
            @Value("${uventa.admin.correos:}") String correosAdministrador) {
        Set<String> administradores = Arrays.stream(correosAdministrador.split(","))
                .map(String::trim)
                .map(correo -> correo.toLowerCase(Locale.ROOT))
                .filter(correo -> !correo.isBlank())
                .collect(java.util.stream.Collectors.toSet());

        return authorities -> {
            Set<GrantedAuthority> mapped = new HashSet<>(authorities);
            for (GrantedAuthority authority : authorities) {
                if (!(authority instanceof OidcUserAuthority oidcAuthority)) continue;

                String correo = claim(oidcAuthority.getAttributes(), "email");
                if (correo == null) {
                    correo = claim(oidcAuthority.getAttributes(), "preferred_username");
                }
                if (correo == null) continue;

                String correoNormalizado = correo.toLowerCase(Locale.ROOT);
                if (CorreoUv.analizar(correoNormalizado).isEmpty()) continue;

                if (administradores.contains(correoNormalizado)) {
                    mapped.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
                    continue;
                }
                usuarios.findByCorreoInstitucionalIgnoreCase(correoNormalizado)
                        .map(Usuario::getRol)
                        .map(rol -> new SimpleGrantedAuthority("ROLE_" + rol.name()))
                        .ifPresentOrElse(mapped::add,
                                () -> mapped.add(new SimpleGrantedAuthority("ROLE_USUARIO")));
            }
            return mapped;
        };
    }

    @Bean
    OAuth2UserService<OidcUserRequest, OidcUser> microsoftOidcUserService() {
        OidcUserService delegate = new OidcUserService();
        return request -> {
            OidcUser user = delegate.loadUser(request);
            String nameAttribute = claim(user.getClaims(), "email") != null ? "email"
                    : claim(user.getClaims(), "preferred_username") != null ? "preferred_username" : "sub";
            if (user.getUserInfo() == null) {
                return new DefaultOidcUser(user.getAuthorities(), user.getIdToken(), nameAttribute);
            }
            return new DefaultOidcUser(
                    user.getAuthorities(), user.getIdToken(), user.getUserInfo(), nameAttribute);
        };
    }

    private static String claim(Map<String, Object> claims, String name) {
        Object value = claims.get(name);
        return value instanceof String text && !text.isBlank() ? text.trim() : null;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, GrantedAuthoritiesMapper userAuthoritiesMapper,
                                    OAuth2UserService<OidcUserRequest, OidcUser> microsoftOidcUserService)
            throws Exception {
        http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/", "/login", "/error", "/anunciate", "/oauth2/**", "/login/oauth2/**",
                                 "/css/**", "/js/**", "/img/**", "/intro/**", "/favicon.ico").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .oauth2Login(o -> o
                .loginPage("/login")
                .userInfoEndpoint(userInfo -> userInfo
                        .oidcUserService(microsoftOidcUserService)
                        .userAuthoritiesMapper(userAuthoritiesMapper))
                .successHandler(microsoftLoginSuccessHandler)
                .failureUrl("/login?oauth2error"))
            .logout(l -> l.logoutSuccessUrl("/login?logout").permitAll());
        return http.build();
    }
}
