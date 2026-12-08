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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.shanoir.ng.shared.exception.RestServiceException;
import org.shanoir.ng.utils.KeycloakUtil;
import org.shanoir.ng.vip.shared.service.Utils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;

import reactor.core.publisher.Mono;

@ExtendWith(MockitoExtension.class)
public class PipelineServiceImplTest {

    @Mock
    private Utils utils;

    private PipelineServiceImpl pipelineService;

    private MockedStatic<KeycloakUtil> keycloakUtil;

    @BeforeEach
    public void setUp() {
        keycloakUtil = Mockito.mockStatic(KeycloakUtil.class);
        keycloakUtil.when(KeycloakUtil::getTokenUserName).thenReturn("user");
        when(utils.getUserHttpHeaders()).thenReturn(new HttpHeaders());
        pipelineService = new PipelineServiceImpl();
        ReflectionTestUtils.setField(pipelineService, "vipUrl", "https://vip.test/rest");
        ReflectionTestUtils.setField(pipelineService, "utils", utils);
    }

    @AfterEach
    public void tearDown() {
        keycloakUtil.close();
    }

    private void vipAnswers(HttpStatus status, String body) {
        WebClient webClient = WebClient.builder()
                .exchangeFunction(request -> Mono.just(ClientResponse.create(status).body(body).build()))
                .build();
        ReflectionTestUtils.setField(pipelineService, "webClient", webClient);
    }

    private RestServiceException errorOf(Runnable call) {
        RuntimeException e = assertThrows(RuntimeException.class, call::run);
        assertTrue(e.getCause() instanceof RestServiceException, "Unexpected error: " + e);
        return (RestServiceException) e.getCause();
    }

    @Test
    public void getPipelineAllReturnsVipBody() {
        vipAnswers(HttpStatus.OK, "[]");
        assertEquals("[]", pipelineService.getPipelineAll().block());
    }

    @Test
    public void getPipelineAllUnauthorizedIsForbidden() {
        vipAnswers(HttpStatus.UNAUTHORIZED, "");
        RestServiceException e = errorOf(() -> pipelineService.getPipelineAll().block());
        assertEquals(HttpStatus.FORBIDDEN.value(), e.getErrorModel().getCode());
    }

    @Test
    public void getPipelineAllOtherClientErrorIsServiceUnavailable() {
        vipAnswers(HttpStatus.NOT_FOUND, "");
        RestServiceException e = errorOf(() -> pipelineService.getPipelineAll().block());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), e.getErrorModel().getCode());
    }

    @Test
    public void getPipelineUnauthorizedIsForbidden() {
        vipAnswers(HttpStatus.UNAUTHORIZED, "");
        RestServiceException e = errorOf(() -> pipelineService.getPipeline("pipe", "1.0").block());
        assertEquals(HttpStatus.FORBIDDEN.value(), e.getErrorModel().getCode());
    }
}
