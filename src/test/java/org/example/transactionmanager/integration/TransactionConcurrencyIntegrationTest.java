package org.example.transactionmanager.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.transactionmanager.api.dto.CreateTransactionPartRequest;
import org.example.transactionmanager.api.dto.CreateTransactionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TransactionConcurrencyIntegrationTest {

    private static final String TRANSACTIONS_PATH = "/transactions";
    private static final String TRANSACTION_BY_ID_PATH = TRANSACTIONS_PATH + "/{id}";
    private static final String APPROVE_TRANSACTION_PATH = TRANSACTION_BY_ID_PATH + "/approve";
    private static final String DECLINE_TRANSACTION_PATH = TRANSACTION_BY_ID_PATH + "/decline";
    private static final String APPROVE_OPERATION = "approve";
    private static final String DECLINE_OPERATION = "decline";
    private static final BigDecimal SALE_AMOUNT = new BigDecimal("100.00");
    private static final BigDecimal COMMISSION_AMOUNT = new BigDecimal("10.00");
    private static final BigDecimal FIRST_PART_SALE_AMOUNT = new BigDecimal("60.00");
    private static final BigDecimal FIRST_PART_COMMISSION_AMOUNT = new BigDecimal("6.00");
    private static final BigDecimal SECOND_PART_SALE_AMOUNT = new BigDecimal("40.00");
    private static final BigDecimal SECOND_PART_COMMISSION_AMOUNT = new BigDecimal("4.00");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void concurrentApproveAndDeclineAllowsOnlyOneTransition() throws Exception {
        String id = createTransactionAndReturnId();

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executorService = Executors.newFixedThreadPool(2);

        try {
            Future<UpdateResult> approveResult = executorService.submit(
                    statusUpdate(start, APPROVE_OPERATION, APPROVE_TRANSACTION_PATH, id)
            );
            Future<UpdateResult> declineResult = executorService.submit(
                    statusUpdate(start, DECLINE_OPERATION, DECLINE_TRANSACTION_PATH, id)
            );

            start.countDown();

            assertConcurrentTransitionResult(approveResult.get(), declineResult.get(), id);
        } finally {
            executorService.shutdownNow();
        }
    }

    private Callable<UpdateResult> statusUpdate(CountDownLatch start, String operation, String path, String id) {
        return () -> {
            start.await();
            MockHttpServletResponse response = mockMvc.perform(post(path, id))
                    .andReturn()
                    .getResponse();

            return new UpdateResult(operation, response.getStatus(), response.getContentAsString());
        };
    }

    private void assertConcurrentTransitionResult(UpdateResult approveResult, UpdateResult declineResult, String id)
            throws Exception {
        if (approveResult.isSuccess()) {
            assertSuccessfulApproveAndRejectedDecline(approveResult, declineResult, id);
            return;
        }

        assertSuccessfulDeclineAndRejectedApprove(approveResult, declineResult, id);
    }

    private void assertSuccessfulApproveAndRejectedDecline(
            UpdateResult approveResult,
            UpdateResult declineResult,
            String id
    ) throws Exception {
        assertSuccess(approveResult, APPROVE_OPERATION);
        assertConflict(declineResult, DECLINE_OPERATION, "Transaction is already APPROVED");
        assertFinalStatus(id, "APPROVED");
    }

    private void assertSuccessfulDeclineAndRejectedApprove(
            UpdateResult approveResult,
            UpdateResult declineResult,
            String id
    ) throws Exception {
        assertSuccess(declineResult, DECLINE_OPERATION);
        assertConflict(approveResult, APPROVE_OPERATION, "Transaction is already DECLINED");
        assertFinalStatus(id, "DECLINED");
    }

    private void assertSuccess(UpdateResult result, String operation) {
        assertThat(result.operation()).isEqualTo(operation);
        assertThat(result.status()).isEqualTo(200);
    }

    private void assertConflict(UpdateResult result, String operation, String expectedMessage) {
        assertThat(result.operation()).isEqualTo(operation);
        assertThat(result.status()).isEqualTo(409);
        assertThat(result.body()).contains(
                "\"code\":\"INVALID_STATE_TRANSITION\"",
                "\"message\":\"" + expectedMessage + "\""
        );
    }

    private void assertFinalStatus(String id, String expectedStatus) throws Exception {
        mockMvc.perform(get(TRANSACTION_BY_ID_PATH, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expectedStatus));
    }

    private String createTransactionAndReturnId() throws Exception {
        String response = mockMvc.perform(post(TRANSACTIONS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(validCreateTransactionRequest())))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return response.replaceFirst("^\\{\"id\":\"([^\"]+)\".*", "$1");
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private CreateTransactionRequest validCreateTransactionRequest() {
        return new CreateTransactionRequest(
                SALE_AMOUNT,
                COMMISSION_AMOUNT,
                List.of(
                        new CreateTransactionPartRequest(FIRST_PART_SALE_AMOUNT, FIRST_PART_COMMISSION_AMOUNT),
                        new CreateTransactionPartRequest(SECOND_PART_SALE_AMOUNT, SECOND_PART_COMMISSION_AMOUNT)
                )
        );
    }

    private record UpdateResult(String operation, int status, String body) {

        private boolean isSuccess() {
            return status == 200;
        }
    }
}
