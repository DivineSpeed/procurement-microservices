package tn.esprit.rh.gateway.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * #13: turns a Keycloak access token into Spring Security's authentication.
 * <ul>
 *   <li>authorities: the realm roles, found in the nested claim {@code realm_access.roles} (Keycloak's format), each as
 *       {@code ROLE_<role>} so that {@code hasRole("admin")} matches. Spring Boot's
 *       {@code authorities-claim-name} reads a top-level claim only, hence this converter;</li>
 *   <li>name: {@code preferred_username} (achat-admin, achat-user, service-account-achat-scripts), else the subject.</li>
 * </ul>
 * Client roles and scopes are not used: the Gateway's rules are on realm roles only.
 */
public final class KeycloakRealmRoleConverter implements Converter<Jwt, AbstractAuthenticationToken> {

	static final String REALM_ACCESS = "realm_access";
	static final String ROLES = "roles";
	static final String USERNAME = "preferred_username";

	@Override
	public AbstractAuthenticationToken convert(Jwt jwt) {
		List<GrantedAuthority> authorities = realmRoles(jwt).stream()
				.map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
				.toList();
		String name = jwt.getClaimAsString(USERNAME);
		return new JwtAuthenticationToken(jwt, authorities, name != null ? name : jwt.getSubject());
	}

	/** The realm roles of the token; empty when the claim is missing or not in Keycloak's shape. */
	static List<String> realmRoles(Jwt jwt) {
		Object realmAccess = jwt.getClaims().get(REALM_ACCESS);
		if (realmAccess instanceof Map<?, ?> map && map.get(ROLES) instanceof Collection<?> roles) {
			return roles.stream().map(String::valueOf).toList();
		}
		return List.of();
	}
}
