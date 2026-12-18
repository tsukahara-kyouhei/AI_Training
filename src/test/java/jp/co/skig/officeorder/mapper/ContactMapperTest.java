package jp.co.skig.officeorder.mapper;

import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import jp.co.skig.officeorder.model.contact.ContactForm;
import jp.co.skig.officeorder.model.contact.ContactMemberPrefill;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Db2MapperTest
class ContactMapperTest {

    @Autowired
    private ContactMapper contactMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void selectMemberContactPrefill_shouldReturnPrefillForActiveMember() {
        String email = uniqueEmail("contact-active");
        Long memberId = insertMember("active", email, "テスト株式会社", "総務部", "0312345678");

        ContactMemberPrefill actual = contactMapper.selectMemberContactPrefill(memberId);

        assertNotNull(actual);
        assertEquals("テスト株式会社", actual.companyName());
        assertEquals("総務部", actual.departmentName());
        assertEquals("山田", actual.lastName());
        assertEquals("太郎", actual.firstName());
        assertEquals(email, actual.email());
        assertEquals("0312345678", actual.phone());
    }

    @Test
    void selectMemberContactPrefill_shouldReturnNullForWithdrawnMember() {
        String email = uniqueEmail("contact-withdrawn");
        Long withdrawnMemberId = insertMember("withdrawn", email, "退会株式会社", "営業部", "0399998888");

        ContactMemberPrefill actual = contactMapper.selectMemberContactPrefill(withdrawnMemberId);

        assertNull(actual);
    }

    @Test
    void insertInquiry_shouldInsertWithMemberAndReturnGeneratedId() {
        String email = uniqueEmail("contact-member-inquiry");
        Long memberId = insertMember("active", email, "テスト株式会社", "総務部", "0312345678");

        ContactForm form = new ContactForm();
        form.setCompanyName("テスト株式会社");
        form.setDepartmentName("総務部");
        form.setLastName("山田");
        form.setFirstName("太郎");
        form.setEmail(email);
        form.setPhone("0312345678");
        form.setInquiryType("product");
        form.setOrderPhase("before_order");
        form.setProductName("エルゴノミクスチェア");
        form.setProductCode("CHR-001");
        form.setMessage("納期について教えてください。");

        Long inquiryId = contactMapper.insertInquiry(memberId, form);

        assertNotNull(inquiryId);
        assertTrue(inquiryId > 0);

        Map<String, Object> saved = jdbcTemplate.queryForMap(
                "SELECT member_id, company_name, department_name, last_name, first_name, email, phone, "
                        + "inquiry_type, order_phase, product_name, product_code, message, created_at, updated_at "
                        + "FROM inquiries WHERE inquiry_id = ?",
                inquiryId);
        assertEquals(memberId, ((Number) saved.get("member_id")).longValue());
        assertEquals("テスト株式会社", saved.get("company_name"));
        assertEquals("総務部", saved.get("department_name"));
        assertEquals("山田", saved.get("last_name"));
        assertEquals("太郎", saved.get("first_name"));
        assertEquals(email, saved.get("email"));
        assertEquals("0312345678", saved.get("phone"));
        assertEquals("product", saved.get("inquiry_type"));
        assertEquals("before_order", saved.get("order_phase"));
        assertEquals("エルゴノミクスチェア", saved.get("product_name"));
        assertEquals("CHR-001", saved.get("product_code"));
        assertEquals("納期について教えてください。", saved.get("message"));
        assertNotNull(saved.get("created_at"));
        assertNotNull(saved.get("updated_at"));
    }

    @Test
    void insertInquiry_shouldInsertGuestInquiryWithNullOptionalFields() {
        String email = uniqueEmail("contact-guest");

        ContactForm form = new ContactForm();
        form.setCompanyName(null);
        form.setDepartmentName(null);
        form.setLastName("佐藤");
        form.setFirstName("花子");
        form.setEmail(email);
        form.setPhone(null);
        form.setInquiryType("other");
        form.setOrderPhase("after_order");
        form.setProductName(null);
        form.setProductCode(null);
        form.setMessage("未ログインからの問い合わせテストです。");

        Long inquiryId = contactMapper.insertInquiry(null, form);

        assertNotNull(inquiryId);
        assertTrue(inquiryId > 0);

        Map<String, Object> saved = jdbcTemplate.queryForMap(
                "SELECT member_id, company_name, department_name, last_name, first_name, email, phone, "
                        + "inquiry_type, order_phase, product_name, product_code, message "
                        + "FROM inquiries WHERE inquiry_id = ?",
                inquiryId);
        assertNull(saved.get("member_id"));
        assertNull(saved.get("company_name"));
        assertNull(saved.get("department_name"));
        assertEquals("佐藤", saved.get("last_name"));
        assertEquals("花子", saved.get("first_name"));
        assertEquals(email, saved.get("email"));
        assertNull(saved.get("phone"));
        assertEquals("other", saved.get("inquiry_type"));
        assertEquals("after_order", saved.get("order_phase"));
        assertNull(saved.get("product_name"));
        assertNull(saved.get("product_code"));
        assertEquals("未ログインからの問い合わせテストです。", saved.get("message"));
    }

    private Long insertMember(
            String status,
            String email,
            String companyName,
            String departmentName,
            String daytimePhone) {
        String sql = """
                SELECT member_id
                FROM FINAL TABLE (
                    INSERT INTO members (
                        personal_or_corporate,
                        last_name,
                        first_name,
                        last_name_kana,
                        first_name_kana,
                        company_name,
                        department_name,
                        email,
                        gender,
                        anniversary_date,
                        password_hash,
                        newsletter_opt_in,
                        postal_code,
                        prefecture,
                        city,
                        address_line,
                        delivery_floor,
                        has_elevator,
                        daytime_phone,
                        fax,
                        member_status,
                        withdrawn_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                )
                """;

        Timestamp withdrawnAt = "withdrawn".equals(status) ? Db2TestTimestamps.toUtcTimestamp(Instant.now()) : null;

        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, "corporate"),
                new SqlParameterValue(Types.VARCHAR, "山田"),
                new SqlParameterValue(Types.VARCHAR, "太郎"),
                new SqlParameterValue(Types.VARCHAR, "ヤマダ"),
                new SqlParameterValue(Types.VARCHAR, "タロウ"),
                new SqlParameterValue(Types.VARCHAR, companyName),
                new SqlParameterValue(Types.VARCHAR, departmentName),
                new SqlParameterValue(Types.VARCHAR, email),
                new SqlParameterValue(Types.VARCHAR, "male"),
                new SqlParameterValue(Types.DATE, Date.valueOf(LocalDate.of(1990, 1, 15))),
                new SqlParameterValue(Types.VARCHAR, "{bcrypt}dummy-password-hash"),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.CHAR, "1000001"),
                new SqlParameterValue(Types.VARCHAR, "東京都"),
                new SqlParameterValue(Types.VARCHAR, "千代田区"),
                new SqlParameterValue(Types.VARCHAR, "千代田1-1"),
                new SqlParameterValue(Types.INTEGER, 3),
                new SqlParameterValue(Types.BOOLEAN, true),
                new SqlParameterValue(Types.VARCHAR, daytimePhone),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.VARCHAR, status),
                new SqlParameterValue(Types.TIMESTAMP, withdrawnAt));
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }
}