package jp.co.skig.officeorder.integration.postgres;

import jp.co.skig.officeorder.mapper.ContactMapper;
import jp.co.skig.officeorder.model.contact.ContactForm;
import jp.co.skig.officeorder.model.contact.ContactMemberPrefill;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class ContactMapperIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ContactMapper contactMapper;

    @DynamicPropertySource
    static void configurePostgreSql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_URL"));
        registry.add("spring.datasource.username", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_USERNAME"));
        registry.add("spring.datasource.password", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Test
    @Transactional
    void selectMemberContactPrefillReturnsOnlyActiveMemberData() {
        long activeMemberId = insertMember("contact-active@example.invalid", "Active", "Member", "active");
        long withdrawnMemberId = insertMember("contact-withdrawn@example.invalid", "Former", "Member", "withdrawn");

        ContactMemberPrefill prefill = contactMapper.selectMemberContactPrefill(activeMemberId);

        assertEquals("Example Company", prefill.companyName());
        assertEquals("Sales", prefill.departmentName());
        assertEquals("Active", prefill.lastName());
        assertEquals("Member", prefill.firstName());
        assertEquals("contact-active@example.invalid", prefill.email());
        assertEquals("0312345678", prefill.phone());
        org.junit.jupiter.api.Assertions.assertNull(contactMapper.selectMemberContactPrefill(withdrawnMemberId));
    }

    @Test
    @Transactional
    void insertInquiryReturnsGeneratedIdAndPersistsProvidedFormValues() {
        long memberId = insertMember("inquiry-member@example.invalid", "Inquiry", "Member", "active");
        ContactForm form = new ContactForm();
        form.setCompanyName("Inquiry Company");
        form.setDepartmentName("Support");
        form.setLastName("Tanaka");
        form.setFirstName("Hanako");
        form.setEmail("hanako@example.invalid");
        form.setPhone("0311112222");
        form.setInquiryType("product");
        form.setOrderPhase("before_order");
        form.setProductName("Desk");
        form.setProductCode("DESK-001");
        form.setMessage("Question about the desk.");

        Long inquiryId = contactMapper.insertInquiry(memberId, form);

        assertEquals(1, jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM inquiries
                WHERE inquiry_id = ? AND member_id = ? AND company_name = ? AND department_name = ?
                    AND last_name = ? AND first_name = ? AND email = ? AND phone = ?
                    AND inquiry_type = ? AND order_phase = ? AND product_name = ? AND product_code = ?
                    AND message = ?
                """, Integer.class, inquiryId, memberId, "Inquiry Company", "Support", "Tanaka", "Hanako",
                "hanako@example.invalid", "0311112222", "product", "before_order", "Desk", "DESK-001",
                "Question about the desk."));
    }

    private long insertMember(String email, String lastName, String firstName, String status) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO members (
                    personal_or_corporate, last_name, first_name, last_name_kana, first_name_kana,
                    company_name, department_name, email, gender, anniversary_date, password_hash,
                    postal_code, prefecture, city, address_line, delivery_floor, has_elevator,
                    daytime_phone, member_status, withdrawn_at
                ) VALUES (
                    'personal', ?, ?, 'タナカ', 'ハナコ', 'Example Company', 'Sales', ?, 'no_answer',
                    DATE '1990-01-01', 'contact-test-hash', '1000001', 'Tokyo', 'Chiyoda', '1-1',
                    1, FALSE, '0312345678', ?, CASE WHEN ? = 'withdrawn' THEN CURRENT_TIMESTAMP ELSE NULL END
                )
                RETURNING member_id
                """, Long.class, lastName, firstName, email, status, status);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
