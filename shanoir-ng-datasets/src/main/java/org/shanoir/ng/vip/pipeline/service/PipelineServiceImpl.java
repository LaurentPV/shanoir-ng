/**
 * Shanoir NG - Import, manage and share neuroimaging data
 * Copyright (C) 2009-2019 Inria - https://www.inria.fr/
 * Contact us on https://project.inria.fr/shanoir/
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see https://www.gnu.org/licenses/gpl-3.0.html
 */

package org.shanoir.ng.vip.pipeline.service;

import org.shanoir.ng.shared.exception.ErrorModel;
import org.shanoir.ng.shared.exception.RestServiceException;
import org.shanoir.ng.utils.KeycloakUtil;
import org.shanoir.ng.vip.output.exception.ResultHandlerException;
import org.shanoir.ng.vip.shared.service.Utils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Service
public class PipelineServiceImpl implements PipelineService {

    private static final Logger LOG = LoggerFactory.getLogger(PipelineServiceImpl.class);

    @Value("${vip.uri}")
    private String vipUrl;

    private final String vipPipelineUri = "/pipelines";

    @Autowired
    private Utils utils;

    @Autowired
    @Qualifier("buffer500")
    private WebClient webClient;

    public Mono<String> getPipelineAll() {
        String username = KeycloakUtil.getTokenUserName();

        return webClient.get()
            .uri(vipUrl + vipPipelineUri)
            .headers(headers -> headers.addAll(utils.getUserHttpHeaders()))
            .retrieve()
            .onStatus(status -> status.value() == HttpStatus.UNAUTHORIZED.value(), response -> unauthorized(username))
            .onStatus(HttpStatusCode::is4xxClientError, response ->
                Mono.error(new ResultHandlerException("Can't get pipelines descriptions from VIP API", null)))
            .bodyToMono(String.class)
            .onErrorResume(e -> serviceUnavailable(e, "Can't get pipelines descriptions from VIP API"));
    }

    public Mono<String> getPipeline(String identifier, String version) {
        String username = KeycloakUtil.getTokenUserName();
        String url = vipUrl + vipPipelineUri + "/" + identifier + "/" + version;
        return webClient.get()
            .uri(url)
            .headers(headers -> headers.addAll(utils.getUserHttpHeaders()))
            .retrieve()
            .onStatus(status -> status.value() == HttpStatus.UNAUTHORIZED.value(), response -> unauthorized(username))
            .bodyToMono(String.class)
            .onErrorResume(e -> serviceUnavailable(e, "Can't get pipeline [" + identifier + "/" + version + "] description from VIP API"));
    }

    /**
     * VIP refused the user token (e.g. Keycloak issuer not trusted by VIP, or no VIP account
     * matching the user). Answered as 403 and not 401, so that the front does not take it as an
     * expired Shanoir session.
     */
    private Mono<RestServiceException> unauthorized(String username) {
        LOG.error("Unauthorized, current user {} can not request VIP API", username);
        ErrorModel model = new ErrorModel(HttpStatus.FORBIDDEN.value(),
                "Your account is not authorized to use VIP (" + vipUrl + "). Please contact your Shanoir administrator.");
        return Mono.error(new RestServiceException(model));
    }

    private Mono<String> serviceUnavailable(Throwable e, String message) {
        if (e instanceof RestServiceException) {
            return Mono.error(e);
        }
        ErrorModel model = new ErrorModel(HttpStatus.SERVICE_UNAVAILABLE.value(), message, e.getMessage());
        return Mono.error(new RestServiceException(e, model));
    }
}
