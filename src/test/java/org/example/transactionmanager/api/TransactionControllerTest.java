package org.example.transactionmanager.api;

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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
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

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Test
    void createTransactionReturnsCreatedTransaction() throws Exception {
        mockMvc.perform(createTransaction())
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith(LOCATION_HEADER_PREFIX)))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.saleAmount").value(100.00))
                .andExpect(jsonPath("$.commissionAmount").value(10.00))
                .andExpect(jsonPath("$.parts", hasSize(2)))
                .andExpect(jsonPath("$.parts[0].id").isNotEmpty())
                .andExpect(jsonPath("$.parts[0].saleAmount").value(60.00))
                .andExpect(jsonPath("$.parts[0].commissionAmount").value(6.00))
                .andExpect(jsonPath("$.parts[1].id").isNotEmpty())
                .andExpect(jsonPath("$.parts[1].saleAmount").value(40.00))
                .andExpect(jsonPath("$.parts[1].commissionAmount").value(4.00));
    }

    @Test
    void getTransactionReturnsCreatedTransaction() throws Exception {
        String response = mockMvc.perform(createTransaction())
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String id = response.replaceFirst("^\\{\"id\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(get(TRANSACTION_BY_ID_PATH, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.saleAmount").value(100.00))
                .andExpect(jsonPath("$.commissionAmount").value(10.00))
                .andExpect(jsonPath("$.parts", hasSize(2)));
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

        mockMvc.perform(post(APPROVE_TRANSACTION_PATH, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.parts", hasSize(2)));

        assertOutboxEvent(id, OutboxEventType.TRANSACTION_APPROVED);
    }

    @Test
    void declineTransactionReturnsDeclinedTransaction() throws Exception {
        String id = createTransactionAndReturnId();

        mockMvc.perform(post(DECLINE_TRANSACTION_PATH, id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.parts", hasSize(2)));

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
                        .content("""
                                {
                                  "saleAmount": 100.00,
                                  "commissionAmount": 10.00,
                                  "parts": [
                                    {
                                      "saleAmount": 50.00,
                                      "commissionAmount": 10.00
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSACTION_TOTALS"));
    }

    @Test
    void createTransactionRejectsEmptyParts() throws Exception {
        mockMvc.perform(post(TRANSACTIONS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "saleAmount": 100.00,
                                  "commissionAmount": 10.00,
                                  "parts": []
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private org.springframework.test.web.servlet.RequestBuilder createTransaction() {
        return post(TRANSACTIONS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "saleAmount": 100.00,
                          "commissionAmount": 10.00,
                          "parts": [
                            {
                              "saleAmount": 60.00,
                              "commissionAmount": 6.00
                            },
                            {
                              "saleAmount": 40.00,
                              "commissionAmount": 4.00
                            }
                          ]
                        }
                        """);
    }

    private String createTransactionAndReturnId() throws Exception {
        String response = mockMvc.perform(createTransaction())
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return response.replaceFirst("^\\{\"id\":\"([^\"]+)\".*", "$1");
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
}
