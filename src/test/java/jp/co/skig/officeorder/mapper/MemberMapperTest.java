package jp.co.skig.officeorder.mapper;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Db2MapperTest
class MemberMapperTest {

    private static final ZoneOffset JST = ZoneOffset.ofHours(9);

    @Autowired
    private MemberMapper memberMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void insertMember_andSelectQueries_shouldPersistAndLoadActiveMember() {
        String email = uniqueEmail("register-corp");
        MemberRegisterForm form = buildRegisterForm(
                "corporate",
                "山田",
                "太郎",
                "ヤマダ",
                "タロウ",
                "株式会社テストオフィス",
                "総務部",
                email,
                "male",
                LocalDate.of(1990, 4, 1),
                true,
                "100",
                "0001",
                "東京都",
                "千代田区",
                "千代田1-1",
                "5",
                true,
                "0312345678",
                "0312345679");

        Long memberId = memberMapper.insertMember(form, "{bcrypt}hashed-password-1");

        assertNotNull(memberId);
        assertTrue(memberId > 0);
        assertEquals("corporate", memberMapper.selectMemberTypeById(memberId));

        // 大文字・小文字を区別しないメール検索（LOWER(email)）
        MemberCredential credential = memberMapper.selectActiveCredentialByEmail(email.toUpperCase(Locale.ROOT));
        assertNotNull(credential);
        assertEquals(memberId, credential.memberId());
        assertEquals(email, credential.email());
        assertEquals("山田", credential.lastName());
        assertEquals("太郎", credential.firstName());
        assertEquals("{bcrypt}hashed-password-1", credential.passwordHash());

        MemberSessionUser sessionUser = memberMapper.selectActiveById(memberId);
        assertNotNull(sessionUser);
        assertEquals(memberId, sessionUser.memberId());
        assertEquals(email, sessionUser.email());
        assertEquals("山田", sessionUser.lastName());
        assertEquals("太郎", sessionUser.firstName());

        MemberProfileEditMapperRow profile = memberMapper.selectProfileByMemberId(memberId);
        assertNotNull(profile);
        assertEquals("corporate", profile.personalOrCorporate());
        assertEquals("山田", profile.lastName());
        assertEquals("太郎", profile.firstName());
        assertEquals("ヤマダ", profile.lastNameKana());
        assertEquals("タロウ", profile.firstNameKana());
        assertEquals("株式会社テストオフィス", profile.companyName());
        assertEquals("総務部", profile.departmentName());
        assertEquals(email, profile.email());
        assertEquals("male", profile.gender());
        assertEquals(LocalDate.of(1990, 4, 1), profile.anniversaryDate());
        assertTrue(profile.newsletterOptIn());
        assertEquals("1000001", profile.postalCode());
        assertEquals("東京都", profile.prefecture());
        assertEquals("千代田区", profile.city());
        assertEquals("千代田1-1", profile.addressLine());
        assertEquals(5, profile.deliveryFloor());
        assertTrue(profile.hasElevator());
        assertEquals("0312345678", profile.daytimePhone());
        assertEquals("0312345679", profile.fax());
    }

    @Test
    void existsByEmail_andExistsByEmailForOtherMember_shouldCheckCaseInsensitivelyViaSysdummy1() {
        String email1 = uniqueEmail("exists-one");
        String email2 = uniqueEmail("exists-two");
        Long memberId1 = insertSimpleMember(email1, "佐藤", "花子");
        Long memberId2 = insertSimpleMember(email2, "鈴木", "一郎");

        assertTrue(Boolean.TRUE.equals(memberMapper.existsByEmail(email1)));
        assertTrue(Boolean.TRUE.equals(memberMapper.existsByEmail(email1.toUpperCase(Locale.ROOT))));
        assertFalse(Boolean.TRUE.equals(memberMapper.existsByEmail(uniqueEmail("exists-missing"))));

        // 自分自身のメールアドレスは重複扱いにならない
        assertFalse(Boolean.TRUE.equals(memberMapper.existsByEmailForOtherMember(email1, memberId1)));
        assertFalse(Boolean.TRUE
                .equals(memberMapper.existsByEmailForOtherMember(email1.toUpperCase(Locale.ROOT), memberId1)));
        // 別会員のメールアドレスは重複扱いになる
        assertTrue(Boolean.TRUE.equals(memberMapper.existsByEmailForOtherMember(email1, memberId2)));
        assertTrue(Boolean.TRUE
                .equals(memberMapper.existsByEmailForOtherMember(email1.toUpperCase(Locale.ROOT), memberId2)));
        assertFalse(
                Boolean.TRUE.equals(memberMapper.existsByEmailForOtherMember(uniqueEmail("other-missing"), memberId2)));
    }

