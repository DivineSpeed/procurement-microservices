package tn.esprit.rh.facture.services;

import feign.FeignException;
import feign.Request;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

/** The exceptions a Feign client really throws when the remote service answers 404 or 503. */
final class FeignErrors {

    private FeignErrors() {}

    private static Request request(String url) {
        return Request.create(Request.HttpMethod.GET, url, Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
    }

    static FeignException.NotFound notFound(String url) {
        return new FeignException.NotFound("[404] during [GET] to [" + url + "]", request(url), null, Collections.emptyMap());
    }

    static FeignException.ServiceUnavailable serviceUnavailable(String url) {
        return new FeignException.ServiceUnavailable("[503] during [GET] to [" + url + "]", request(url), null, Collections.emptyMap());
    }
}
