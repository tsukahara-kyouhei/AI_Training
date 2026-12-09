package jp.co.skig.officeorder.integration.postgres;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import jp.co.skig.officeorder.mapper.MemberMapper;
import jp.co.skig.officeorder.mapper.row.MemberColorCodeMapperRow;
import jp.co.skig.officeorder.mapper.row.MemberFavoriteProductMapperRow;
import jp.co.skig.officeorder.mapper.row.MemberProfileEditMapperRow;
import jp.co.skig.officeorder.model.member.MemberAdditionalAddressForm;
import jp.co.skig.officeorder.model.member.MemberAdditionalAddressView;
import jp.co.skig.officeorder.model.member.MemberCredential;
import jp.co.skig.officeorder.model.member.MemberProfileEditForm;
import jp.co.skig.officeorder.model.member.MemberRegisterForm;
import jp.co.skig.officeorder.model.member.MemberSessionUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class MemberMapperIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MemberMapper memberMapper;

    @DynamicPropertySource
    static void configurePostgreSql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_URL"));
        registry.add("spring.datasource.username", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_USERNAME"));
        registry.add("spring.datasource.password", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Test
    @Transactional
    void memberQueriesAndProfileWritesUseTheSqlDefinedMemberFieldsAndStatusFilters() {
        long memberId = insertMember("member-source@example.invalid", "Source", "Member", "active");
        long otherId = insertMember("member-other@example.invalid", "Other", "Member", "active");
        long withdrawnId = insertMember("member-withdrawn@example.invalid", "Former", "Member", "withdrawn");

        assertTrue(memberMapper.existsByEmail("MEMBER-SOURCE@example.invalid"));
        assertFalse(memberMapper.existsByEmail("missing@example.invalid"));
        assertFalse(memberMapper.existsByEmailForOtherMember("member-source@example.invalid", memberId));
        assertTrue(memberMapper.existsByEmailForOtherMember("member-source@example.invalid", otherId));

        MemberCredential credential = memberMapper.selectActiveCredentialByEmail("MEMBER-SOURCE@example.invalid");
        assertEquals(memberId, credential.memberId());
        assertEquals("member-source@example.invalid", credential.email());
        assertEquals("Source", credential.lastName());
        assertEquals("Member", credential.firstName());
        assertEquals("member-test-hash", credential.passwordHash());
        assertNull(memberMapper.selectActiveCredentialByEmail("member-withdrawn@example.invalid"));

        MemberSessionUser sessionUser = memberMapper.selectActiveById(memberId);
        assertEquals(memberId, sessionUser.memberId());
        assertEquals("member-source@example.invalid", sessionUser.email());
        assertNull(memberMapper.selectActiveById(withdrawnId));
        assertEquals("personal", memberMapper.selectMemberTypeById(memberId));

        MemberProfileEditMapperRow profile = memberMapper.selectProfileByMemberId(memberId);
        assertEquals("Source", profile.lastName());
        assertEquals("Member", profile.firstName());
        assertEquals("member-source@example.invalid", profile.email());
        assertEquals("1000001", profile.postalCode().trim());
        assertEquals(2, profile.deliveryFloor());
        assertEquals(Boolean.TRUE, profile.newsletterOptIn());
        assertNull(memberMapper.selectProfileByMemberId(withdrawnId));

        MemberRegisterForm registration = registrationForm("member-inserted@example.invalid");
        Long insertedMemberId = memberMapper.insertMember(registration, "stored-password-hash");
        MemberCredential inserted = memberMapper.selectActiveCredentialByEmail("member-inserted@example.invalid");
        assertEquals(insertedMemberId, inserted.memberId());
        assertEquals("stored-password-hash", inserted.passwordHash());
        assertEquals("member-inserted@example.invalid", inserted.email());

        MemberProfileEditForm profileForm = profileForm("member-updated@example.invalid");
        assertEquals(1, memberMapper.updateProfile(memberId, profileForm));
        MemberProfileEditMapperRow updatedProfile = memberMapper.selectProfileByMemberId(memberId);
        assertEquals("Updated", updatedProfile.lastName());
        assertEquals("Person", updatedProfile.firstName());
        assertEquals("member-updated@example.invalid", updatedProfile.email());
        assertEquals("2000002", updatedProfile.postalCode().trim());
        assertEquals(5, updatedProfile.deliveryFloor());
        assertEquals(Boolean.FALSE, updatedProfile.newsletterOptIn());
        assertEquals(0, memberMapper.updateProfile(withdrawnId, profileForm));

        OffsetDateTime withdrawnAt = OffsetDateTime.parse("2025-11-30T12:00:00Z");
        assertEquals(1, memberMapper.withdrawMember(memberId, withdrawnAt));
        assertNull(memberMapper.selectActiveById(memberId));
        assertEquals(withdrawnAt, jdbcTemplate.queryForObject(
                "SELECT withdrawn_at FROM members WHERE member_id = ?", OffsetDateTime.class, memberId));
        assertEquals(0, memberMapper.withdrawMember(memberId, withdrawnAt));
    }

    @Test
    @Transactional
    void additionalAddressQueriesAndWritesAreScopedToTheMemberAndPaginatedByCreationTime() {
        long memberId = insertMember("address-owner@example.invalid", "Owner", "Member", "active");
        long anotherMemberId = insertMember("address-other@example.invalid", "Other", "Member", "active");

        MemberAdditionalAddressForm firstForm = addressForm("First", "1-1");
        MemberAdditionalAddressForm secondForm = addressForm("Second", "2-2");
        assertEquals(1, memberMapper.insertAdditionalAddress(memberId, firstForm));
        assertEquals(1, memberMapper.insertAdditionalAddress(memberId, secondForm));
        Long firstAddressId = jdbcTemplate.queryForObject("""
                SELECT member_address_id FROM member_additional_addresses
                WHERE member_id = ? AND last_name = 'First'
                """, Long.class, memberId);
        Long secondAddressId = jdbcTemplate.queryForObject("""
                SELECT member_address_id FROM member_additional_addresses
                WHERE member_id = ? AND last_name = 'Second'
                """, Long.class, memberId);
        jdbcTemplate.update("UPDATE member_additional_addresses SET created_at = ? WHERE member_address_id = ?",
                OffsetDateTime.parse("2025-01-01T00:00:00Z"), firstAddressId);
        jdbcTemplate.update("UPDATE member_additional_addresses SET created_at = ? WHERE member_address_id = ?",
                OffsetDateTime.parse("2025-01-02T00:00:00Z"), secondAddressId);

        assertEquals(2L, memberMapper.countAdditionalAddresses(memberId));
        assertEquals(0L, memberMapper.countAdditionalAddresses(anotherMemberId));
        List<MemberAdditionalAddressView> firstPage = memberMapper.selectAdditionalAddresses(memberId, 1, 0);
        List<MemberAdditionalAddressView> secondPage = memberMapper.selectAdditionalAddresses(memberId, 1, 1);
        assertEquals(List.of(firstAddressId), firstPage.stream().map(MemberAdditionalAddressView::memberAddressId).toList());
        assertEquals(List.of(secondAddressId), secondPage.stream().map(MemberAdditionalAddressView::memberAddressId).toList());
        assertEquals("First", firstPage.get(0).lastName());
        assertEquals("1000001", firstPage.get(0).postalCode());

        MemberAdditionalAddressView address = memberMapper.selectAdditionalAddressById(memberId, firstAddressId);
        assertEquals(firstAddressId, address.memberAddressId());
        assertEquals(memberId, address.memberId());
        assertEquals("First", address.lastName());
        assertNull(memberMapper.selectAdditionalAddressById(anotherMemberId, firstAddressId));

        MemberAdditionalAddressForm updateForm = addressForm("Updated address", "9-9");
        assertEquals(1, memberMapper.updateAdditionalAddress(memberId, firstAddressId, updateForm));
        assertEquals("Updated address", memberMapper.selectAdditionalAddressById(memberId, firstAddressId).lastName());
        assertEquals(0, memberMapper.updateAdditionalAddress(anotherMemberId, firstAddressId, updateForm));
        assertEquals(1, memberMapper.deleteAdditionalAddress(memberId, secondAddressId));
        assertEquals(0, memberMapper.deleteAdditionalAddress(memberId, secondAddressId));
        assertEquals(1L, memberMapper.countAdditionalAddresses(memberId));
    }

    @Test
    @Transactional
    void favoriteQueriesAggregateCurrentProductsAndFavoriteWritesAreMemberScoped() {
        long memberId = insertMember("favorite-owner@example.invalid", "Favorite", "Owner", "active");
        OffsetDateTime now = OffsetDateTime.parse("2025-10-10T12:00:00Z");
        long firstProduct = insertProduct("Favorite first", now.minusYears(1), null);
        long newestProduct = insertProduct("Favorite newest", now.minusYears(1), null);
        long endedProduct = insertProduct("Favorite ended", now.minusYears(2), now.minusDays(1));
        insertVariant(firstProduct, "favorite-first-a", "Oak", "#220001", 100, 4, 0);
        insertVariant(firstProduct, "favorite-first-b", "Black", "#220002", 250, 9, 1);
        insertVariant(newestProduct, "favorite-newest", "White", "#220003", 800, 3, 2);
        insertVariant(endedProduct, "favorite-ended", "Red", "#220004", 10, 10, 3);

        assertFalse(memberMapper.existsFavorite(memberId, firstProduct));
        assertEquals(1, memberMapper.insertFavorite(memberId, firstProduct));
        assertEquals(1, memberMapper.insertFavorite(memberId, newestProduct));
        assertEquals(1, memberMapper.insertFavorite(memberId, endedProduct));
        assertTrue(memberMapper.existsFavorite(memberId, firstProduct));
        assertFalse(memberMapper.existsFavorite(memberId + 9999, firstProduct));
        jdbcTemplate.update("UPDATE member_favorites SET created_at = ? WHERE member_id = ? AND product_id = ?",
                OffsetDateTime.parse("2025-10-01T00:00:00Z"), memberId, firstProduct);
        jdbcTemplate.update("UPDATE member_favorites SET created_at = ? WHERE member_id = ? AND product_id = ?",
                OffsetDateTime.parse("2025-10-02T00:00:00Z"), memberId, newestProduct);

        assertEquals(2L, memberMapper.countFavorites(memberId, now));
        List<MemberFavoriteProductMapperRow> favorites = memberMapper.selectFavorites(memberId, 1, 0, now);
        assertEquals(1, favorites.size());
        assertEquals(newestProduct, favorites.get(0).productId());
        assertEquals("Favorite newest", favorites.get(0).productName());
        assertEquals(new BigDecimal("800"), favorites.get(0).minPrice());
        assertEquals(3, favorites.get(0).maxStock());
        assertEquals("favorite-newest", favorites.get(0).productCode());
        List<MemberFavoriteProductMapperRow> olderFavorite = memberMapper.selectFavorites(memberId, 1, 1, now);
        assertEquals(firstProduct, olderFavorite.get(0).productId());
        assertEquals(new BigDecimal("100"), olderFavorite.get(0).minPrice());
        assertEquals(9, olderFavorite.get(0).maxStock());
        assertEquals("favorite-first-a", olderFavorite.get(0).productCode());

        List<MemberColorCodeMapperRow> colors = memberMapper.selectFavoriteColorCodes(List.of(firstProduct));
        assertEquals(List.of("#220001", "#220002"), colors.stream().map(MemberColorCodeMapperRow::colorCode).toList());
        assertEquals(List.of(0, 1), colors.stream().map(MemberColorCodeMapperRow::sortOrder).toList());

        assertEquals(1, memberMapper.deleteFavorite(memberId, firstProduct));
        assertFalse(memberMapper.existsFavorite(memberId, firstProduct));
        assertEquals(0, memberMapper.deleteFavorite(memberId, firstProduct));
    }

    private long insertMember(String email, String lastName, String firstName, String status) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO members (
                    personal_or_corporate, last_name, first_name, last_name_kana, first_name_kana,
                    company_name, department_name, email, gender, anniversary_date, password_hash,
                    newsletter_opt_in, postal_code, prefecture, city, address_line, delivery_floor,
                    has_elevator, daytime_phone, member_status, withdrawn_at
                ) VALUES (
                    'personal', ?, ?, 'タナカ', 'ハナコ', 'Member Company', 'Department', ?, 'no_answer',
                    DATE '1990-01-01', 'member-test-hash', TRUE, '1000001', 'Tokyo', 'Chiyoda',
                    '1-1', 2, TRUE, '0312345678', ?,
                    CASE WHEN ? = 'withdrawn' THEN CURRENT_TIMESTAMP ELSE NULL END
                )
                RETURNING member_id
                """, Long.class, lastName, firstName, email, status, status);
    }

    private MemberRegisterForm registrationForm(String email) {
        MemberRegisterForm form = new MemberRegisterForm();
        form.setLastName("Registered");
        form.setFirstName("Member");
        form.setLastNameKana("トウロク");
        form.setFirstNameKana("メンバー");
        form.setEmail(email);
        form.setGender("female");
        form.setAnniversaryDate(LocalDate.of(1995, 5, 6));
        form.setNewsletterOptIn(Boolean.FALSE);
        form.setPostalCodePart1("150");
        form.setPostalCodePart2("0001");
        form.setPrefecture("Tokyo");
        form.setCity("Shibuya");
        form.setAddressLine("2-2");
        form.setDeliveryFloor("3");
        form.setHasElevator(Boolean.TRUE);
        form.setDaytimePhone("0312345678");
        form.setFax("0312345679");
        return form;
    }

    private MemberProfileEditForm profileForm(String email) {
        MemberProfileEditForm form = new MemberProfileEditForm();
        form.setLastName("Updated");
        form.setFirstName("Person");
        form.setLastNameKana("コウシン");
        form.setFirstNameKana("ヒト");
        form.setCompanyName("Updated Company");
        form.setDepartmentName("Updated Department");
        form.setEmail(email);
        form.setGender("female");
        form.setAnniversaryDate(LocalDate.of(1985, 4, 3));
        form.setNewsletterOptIn(Boolean.FALSE);
        form.setPostalCodePart1("200");
        form.setPostalCodePart2("0002");
        form.setPrefecture("Osaka");
        form.setCity("Osaka");
        form.setAddressLine("5-5");
        form.setDeliveryFloor("5");
        form.setHasElevator(Boolean.FALSE);
        form.setDaytimePhone("0612345678");
        form.setFax("0612345679");
        return form;
    }

    private MemberAdditionalAddressForm addressForm(String lastName, String addressLine) {
        MemberAdditionalAddressForm form = new MemberAdditionalAddressForm();
        form.setLastName(lastName);
        form.setFirstName("Recipient");
        form.setLastNameKana("オトドケ");
        form.setFirstNameKana("サキ");
        form.setCompanyName("Delivery Company");
        form.setDepartmentName("Logistics");
        form.setPostalCodePart1("100");
        form.setPostalCodePart2("0001");
        form.setPrefecture("Tokyo");
        form.setCity("Chiyoda");
        form.setAddressLine(addressLine);
        form.setDeliveryFloor("4");
        form.setHasElevator(Boolean.TRUE);
        form.setDaytimePhone("0312345678");
        form.setFax("0312345679");
        return form;
    }

    private long insertProduct(String name, OffsetDateTime startsAt, OffsetDateTime endsAt) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO products (product_name, category_id, sale_start_at, sale_end_at)
                VALUES (?, 'desk', ?, ?)
                RETURNING product_id
                """, Long.class, name, startsAt, endsAt);
    }

    private void insertVariant(long productId, String code, String colorName, String colorCode,
                               int unitPrice, int stockQuantity, int sortOrder) {
        long colorId = jdbcTemplate.queryForObject("""
                INSERT INTO colors (color_name, color_code, sort_order) VALUES (?, ?, ?) RETURNING color_id
                """, Long.class, colorName, colorCode, sortOrder);
        jdbcTemplate.update("""
                INSERT INTO product_variants (product_id, product_code, color_id, unit_price, stock_quantity)
                VALUES (?, ?, ?, ?, ?)
                """, productId, code, colorId, unitPrice, stockQuantity);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