    @Test
    void updateProfile_andWithdrawMember_shouldUpdateActiveMemberAndBlockAfterWithdrawal() {
        String initialEmail = uniqueEmail("profile-before");
        String updatedEmail = uniqueEmail("profile-after");
        Long memberId = insertSimpleMember(initialEmail, "高橋", "健太");

        MemberProfileEditForm editForm = new MemberProfileEditForm();
        editForm.setPersonalOrCorporate("corporate");
        editForm.setLastName("高橋更新");
        editForm.setFirstName("健太更新");
        editForm.setLastNameKana("タカハシ");
        editForm.setFirstNameKana("ケンタ");
        editForm.setCompanyName("更新後株式会社");
        editForm.setDepartmentName("企画部");
        editForm.setEmail(updatedEmail);
        editForm.setGender("no_answer");
        editForm.setAnniversaryDate(LocalDate.of(1988, 12, 24));
        editForm.setNewsletterOptIn(false);
        editForm.setPostalCodePart1("150");
        editForm.setPostalCodePart2("0002");
        editForm.setPrefecture("東京都");
        editForm.setCity("渋谷区");
        editForm.setAddressLine("渋谷2-2-2");
        editForm.setDeliveryFloor("8");
        editForm.setHasElevator(false);
        editForm.setDaytimePhone("0398765432");
        editForm.setFax("0398765433");

        assertEquals(1, memberMapper.updateProfile(memberId, editForm));

        MemberProfileEditMapperRow updated = memberMapper.selectProfileByMemberId(memberId);
        assertNotNull(updated);
        assertEquals("corporate", updated.personalOrCorporate());
        assertEquals("高橋更新", updated.lastName());
        assertEquals("健太更新", updated.firstName());
        assertEquals("更新後株式会社", updated.companyName());
        assertEquals("企画部", updated.departmentName());
        assertEquals(updatedEmail, updated.email());
        assertEquals("no_answer", updated.gender());
        assertEquals(LocalDate.of(1988, 12, 24), updated.anniversaryDate());
        assertFalse(updated.newsletterOptIn());
        assertEquals("1500002", updated.postalCode());
        assertEquals("渋谷区", updated.city());
        assertEquals(8, updated.deliveryFloor());
        assertFalse(updated.hasElevator());
        assertEquals("0398765432", updated.daytimePhone());
        assertEquals("0398765433", updated.fax());

        // 退会処理
        OffsetDateTime withdrawnAt = OffsetDateTime.of(2026, 12, 8, 15, 0, 0, 0, JST);
        assertEquals(1, memberMapper.withdrawMember(memberId, withdrawnAt));

        // 退会後は active 前提の取得がすべて null
        assertNull(memberMapper.selectActiveCredentialByEmail(updatedEmail));
        assertNull(memberMapper.selectActiveById(memberId));
        assertNull(memberMapper.selectProfileByMemberId(memberId));
        // selectMemberTypeById は status 条件なしのため取得可能
        assertEquals("corporate", memberMapper.selectMemberTypeById(memberId));

        // 退会済み会員への再更新・再退会は 0 件
        assertEquals(0, memberMapper.updateProfile(memberId, editForm));
        assertEquals(0, memberMapper.withdrawMember(memberId, withdrawnAt.plusMinutes(5)));

        Map<String, Object> saved = jdbcTemplate.queryForMap(
                "SELECT member_status, withdrawn_at FROM members WHERE member_id = ?",
                memberId);
        assertEquals("withdrawn", saved.get("member_status"));
        assertNotNull(saved.get("withdrawn_at"));
    }

