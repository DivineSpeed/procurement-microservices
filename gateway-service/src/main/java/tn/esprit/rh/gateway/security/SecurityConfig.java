package tn.esprit.rh.gateway.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.security.web.server.savedrequest.NoOpServerRequestCache;

/**
 * #13: the Gateway is the security entry point of the application (brief: "API Gateway : gestionnaire central de
 * routage et sécurité"). It is an OAuth2 resource server: every /SpringMVC request carries an access token issued by
 * Keycloak (realm achat), checked here (signature with Keycloak's keys, issuer, audience achat-api, expiry: see
 * config-repo/gateway-service.yml), then the route's role rule below is applied.
 * <p>
 * Rules (realm roles from the token, {@link KeycloakRealmRoleConverter}):
 * <ul>
 *   <li>public: the Gateway's health (Docker health check, load balancers), info, prometheus (Prometheus' scrape) and
 *       the front's status chip {@code /SpringMVC/actuator/health/readiness};</li>
 *   <li>role admin: the other actuator endpoints of the Gateway ({@code /actuator/gateway/**} = the routes,
 *       {@code /actuator/refresh}), and every write of the API not listed for user;</li>
 *   <li>role user (or admin): every GET of the API, and creating a facture or a reglement (the daily work);</li>
 *   <li>anything else: authenticated (an unknown path then gets the Gateway's 404).</li>
 * </ul>
 * Stateless: no session, no CSRF token (no cookie is used: the token comes with each request), no login page, no
 * saved request. The token is passed on to the services unchanged (they trust the internal network: Phase 8
 * decision), and the services' own calls (Feign, the revalidation job) do not go through the Gateway.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

	public static final String ADMIN = "admin";
	public static final String USER = "user";

	@Bean
	SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http, ObjectMapper objectMapper) {
		ProblemJsonSecurityHandlers problems = new ProblemJsonSecurityHandlers(objectMapper);
		http
				.csrf(ServerHttpSecurity.CsrfSpec::disable)
				.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
				.formLogin(ServerHttpSecurity.FormLoginSpec::disable)
				.logout(ServerHttpSecurity.LogoutSpec::disable)
				.securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
				.requestCache(cache -> cache.requestCache(NoOpServerRequestCache.getInstance()))
				.authorizeExchange(exchanges -> exchanges
						.pathMatchers("/actuator/health", "/actuator/health/**", "/actuator/info", "/actuator/prometheus")
						.permitAll()
						.pathMatchers(HttpMethod.GET, "/SpringMVC/actuator/health/readiness").permitAll()
						.pathMatchers("/actuator/**").hasRole(ADMIN)
						.pathMatchers(HttpMethod.GET, "/SpringMVC/**").hasAnyRole(USER, ADMIN)
						.pathMatchers(HttpMethod.POST, "/SpringMVC/facture/add-facture", "/SpringMVC/reglement/add-reglement")
						.hasAnyRole(USER, ADMIN)
						.pathMatchers("/SpringMVC/**").hasRole(ADMIN)
						.anyExchange().authenticated())
				.oauth2ResourceServer(resourceServer -> resourceServer
						.jwt(jwt -> jwt.jwtAuthenticationConverter(
								new ReactiveJwtAuthenticationConverterAdapter(new KeycloakRealmRoleConverter())))
						.authenticationEntryPoint(problems)
						.accessDeniedHandler(problems))
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(problems)
						.accessDeniedHandler(problems));
		return http.build();
	}
}
