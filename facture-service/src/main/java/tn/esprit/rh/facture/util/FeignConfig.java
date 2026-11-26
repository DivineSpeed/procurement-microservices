package tn.esprit.rh.facture.util;

import org.springframework.cloud.openfeign.EnableFeignClients;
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
}