    @Test
    void additionalAddresses_shouldSupportCrudAndPaginationIsolatedByMember() {
        Long memberId = insertSimpleMember(uniqueEmail("addr-owner"), "伊藤", "美咲");
        Long otherMemberId = insertSimpleMember(uniqueEmail("addr-other"), "渡辺", "直樹");

        assertEquals(1,
                memberMapper.insertAdditionalAddress(memberId, buildAddressForm("第一", "宛先", "100", "0001", "2", true)));
        assertEquals(1, memberMapper.insertAdditionalAddress(memberId,
                buildAddressForm("第二", "宛先", "100", "0002", "4", false)));
        assertEquals(1,
                memberMapper.insertAdditionalAddress(memberId, buildAddressForm("第三", "宛先", "100", "0003", "6", true)));
        assertEquals(1, memberMapper.insertAdditionalAddress(otherMemberId,
                buildAddressForm("他会員", "宛先", "200", "0001", "1", true)));

        // created_at の順序を明確にしてページング検証を決定論的にする
        List<Long> ownerAddressIds = jdbcTemplate.queryForList(
                "SELECT member_address_id FROM member_additional_addresses WHERE member_id = ? ORDER BY member_address_id ASC",
                Long.class,
                memberId);
        assertEquals(3, ownerAddressIds.size());
        OffsetDateTime base = OffsetDateTime.of(2026, 12, 8, 10, 0, 0, 0, JST);
        updateAdditionalAddressCreatedAt(ownerAddressIds.get(0), base.minusHours(3));
        updateAdditionalAddressCreatedAt(ownerAddressIds.get(1), base.minusHours(2));
        updateAdditionalAddressCreatedAt(ownerAddressIds.get(2), base.minusHours(1));

        assertEquals(3L, memberMapper.countAdditionalAddresses(memberId));
        assertEquals(1L, memberMapper.countAdditionalAddresses(otherMemberId));

        // 1ページ目（offset=0, limit=2、created_at ASC）
        List<MemberAdditionalAddressView> page1 = memberMapper.selectAdditionalAddresses(memberId, 2, 0);
        assertEquals(2, page1.size());
        assertEquals("第一", page1.get(0).lastName());
        assertEquals("1000001", page1.get(0).postalCode());
        assertEquals(2, page1.get(0).deliveryFloor());
        assertTrue(page1.get(0).hasElevator());
        assertNotNull(page1.get(0).createdAt());

        assertEquals("第二", page1.get(1).lastName());
        assertEquals(4, page1.get(1).deliveryFloor());
        assertFalse(page1.get(1).hasElevator());

        // 2ページ目（offset=2, limit=2）
        List<MemberAdditionalAddressView> page2 = memberMapper.selectAdditionalAddresses(memberId, 2, 2);
        assertEquals(1, page2.size());
        assertEquals("第三", page2.get(0).lastName());

        // 1件取得と他会員からの遮断
        Long targetAddressId = ownerAddressIds.get(1);
        MemberAdditionalAddressView byId = memberMapper.selectAdditionalAddressById(memberId, targetAddressId);
        assertNotNull(byId);
        assertEquals(targetAddressId, byId.memberAddressId());
        assertEquals("第二", byId.lastName());
        assertNull(memberMapper.selectAdditionalAddressById(otherMemberId, targetAddressId));

        // 更新（他会員IDでは 0 件、本人なら 1 件）
        MemberAdditionalAddressForm updateForm = buildAddressForm("第二更新", "太郎", "530", "0001", "10", true);
        updateForm.setCompanyName("大阪支社株式会社");
        updateForm.setDepartmentName("営業二課");
        updateForm.setPrefecture("大阪府");
        updateForm.setCity("大阪市北区");
        updateForm.setAddressLine("梅田1-1-1");
        updateForm.setDaytimePhone("0612345678");
        updateForm.setFax("0612345679");

        assertEquals(0, memberMapper.updateAdditionalAddress(otherMemberId, targetAddressId, updateForm));
        assertEquals(1, memberMapper.updateAdditionalAddress(memberId, targetAddressId, updateForm));

        MemberAdditionalAddressView updatedView = memberMapper.selectAdditionalAddressById(memberId, targetAddressId);
        assertNotNull(updatedView);
        assertEquals("第二更新", updatedView.lastName());
        assertEquals("大阪支社株式会社", updatedView.companyName());
        assertEquals("5300001", updatedView.postalCode());
        assertEquals("大阪府", updatedView.prefecture());
        assertEquals(10, updatedView.deliveryFloor());
        assertTrue(updatedView.hasElevator());
        assertEquals("0612345679", updatedView.fax());

        // 削除（他会員IDでは 0 件、本人なら 1 件）
        assertEquals(0, memberMapper.deleteAdditionalAddress(otherMemberId, targetAddressId));
        assertEquals(1, memberMapper.deleteAdditionalAddress(memberId, targetAddressId));
        assertEquals(2L, memberMapper.countAdditionalAddresses(memberId));
        assertNull(memberMapper.selectAdditionalAddressById(memberId, targetAddressId));
    }

