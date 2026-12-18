package jp.co.skig.officeorder.repository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import jp.co.skig.officeorder.common.AppTimeProvider;
import jp.co.skig.officeorder.mapper.OrderMapper;
import jp.co.skig.officeorder.mapper.row.OrderCompleteMapperRow;
import jp.co.skig.officeorder.model.order.OrderCompleteView;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PaymentInstructionJsonValidatorTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private final PaymentInstructionJsonValidator validator = new PaymentInstructionJsonValidator(objectMapper);

    @Test
    void validateForSave_shouldAcceptValidJsonObjectForConvenienceStore() {
        String json = "{\"payment_number\":\"123456\",\"payment_due_date\":\"2026-12-21\"}";
        assertEquals(json, validator.validateForSave("convenience_store", json));
    }

    @Test
    void validateForSave_shouldAcceptSqlNullForNonConvenienceStore() {
        assertNull(validator.validateForSave("bank_transfer", null));
        assertNull(validator.validateForSave("cash_on_delivery", null));
    }

    @Test
    void validateForSave_shouldRejectSqlNullForConvenienceStore() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", null));
    }

    @Test
    void validateForSave_shouldDistinguishJsonNullFromSqlNull() {
        // コンビニ決済以外に JSON "null" 文字列を渡しても SQL NULL としては扱わず拒否
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("bank_transfer", "null"));
        // コンビニ決済に JSON "null" 文字列を渡してもオブジェクトではないため拒否
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", "null"));
    }

    @Test
    void validateForSave_shouldRejectNonNullForNonConvenienceStore() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("bank_transfer", "{}"));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("cash_on_delivery", ""));
    }

    @Test
    void validateForSave_shouldRejectNonObjectJsonRoots() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", "[\"a\",\"b\"]"));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", "\"plain string\""));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", "12345"));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", "true"));
    }

    @Test
    void validateForSave_shouldRejectInvalidJsonSyntaxAndBlankAndTrailingTokens() {
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", ""));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", "   "));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", "{\"payment_number\":"));
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForSave("convenience_store", "{\"payment_number\":\"123456\"} trailing"));
    }

    @Test
    void insertOrder_shouldRejectInvalidJsonBeforeCallingMapper() {
        OrderMapper orderMapper = mock(OrderMapper.class);
        OrderRepository repository = new OrderRepository(orderMapper, objectMapper, mock(AppTimeProvider.class));

        Map<String, Object> params = new HashMap<>();
        params.put("paymentMethod", "convenience_store");
        params.put("paymentInstructionJson", "null");

        assertThrows(IllegalArgumentException.class, () -> repository.insertOrder(params));
        verifyNoInteractions(orderMapper);
    }

    @Test
    void insertOrder_shouldCallMapperWhenValid() {
        OrderMapper orderMapper = mock(OrderMapper.class);
        OrderRepository repository = new OrderRepository(orderMapper, objectMapper, mock(AppTimeProvider.class));

        Map<String, Object> params = new HashMap<>();
        params.put("paymentMethod", "convenience_store");
        params.put("paymentInstructionJson", "{\"payment_number\":\"123456\",\"payment_due_date\":\"2026-12-21\"}");
        when(orderMapper.insertOrder(params)).thenReturn(99L);

        assertEquals(99L, repository.insertOrder(params));
        verify(orderMapper).insertOrder(params);
    }

    @Test
    void findOrderCompleteByOrderNumber_shouldHandleSqlNullAndJsonNullAndValidObjectSafely() {
        OrderMapper orderMapper = mock(OrderMapper.class);
        OrderRepository repository = new OrderRepository(orderMapper, objectMapper, mock(AppTimeProvider.class));

        // 1) 正常 JSON オブジェクト
        when(orderMapper.selectOrderCompleteByOrderNumber("ORD-VALID"))
                .thenReturn(sampleRow("ORD-VALID", "convenience_store",
                        "{\"payment_number\":\"654321\",\"payment_due_date\":\"2026-12-21\"}"));
        Optional<OrderCompleteView> valid = repository.findOrderCompleteByOrderNumber("ORD-VALID");
        assertTrue(valid.isPresent());
        assertEquals("654321", valid.get().convenienceStorePaymentNumber());
        assertEquals("2026-12-21", valid.get().convenienceStorePaymentDueDate());

        // 2) SQL NULL
        when(orderMapper.selectOrderCompleteByOrderNumber("ORD-SQL-NULL"))
                .thenReturn(sampleRow("ORD-SQL-NULL", "bank_transfer", null));
        Optional<OrderCompleteView> sqlNull = repository.findOrderCompleteByOrderNumber("ORD-SQL-NULL");
        assertTrue(sqlNull.isPresent());
        assertNull(sqlNull.get().convenienceStorePaymentNumber());
        assertNull(sqlNull.get().convenienceStorePaymentDueDate());

        // 3) JSON "null" 文字列（NPE にならず安全に空扱い）
        when(orderMapper.selectOrderCompleteByOrderNumber("ORD-JSON-NULL"))
                .thenReturn(sampleRow("ORD-JSON-NULL", "convenience_store", "null"));
        Optional<OrderCompleteView> jsonNull = repository.findOrderCompleteByOrderNumber("ORD-JSON-NULL");
        assertTrue(jsonNull.isPresent());
        assertNull(jsonNull.get().convenienceStorePaymentNumber());
        assertNull(jsonNull.get().convenienceStorePaymentDueDate());
    }

    private static OrderCompleteMapperRow sampleRow(String orderNumber,
            String paymentMethod,
            String paymentInstruction) {
        return new OrderCompleteMapperRow(
                orderNumber,
                "山田",
                "太郎",
                "yamada@example.com",
                "1000001",
                "東京都",
                "千代田区",
                "千代田1-1",
                3,
                true,
                paymentMethod,
                paymentInstruction,
                BigDecimal.valueOf(10000),
                BigDecimal.ZERO,
                BigDecimal.valueOf(500),
                BigDecimal.valueOf(1050),
                BigDecimal.valueOf(11550));
    }
}