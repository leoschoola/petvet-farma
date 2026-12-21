package br.com.petvetfarma.api.config;

import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.JwtAuthenticationFilter;
import br.com.petvetfarma.api.security.JwtService;
import br.com.petvetfarma.api.security.RespostaNaoAutenticado;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Regras de acesso por rota. Aqui fica só "precisa estar logado ou não". Qual PERFIL pode
 * chamar cada rota fica no {@code @PreAuthorize} do controller, perto do código que protege.
 *
 * <p>Princípio: tudo é fechado por padrão ({@code anyRequest().authenticated()}) e cada rota
 * pública é liberada de forma explícita. Esquecer de liberar dá um 401 fácil de ver;
 * esquecer de proteger seria um vazamento silencioso.</p>
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   RespostaNaoAutenticado respostaNaoAutenticado,
                                                   JwtService jwtService,
                                                   UsuarioRepository usuarioRepository) throws Exception {
        return http
                // API REST sem sessão de navegador: o token vai no cabeçalho, então não há CSRF a proteger.
                .csrf(AbstractHttpConfigurer::disable)
                // O front roda em outro domínio (Vercel / localhost:5173): usa o corsConfigurationSource abaixo.
                .cors(Customizer.withDefaults())
                // Cada requisição se autentica sozinha; nada fica guardado em sessão no servidor.
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/loja", "/racas", "/categorias", "/entrega/cep/{cep}").permitAll()
                        // Vitrine: produtos, foto e preço são públicos. "/produtos/codigo/**" não entra aqui
                        // (cada padrão pega um nível só) e continua exigindo login.
                        .requestMatchers(HttpMethod.GET, "/produtos", "/produtos/{id}", "/produtos/{id}/imagem",
                                "/produtos/{id}/preco").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/login", "/auth/cadastro").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                                "/actuator/health", "/error").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(erros -> erros.authenticationEntryPoint(respostaNaoAutenticado))
                // O filtro JWT roda antes do filtro de login por formulário do Spring.
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, usuarioRepository),
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /** BCrypt: lento de propósito e com "sal" aleatório, então duas senhas iguais geram hashes diferentes. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.origens}") String origens) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(origens.split(","))
                .map(String::trim)
                .filter(origem -> !origem.isEmpty())
                .toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
