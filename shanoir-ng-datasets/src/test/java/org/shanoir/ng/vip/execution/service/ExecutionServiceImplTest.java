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

package org.shanoir.ng.vip.execution.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.shanoir.ng.shared.exception.RestServiceException;
import org.shanoir.ng.vip.execution.dto.VipExecutionDTO;
import org.shanoir.ng.vip.shared.service.Utils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;

import reactor.core.publisher.Mono;

@ExtendWith(MockitoExtension.class)
public class ExecutionServiceImplTest {

    private static final String VIP_ERROR = "{\"errorCode\":8000,\"errorMessage\":\"Input parameter [file] is missing\"}";

    @Mock
    private Utils utils;

    private ExecutionServiceImpl executionService;

    @BeforeEach
    public void setUp() {
        when(utils.getUserHttpHeaders()).thenReturn(new HttpHeaders());
        executionService = new ExecutionServiceImpl();
        ReflectionTestUtils.setField(executionService, "vipUrl", "https://vip.test/rest");
        ReflectionTestUtils.setField(executionService, "utils", utils);
    }

    private void vipAnswers(HttpStatus status, String body) {
        WebClient webClient = WebClient.builder()
                .exchangeFunction(request -> Mono.just(ClientResponse.create(status).body(body).build()))
                .build();
        ReflectionTestUtils.setField(executionService, "webClient", webClient);
    }

    private RestServiceException createExecutionError() {
        VipExecutionDTO execution = new VipExecutionDTO();
        execution.setName("SIMS_test");
        Mono<VipExecutionDTO> result = ReflectionTestUtils.invokeMethod(executionService, "createExecution", execution);
        RuntimeException e = assertThrows(RuntimeException.class, result::block);
        assertTrue(e.getCause() instanceof RestServiceException, "Unexpected error: " + e);
        return (RestServiceException) e.getCause();
    }

    @Test
    public void createExecutionErrorKeepsVipMessage() {
        vipAnswers(HttpStatus.BAD_REQUEST, VIP_ERROR);
        RestServiceException e = createExecutionError();
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), e.getErrorModel().getCode());
        String details = (String) e.getErrorModel().getDetails();
        assertTrue(details.startsWith("400 Bad Request"), details);
        assertTrue(details.endsWith(VIP_ERROR), details);
    }

    @Test
    public void createExecutionErrorWithoutBodyKeepsStatus() {
        vipAnswers(HttpStatus.BAD_REQUEST, "");
        RestServiceException e = createExecutionError();
        String details = (String) e.getErrorModel().getDetails();
        assertTrue(details.startsWith("400 Bad Request"), details);
        assertTrue(!details.contains(" : "), details);
    }
}
