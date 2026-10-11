package br.edu.ucsal.as.scea.shared.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;

/**
 * The filter chain in front of every request (RNF007, RNF010, RNF011, D09).
 *
 * <p>Stateless: no HTTP session; who is calling comes from the Bearer token on each request,
 * validated by the {@code JwtDecoder} of the Identity and Access module. CSRF is off because the
 * token travels in the {@code Authorization} header, which the browser never sends by itself.
 *
 * <p>Authorization in two layers (IDA-03):
 * <ol>
 *   <li>here: every route requires a valid token, except the login, the password definition by
 *       the e-mail link, the error page and, in development, the Swagger. A request without token
 *       is refused with 401;</li>
 *   <li>on the controllers: {@code @PreAuthorize} with {@link AccessProfiles} says which profile
 *       may call each route. A valid token with another profile is refused with 403.</li>
 * </ol>
 *
 * <p>CORS accepts only the origin of the front-end ({@code SCEA_FRONT_ORIGIN}); the browser refuses
 * any other one. Refusals made here answer with the same {@code ApiError} as the controllers.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    public static final String LOGIN_PATH = "/auth/login";

    /** Definition of the password through the e-mail link (IDA-07, D25): whoever has the link has no login yet. */
    public static final String PASSWORD_PATH = "/auth/password";

    /** "Forgot my password" (IDA-09, RF050): asked by someone who cannot log in. */
    public static final String FORGOT_PASSWORD_PATH = "/auth/password/forgot";

    private static final RequestMatcher LOGIN = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, LOGIN_PATH);
    private static final RequestMatcher PASSWORD = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, PASSWORD_PATH);

    private static final RequestMatcher FORGOT_PASSWORD = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, FORGOT_PASSWORD_PATH);

    /** Swagger (GES-06): open in development; the {@code prod} profile turns it off (404). */
    private static final String[] SWAGGER = {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"};

    @Bean
    public ApiErrorSecurityHandler apiErrorSecurityHandler(JsonMapper jsonMapper) {
        return new ApiErrorSecurityHandler(jsonMapper);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ApiErrorSecurityHandler errors) {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(LOGIN, PASSWORD, FORGOT_PASSWORD).permitAll()
                        .requestMatchers(SWAGGER).permitAll()
                        // Error dispatches of the servlet container carry the original status.
                        .requestMatchers("/error").permitAll()
                        // Everything else needs a valid token; the profile is checked on the controller.
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenResolver(ignoringPublicRoutes())
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors));
        return http.build();
    }

    /**
     * CORS restricted to the front-end (RNF011). The token goes in the {@code Authorization} header,
     * not in cookies, so credentials stay off. A request from another origin is refused by the
     * browser: the preflight gets 403 and no {@code Access-Control-Allow-Origin}.
     *
     * @param allowedOrigins {@code scea.cors.allowed-origins}, from {@code SCEA_FRONT_ORIGIN}
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${scea.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(allowedOrigins.stream().map(String::strip).filter(origin -> !origin.isEmpty()).toList());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
        cors.setExposedHeaders(List.of(HttpHeaders.WWW_AUTHENTICATE));
        cors.setAllowCredentials(false);
        cors.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }

    /**
     * The open routes do not read the {@code Authorization} header: otherwise an expired token still
     * stored by the front would make the filter refuse the very request that renews it.
     */
    private static BearerTokenResolver ignoringPublicRoutes() {
        DefaultBearerTokenResolver resolver = new DefaultBearerTokenResolver();
        return request -> LOGIN.matches(request) || PASSWORD.matches(request) || FORGOT_PASSWORD.matches(request) ? null : resolver.resolve(request);
    }
}
