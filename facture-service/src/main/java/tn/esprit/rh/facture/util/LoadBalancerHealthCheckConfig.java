package tn.esprit.rh.facture.util;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * #47: the HTTP client Spring Cloud LoadBalancer uses for its health checks
 * (spring.cloud.loadbalancer.configurations: health-check, config-repo/facture-service.yml).
 *
 * In a blocking (servlet) service the health-check instance list is only created when a RestTemplate or RestClient
 * BEAN exists (@ConditionalOnBean in LoadBalancerClientConfiguration.BlockingSupportConfiguration, checked in
 * spring-cloud-loadbalancer 4.3.3). Without one, the health-check mode would leave the Feign clients without any
 * instance list.
 *
 * Deliberately NOT @LoadBalanced: it calls each instance's own address (http://host:port/actuator/health/liveness).
 * Short timeouts: a dead instance must be detected quickly, not after the OS's connect timeout.
 */
@Configuration
public class LoadBalancerHealthCheckConfig {

	@Bean
	public RestClient loadBalancerHealthCheckRestClient() {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(1000);
		requestFactory.setReadTimeout(2000);
		return RestClient.builder().requestFactory(requestFactory).build();
	}
}
