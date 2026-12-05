package tn.esprit.rh.facture.util;

import feign.Client;
import feign.Response;
import feign.micrometer.DefaultFeignObservationConvention;
import feign.micrometer.FeignContext;
import feign.micrometer.FeignObservationConvention;
import feign.micrometer.FeignObservationDocumentation;
import feign.micrometer.MicrometerObservationCapability;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * #52: observation (span + metrics) of every Feign call, replacing the one spring-cloud-openfeign builds from
 * feign-micrometer (its bean is @ConditionalOnMissingBean: this one takes its place for every Feign client).
 * <p>
 * Why not the library's own: in feign-micrometer 13.6.1 the synchronous wrapper only catches {@code FeignException}
 * (checked with javap: exception table of {@code MicrometerObservationCapability.lambda$enrich$1}). A connection
 * failure is an {@code IOException} thrown by the HTTP client (Feign turns it into a RetryableException later), so
 * the observation was never stopped: no span in Zipkin for exactly the failed calls (seen live: the 3 produit-service
 * attempts of a "service down" invoice were missing from its trace), and its "active" timer stayed open.
 * Here every exception ends the observation, marked as an error.
 * <p>
 * Metric name {@code feign.client.requests} instead of {@code http.client.requests}: Spring's own HTTP clients
 * (Eureka, the load balancer's health checks) already use that name with other tag keys, and Prometheus rejects a
 * second set of tag keys under one name (the Feign meters were dropped, with a WARN). Span names are unchanged.
 */
@Configuration(proxyBeanMethods = false)
public class FeignObservationConfig {

	public static final String METRIC_NAME = "feign.client.requests";

	@Bean
	public MicrometerObservationCapability feignObservationCapability(ObservationRegistry registry) {
		return new CompleteFeignObservationCapability(registry);
	}

	/** The library's conventions (tags, span name "http get"), only the metric name changes. */
	public static final class FeignClientRequestsConvention extends DefaultFeignObservationConvention {
		@Override
		public String getName() {
			return METRIC_NAME;
		}
	}

	/**
	 * Same steps as feign-micrometer's synchronous wrapper, but every failure stops the observation.
	 * PUBLIC on purpose: Feign applies a capability by reflection ({@code Capability.enrich}: {@code getMethods()} +
	 * {@code Method.invoke}, no setAccessible), which cannot call a method of a non-public class.
	 */
	public static final class CompleteFeignObservationCapability extends MicrometerObservationCapability {

		private final ObservationRegistry registry;
		private final FeignObservationConvention convention = new FeignClientRequestsConvention();

		public CompleteFeignObservationCapability(ObservationRegistry registry) {
			super(registry);
			this.registry = registry;
		}

		@Override
		public Client enrich(Client client) {
			return (request, options) -> {
				FeignContext context = new FeignContext(request);
				Observation observation = FeignObservationDocumentation.DEFAULT
						.observation(convention, DefaultFeignObservationConvention.INSTANCE, () -> context, registry)
						.start();   // start = the traceparent header is written into the request (the carrier)
				try {
					Response response = client.execute(context.getCarrier(), options);
					finish(context, observation, null, response);
					return response;
				} catch (Throwable failure) {   // IOException included (the library catches FeignException only)
					finish(context, observation, failure, null);
					throw failure;
				}
			};
		}

		private static void finish(FeignContext context, Observation observation, Throwable failure, Response response) {
			context.setResponse(response);
			if (failure != null) {
				observation.error(failure);
			}
			observation.stop();
		}
	}
}
