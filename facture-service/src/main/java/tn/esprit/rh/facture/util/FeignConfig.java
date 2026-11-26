package tn.esprit.rh.facture.util;

import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.clientconfig.HttpClient5FeignConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Turns the @FeignClient interfaces of the clients package into beans (an HTTP client is generated for each one,
 * the service name is resolved through Eureka by Spring Cloud LoadBalancer).
 * In its own @Configuration class rather than on the main class: test slices such as @DataJpaTest do not scan
 * @Configuration classes, so they do not try to build real Feign clients (the tests mock them instead).
 */
@Configuration
@EnableFeignClients(basePackages = "tn.esprit.rh.facture.clients")
public class FeignConfig {

	/**
	 * Feign runs on Apache HttpClient 5 (feign-hc5 on the classpath). Its automatic retries are switched off:
	 * Resilience4j must be the ONLY retry layer. Two stacked layers multiply the attempts (3 x 2 = 6 requests to a
	 * failing service instead of 3: "retry amplification"), and the extra ones are invisible in our metrics.
	 */
	@Bean
	public HttpClient5FeignConfiguration.HttpClientBuilderCustomizer noTransportRetries() {
		return HttpClientBuilder::disableAutomaticRetries;
	}
}