    @Test
    void favorites_shouldSupportInsertExistsDelete() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        Long memberId = insertSimpleMember(uniqueEmail("fav-crud"), "小林", "誠");
        Long productId = insertProduct("お気に入りCRUD商品", now.minusDays(5), null);

        assertFalse(Boolean.TRUE.equals(memberMapper.existsFavorite(memberId, productId)));

        assertEquals(1, memberMapper.insertFavorite(memberId, productId));
        assertTrue(Boolean.TRUE.equals(memberMapper.existsFavorite(memberId, productId)));

        assertEquals(1, memberMapper.deleteFavorite(memberId, productId));
        assertFalse(Boolean.TRUE.equals(memberMapper.existsFavorite(memberId, productId)));
        assertEquals(0, memberMapper.deleteFavorite(memberId, productId));
    }

    @Test
    void countFavorites_andSelectFavorites_shouldFilterOnSaleAggregateVariantsAndPaginate() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        Long memberId = insertSimpleMember(uniqueEmail("fav-list"), "加藤", "優子");

        Long color1 = insertColor("お気に入り色1", uniqueColorCode(), 1);
        Long color2 = insertColor("お気に入り色2", uniqueColorCode(), 2);

        // 販売中商品3件
        Long productOld = insertProduct("古いお気に入りデスク", now.minusDays(20), null);
        Long productMid = insertProduct("中間のお気に入りチェア", now.minusDays(10), now.plusDays(10));
        Long productNew = insertProduct("最新のお気に入り収納", now.minusDays(5), null);

        // 販売期間外2件（除外されるべき）
        Long futureProduct = insertProduct("未発売お気に入り", now.plusMinutes(1), null);
        Long endedProduct = insertProduct("販売終了お気に入り", now.minusDays(20), now);

        // バリアント設定（productNew は2色持たせて MIN(price)/MAX(stock)/MIN(code) を検証）
        String oldCode = uniqueCode("OLD");
        String midCode = uniqueCode("MID");
        String newCodeA = "AAA-" + uniqueShortId();
        String newCodeB = "ZZZ-" + uniqueShortId();

        insertVariant(productOld, oldCode, color1, new BigDecimal("18000"), 4);
        insertVariant(productMid, midCode, color1, new BigDecimal("12500"), 9);
        insertVariant(productNew, newCodeB, color1, new BigDecimal("25000"), 3);
        insertVariant(productNew, newCodeA, color2, new BigDecimal("19800"), 15);
        insertVariant(futureProduct, uniqueCode("FUT"), color1, new BigDecimal("10000"), 5);
        insertVariant(endedProduct, uniqueCode("END"), color1, new BigDecimal("10000"), 5);

        memberMapper.insertFavorite(memberId, productOld);
        memberMapper.insertFavorite(memberId, productMid);
        memberMapper.insertFavorite(memberId, productNew);
        memberMapper.insertFavorite(memberId, futureProduct);
        memberMapper.insertFavorite(memberId, endedProduct);

        // 登録日時の順序を明示（productNew -> productMid -> productOld）
        updateFavoriteCreatedAt(memberId, productOld, now.minusHours(3));
        updateFavoriteCreatedAt(memberId, productMid, now.minusHours(2));
        updateFavoriteCreatedAt(memberId, productNew, now.minusHours(1));

        // 販売中の3件のみカウントされる
        assertEquals(3L, memberMapper.countFavorites(memberId, now));

        // 1ページ目（offset=0, limit=2）
        List<MemberFavoriteProductMapperRow> page1 = memberMapper.selectFavorites(memberId, 2, 0, now);
        assertEquals(2, page1.size());

        MemberFavoriteProductMapperRow first = page1.get(0);
        assertEquals(productNew, first.productId());
        assertEquals("最新のお気に入り収納", first.productName());
        assertEquals(0, new BigDecimal("19800").compareTo(first.minPrice()));
        assertEquals(15, first.maxStock());
        assertEquals(newCodeA, first.productCode());

        MemberFavoriteProductMapperRow second = page1.get(1);
        assertEquals(productMid, second.productId());
        assertEquals("中間のお気に入りチェア", second.productName());
        assertEquals(0, new BigDecimal("12500").compareTo(second.minPrice()));
        assertEquals(9, second.maxStock());
        assertEquals(midCode, second.productCode());

        // 2ページ目（offset=2, limit=2）
        List<MemberFavoriteProductMapperRow> page2 = memberMapper.selectFavorites(memberId, 2, 2, now);
        assertEquals(1, page2.size());
        assertEquals(productOld, page2.get(0).productId());
    }

    @Test
    void selectFavoriteColorCodes_shouldReturnColorsOrderedByProductIdAndSortOrder() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);

        String codeLow = uniqueColorCode();
        String codeHigh = uniqueColorCode();
        Long colorHighSort = insertColor("後順カラー", codeHigh, 20);
        Long colorLowSort = insertColor("先順カラー", codeLow, 10);

        Long product1 = insertProduct("カラー検証商品1", now.minusDays(5), null);
        Long product2 = insertProduct("カラー検証商品2", now.minusDays(5), null);

        insertVariant(product1, uniqueCode("C1H"), colorHighSort, new BigDecimal("10000"), 5);
        insertVariant(product1, uniqueCode("C1L"), colorLowSort, new BigDecimal("10000"), 5);
        insertVariant(product2, uniqueCode("C2H"), colorHighSort, new BigDecimal("12000"), 3);

        List<MemberColorCodeMapperRow> actual = memberMapper.selectFavoriteColorCodes(List.of(product2, product1));

        assertEquals(3, actual.size());
        assertEquals(product1, actual.get(0).productId());
        assertEquals(codeLow, actual.get(0).colorCode());
        assertEquals(10, actual.get(0).sortOrder());

        assertEquals(product1, actual.get(1).productId());
        assertEquals(codeHigh, actual.get(1).colorCode());
        assertEquals(20, actual.get(1).sortOrder());

        assertEquals(product2, actual.get(2).productId());
        assertEquals(codeHigh, actual.get(2).colorCode());
        assertEquals(20, actual.get(2).sortOrder());
    }

    private Long insertSimpleMember(String email, String lastName, String firstName) {
        MemberRegisterForm form = buildRegisterForm(
                "personal",
                lastName,
                firstName,
                "テスト",
                "タロウ",
                null,
                null,
                email,
                "no_answer",
                LocalDate.of(1995, 5, 10),
                false,
                "100",
                "0001",
                "東京都",
                "千代田区",
                "千代田1-1",
                "1",
                true,
                "0312345678",
                null);
        return memberMapper.insertMember(form, "{bcrypt}dummy-hash");
    }

    private MemberRegisterForm buildRegisterForm(
            String personalOrCorporate,
            String lastName,
            String firstName,
            String lastNameKana,
            String firstNameKana,
            String companyName,
            String departmentName,
            String email,
            String gender,
            LocalDate anniversaryDate,
            boolean newsletterOptIn,
            String postalCodePart1,
            String postalCodePart2,
            String prefecture,
            String city,
            String addressLine,
            String deliveryFloor,
            boolean hasElevator,
            String daytimePhone,
            String fax) {
        MemberRegisterForm form = new MemberRegisterForm();
        form.setPersonalOrCorporate(personalOrCorporate);
        form.setLastName(lastName);
        form.setFirstName(firstName);
        form.setLastNameKana(lastNameKana);
        form.setFirstNameKana(firstNameKana);
        form.setCompanyName(companyName);
        form.setDepartmentName(departmentName);
        form.setEmail(email);
        form.setGender(gender);
        form.setAnniversaryDate(anniversaryDate);
        form.setPassword("Password123!");
        form.setNewsletterOptIn(newsletterOptIn);
        form.setPostalCodePart1(postalCodePart1);
        form.setPostalCodePart2(postalCodePart2);
        form.setPrefecture(prefecture);
        form.setCity(city);
        form.setAddressLine(addressLine);
        form.setDeliveryFloor(deliveryFloor);
        form.setHasElevator(hasElevator);
        form.setDaytimePhone(daytimePhone);
        form.setFax(fax);
        return form;
    }

    private MemberAdditionalAddressForm buildAddressForm(
            String lastName,
            String firstName,
            String postalCodePart1,
            String postalCodePart2,
            String deliveryFloor,
            boolean hasElevator) {
        MemberAdditionalAddressForm form = new MemberAdditionalAddressForm();
        form.setLastName(lastName);
        form.setFirstName(firstName);
        form.setLastNameKana("テスト");
        form.setFirstNameKana("アテサキ");
        form.setCompanyName(null);
        form.setDepartmentName(null);
        form.setPostalCodePart1(postalCodePart1);
        form.setPostalCodePart2(postalCodePart2);
        form.setPrefecture("東京都");
        form.setCity("港区");
        form.setAddressLine("芝公園1-1");
        form.setDeliveryFloor(deliveryFloor);
        form.setHasElevator(hasElevator);
        form.setDaytimePhone("0311112222");
        form.setFax(null);
        return form;
    }

    private void updateAdditionalAddressCreatedAt(Long memberAddressId, OffsetDateTime createdAt) {
        jdbcTemplate.update(
                "UPDATE member_additional_addresses SET created_at = ? WHERE member_address_id = ?",
                new SqlParameterValue(Types.TIMESTAMP, Timestamp.from(createdAt.toInstant())),
                new SqlParameterValue(Types.BIGINT, memberAddressId));
    }

    private void updateFavoriteCreatedAt(Long memberId, Long productId, OffsetDateTime createdAt) {
        jdbcTemplate.update(
                "UPDATE member_favorites SET created_at = ? WHERE member_id = ? AND product_id = ?",
                new SqlParameterValue(Types.TIMESTAMP, Timestamp.from(createdAt.toInstant())),
                new SqlParameterValue(Types.BIGINT, memberId),
                new SqlParameterValue(Types.BIGINT, productId));
    }

    private Long insertColor(String prefix, String colorCode, int sortOrder) {
        String name = prefix + "_" + uniqueShortId();
        String sql = """
                SELECT color_id
                FROM FINAL TABLE (
                    INSERT INTO colors (
                        color_name,
                        color_code,
                        swatch_type,
                        sort_order,
                        is_active
                    ) VALUES (?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, name),
                new SqlParameterValue(Types.CHAR, colorCode),
                new SqlParameterValue(Types.VARCHAR, "solid"),
                new SqlParameterValue(Types.INTEGER, sortOrder),
                new SqlParameterValue(Types.BOOLEAN, true));
    }

    private Long insertProduct(String productName, OffsetDateTime saleStartAt, OffsetDateTime saleEndAt) {
        String sql = """
                SELECT product_id
                FROM FINAL TABLE (
                    INSERT INTO products (
                        product_name,
                        category_id,
                        description,
                        assembly_available,
                        assembly_fee,
                        has_variation,
                        variation_group_id,
                        variation_name,
                        sale_start_at,
                        sale_end_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, productName),
                new SqlParameterValue(Types.VARCHAR, "desk"),
                new SqlParameterValue(Types.VARCHAR, "会員テスト用商品"),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.DECIMAL, BigDecimal.ZERO),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.BIGINT, null),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.TIMESTAMP, Timestamp.from(saleStartAt.toInstant())),
                new SqlParameterValue(Types.TIMESTAMP,
                        saleEndAt == null ? null : Timestamp.from(saleEndAt.toInstant())));
    }

    private void insertVariant(
            Long productId,
            String productCode,
            Long colorId,
            BigDecimal unitPrice,
            int stockQuantity) {
        String sql = """
                INSERT INTO product_variants (
                    product_id,
                    product_code,
                    color_id,
                    unit_price,
                    stock_quantity
                ) VALUES (?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.BIGINT, productId),
                new SqlParameterValue(Types.VARCHAR, productCode),
                new SqlParameterValue(Types.BIGINT, colorId),
                new SqlParameterValue(Types.DECIMAL, unitPrice),
                new SqlParameterValue(Types.INTEGER, stockQuantity));
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }

    private static String uniqueCode(String prefix) {
        return prefix + "-" + uniqueShortId();
    }

    private static String uniqueColorCode() {
        return "#" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
    }

    private static String uniqueShortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }
}