package org.example.transactionmanager.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.transactionmanager.api.dto.CreateTransactionPartRequest;
import org.example.transactionmanager.api.dto.CreateTransactionRequest;
import org.example.transactionmanager.api.dto.TransactionPartResponse;
import org.example.transactionmanager.api.dto.TransactionResponse;
import org.example.transactionmanager.domain.TransactionStatus;
import org.example.transactionmanager.outbox.OutboxEventRepository;
import org.example.transactionmanager.outbox.type.OutboxAggregateType;
import org.example.transactionmanager.outbox.type.OutboxEventStatus;
import org.example.transactionmanager.outbox.type.OutboxEventType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TransactionControllerTest {

    private static final String TRANSACTIONS_PATH = "/transactions";
    private static final String TRANSACTION_BY_ID_PATH = TRANSACTIONS_PATH + "/{id}";
    private static final String APPROVE_TRANSACTION_PATH = TRANSACTION_BY_ID_PATH + "/approve";
    private static final String DECLINE_TRANSACTION_PATH = TRANSACTION_BY_ID_PATH + "/decline";
    private static final String UNKNOWN_TRANSACTION_ID = "8d604eda-2023-41f5-be0e-779f49dd1fe6";
    private static final String LOCATION_HEADER_PREFIX = TRANSACTIONS_PATH + "/";
    private static final BigDecimal SALE_AMOUNT = new BigDecimal("100.00");
    private static final BigDecimal COMMISSION_AMOUNT = new BigDecimal("10.00");
    private static final BigDecimal FIRST_PART_SALE_AMOUNT = new BigDecimal("60.00");
    private static final BigDecimal FIRST_PART_COMMISSION_AMOUNT = new BigDecimal("6.00");
    private static final BigDecimal SECOND_PART_SALE_AMOUNT = new BigDecimal("40.00");
    private static final BigDecimal SECOND_PART_COMMISSION_AMOUNT = new BigDecimal("4.00");
    private static final BigDecimal MISMATCHED_PART_SALE_AMOUNT = new BigDecimal("50.00");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Test
    void createTransactionReturnsCreatedTransaction() throws Exception {
        MvcResult result = mockMvc.perform(createTransaction())
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith(LOCATION_HEADER_PREFIX)))
                .andReturn();

        assertPendingTransactionResponse(readResponse(result));
    }

    @Test
    void getTransactionReturnsCreatedTransaction() throws Exception {
        String response = mockMvc.perform(createTransaction())
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String id = response.replaceFirst("^\\{\"id\":\"([^\"]+)\".*", "$1");

        MvcResult result = mockMvc.perform(get(TRANSACTION_BY_ID_PATH, id))
                .andExpect(status().isOk())
                .andReturn();

        assertPendingTransactionResponse(readResponse(result), UUID.fromString(id));
    }

    @Test
    void getTransactionReturnsNotFoundForUnknownId() throws Exception {
        mockMvc.perform(get(TRANSACTION_BY_ID_PATH, UNKNOWN_TRANSACTION_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TRANSACTION_NOT_FOUND"));
    }

    @Test
    void approveTransactionReturnsApprovedTransaction() throws Exception {
        String id = createTransactionAndReturnId();

        MvcResult result = mockMvc.perform(post(APPROVE_TRANSACTION_PATH, id))
                .andExpect(status().isOk())
                .andReturn();

        assertTransactionResponse(readResponse(result), UUID.fromString(id), TransactionStatus.APPROVED);
        assertOutboxEvent(id, OutboxEventType.TRANSACTION_APPROVED);
    }

    @Test
    void declineTransactionReturnsDeclinedTransaction() throws Exception {
        String id = createTransactionAndReturnId();

        MvcResult result = mockMvc.perform(post(DECLINE_TRANSACTION_PATH, id))
                .andExpect(status().isOk())
                .andReturn();

        assertTransactionResponse(readResponse(result), UUID.fromString(id), TransactionStatus.DECLINED);
        assertOutboxEvent(id, OutboxEventType.TRANSACTION_DECLINED);
    }

    @Test
    void approveTransactionReturnsConflictWhenTransactionIsAlreadyDeclined() throws Exception {
        String id = createTransactionAndReturnId();

        mockMvc.perform(post(DECLINE_TRANSACTION_PATH, id))
                .andExpect(status().isOk());

        mockMvc.perform(post(APPROVE_TRANSACTION_PATH, id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"))
                .andExpect(jsonPath("$.message").value("Transaction is already DECLINED"));
    }

    @Test
    void declineTransactionReturnsConflictWhenTransactionIsAlreadyApproved() throws Exception {
        String id = createTransactionAndReturnId();

        mockMvc.perform(post(APPROVE_TRANSACTION_PATH, id))
                .andExpect(status().isOk());

        mockMvc.perform(post(DECLINE_TRANSACTION_PATH, id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"))
                .andExpect(jsonPath("$.message").value("Transaction is already APPROVED"));
    }

    @Test
    void approveTransactionReturnsNotFoundForUnknownId() throws Exception {
        mockMvc.perform(post(APPROVE_TRANSACTION_PATH, UNKNOWN_TRANSACTION_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TRANSACTION_NOT_FOUND"));
    }

    @Test
    void createTransactionRejectsMismatchedSaleAmountTotals() throws Exception {
        mockMvc.perform(post(TRANSACTIONS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(mismatchedSaleAmountRequest())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSACTION_TOTALS"));
    }

    @Test
    void createTransactionRejectsEmptyParts() throws Exception {
        mockMvc.perform(post(TRANSACTIONS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(emptyPartsRequest())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private org.springframework.test.web.servlet.RequestBuilder createTransaction() throws Exception {
        return post(TRANSACTIONS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(validCreateTransactionRequest()));
    }

    private String createTransactionAndReturnId() throws Exception {
        MvcResult result = mockMvc.perform(createTransaction())
                .andExpect(status().isCreated())
                .andReturn();

        return readResponse(result).id().toString();
    }

    private void assertOutboxEvent(String transactionId, OutboxEventType eventType) {
        assertThat(outboxEventRepository.findByAggregateId(UUID.fromString(transactionId)))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.getAggregateType()).isEqualTo(OutboxAggregateType.TRANSACTION);
                    assertThat(event.getEventType()).isEqualTo(eventType);
                    assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
                    assertThat(event.getPayload()).contains(
                            "\"transactionId\":\"" + transactionId + "\"",
                            "\"eventType\":\"" + eventType + "\""
                    );
                });
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private TransactionResponse readResponse(MvcResult result) throws Exception {
        return objectMapper.readValue(result.getResponse().getContentAsString(), TransactionResponse.class);
    }

    private void assertPendingTransactionResponse(TransactionResponse response) {
        assertTransactionResponse(response, response.id(), TransactionStatus.PENDING);
    }

    private void assertPendingTransactionResponse(TransactionResponse response, UUID id) {
        assertTransactionResponse(response, id, TransactionStatus.PENDING);
    }

    private void assertTransactionResponse(TransactionResponse response, UUID id, TransactionStatus status) {
        assertThat(response.id()).isEqualTo(id);
        assertThat(response.status()).isEqualTo(status);
        assertThat(response.saleAmount()).isEqualByComparingTo(SALE_AMOUNT);
        assertThat(response.commissionAmount()).isEqualByComparingTo(COMMISSION_AMOUNT);
        assertThat(response.parts()).hasSize(2);
        assertTransactionPartResponse(response.parts().getFirst(), FIRST_PART_SALE_AMOUNT, FIRST_PART_COMMISSION_AMOUNT);
        assertTransactionPartResponse(response.parts().get(1), SECOND_PART_SALE_AMOUNT, SECOND_PART_COMMISSION_AMOUNT);
    }

    private void assertTransactionPartResponse(
            TransactionPartResponse part,
            BigDecimal saleAmount,
            BigDecimal commissionAmount
    ) {
        assertThat(part.id()).isNotNull();
        assertThat(part.saleAmount()).isEqualByComparingTo(saleAmount);
        assertThat(part.commissionAmount()).isEqualByComparingTo(commissionAmount);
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

    private CreateTransactionRequest mismatchedSaleAmountRequest() {
        return new CreateTransactionRequest(
                SALE_AMOUNT,
                COMMISSION_AMOUNT,
                List.of(new CreateTransactionPartRequest(MISMATCHED_PART_SALE_AMOUNT, COMMISSION_AMOUNT))
        );
    }

    private CreateTransactionRequest emptyPartsRequest() {
        return new CreateTransactionRequest(SALE_AMOUNT, COMMISSION_AMOUNT, List.of());
    }
}
