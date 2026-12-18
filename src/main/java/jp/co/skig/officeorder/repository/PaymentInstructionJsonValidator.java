package jp.co.skig.officeorder.repository;

import java.util.Objects;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * {@code orders.payment_instruction}（PostgreSQL JSONB → Db2 文字列/CLOB）の
 * JSON 構文・ルート object 制約および SQL NULL / JSON null 区別を検証するバリデータ。
 */
public final class PaymentInstructionJsonValidator {

    private static final String CONVENIENCE_STORE = "convenience_store";

    private final ObjectMapper objectMapper;

    public PaymentInstructionJsonValidator(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    /**
     * DB 保存前の {@code payment_instruction} を決済手段と合わせて検証する。
     *
     * <ul>
     * <li>コンビニ決済: SQL NULL 不可。構文妥当かつルートが JSON オブジェクト（{@code {...}}）であること。</li>
     * <li>コンビニ決済以外: SQL NULL（Java {@code null}）のみ許可。空文字や JSON {@code "null"}
     * も不可。</li>
     * </ul>
     *
     * @param paymentMethod         決済手段
     * @param rawPaymentInstruction 保存値（SQL NULL の場合は {@code null}）
     * @return 検証済みの JSON 文字列（SQL NULL の場合は {@code null}）
     */
    public String validateForSave(String paymentMethod, Object rawPaymentInstruction) {
        boolean convenienceStore = CONVENIENCE_STORE.equals(paymentMethod);
        if (rawPaymentInstruction == null) {
            if (convenienceStore) {
                throw new IllegalArgumentException(
                        "コンビニ決済の場合は payment_instruction（JSONオブジェクト）が必須です。");
            }
            return null;
        }
        if (!convenienceStore) {
            throw new IllegalArgumentException(
                    "コンビニ決済以外では payment_instruction は SQL NULL である必要があります。");
        }
        if (!(rawPaymentInstruction instanceof String json)) {
            throw new IllegalArgumentException(
                    "payment_instruction は JSON 文字列である必要があります。");
        }
        parseStrictJsonObject(json);
        return json;
    }

    /**
     * 非 NULL 文字列が「妥当な JSON 構文かつルートが JSON オブジェクト（{@code {...}}）」であることを検証する。
     * JSON {@code "null"}・配列・プリミティブ・空文字・後続ゴミトークンはすべて拒否する。
     *
     * @param json 検証対象の JSON 文字列
     * @return パース結果のルート {@link JsonNode}（必ずオブジェクトノード）
     */
    public JsonNode parseStrictJsonObject(String json) {
        if (json == null) {
            throw new IllegalArgumentException("payment_instruction が null です。");
        }
        if (json.isBlank()) {
            throw new IllegalArgumentException("payment_instruction に空文字・空白は指定できません。");
        }
        final JsonNode root;
        try {
            root = objectMapper.readerFor(JsonNode.class)
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readValue(json);
        } catch (Exception ex) {
            throw new IllegalArgumentException("payment_instruction の JSON 構文が不正です。", ex);
        }
        if (root == null || root.isNull()) {
            throw new IllegalArgumentException(
                    "payment_instruction に JSON null は指定できません。SQL NULL と区別してください。");
        }
        if (!root.isObject()) {
            throw new IllegalArgumentException(
                    "payment_instruction のルートは JSON オブジェクトである必要があります。");
        }
        return root;
    }
}