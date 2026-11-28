package mx.uv.fiee.uventa.config;

import mx.uv.fiee.uventa.repository.UsuarioRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    private final MicrosoftLoginSuccessHandler microsoftLoginSuccessHandler;
    private final UsuarioRepository usuarios;

    public SecurityConfig(MicrosoftLoginSuccessHandler microsoftLoginSuccessHandler, UsuarioRepository usuarios) {
        this.microsoftLoginSuccessHandler = microsoftLoginSuccessHandler;
        this.usuarios = usuarios;
    }

    /** Cuenta deshabilitada: distingue la desactivada por su dueño de la que falta verificar. */
    private String destinoDeshabilitada(String correo) {
        boolean inactiva = correo != null && usuarios.findByCorreoInstitucionalIgnoreCase(correo.trim())
                .map(u -> !u.isActivo())
                .orElse(false);
        return inactiva ? "/login?inactiva" : "/login?pendiente";
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/", "/login", "/registro", "/verificar", "/reenviar", "/error", "/oauth2/**", "/login/oauth2/**",
                                 "/css/**", "/js/**", "/img/**","/intro/**", "/favicon.ico").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .formLogin(f -> f
                .loginPage("/login")
                .usernameParameter("correo")
                .passwordParameter("password")
                .defaultSuccessUrl("/catalogo", true)
                .failureHandler((req, res, ex) ->
                    res.sendRedirect(ex instanceof DisabledException
                            ? destinoDeshabilitada(req.getParameter("correo")) : "/login?error"))
                .permitAll())
            .oauth2Login(o -> o
                .loginPage("/login")
                .successHandler(microsoftLoginSuccessHandler)
                .failureUrl("/login?oauth2error"))
            .logout(l -> l.logoutSuccessUrl("/login?logout").permitAll());
        return http.build();
    }
}