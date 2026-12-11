package tn.esprit.rh.demo.scenario;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityDemoTest {

	@Test
	void aForgedTokenKeepsItsClaimsButNotItsSignature() {
		String token = "header.claims.0123456789ABCDEF";
		String forged = SecurityDemo.forge(token);
		assertThat(forged).startsWith("header.claims.").hasSameSizeAs(token).isNotEqualTo(token);
	}
}
