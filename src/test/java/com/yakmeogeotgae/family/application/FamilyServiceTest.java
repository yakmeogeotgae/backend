package com.yakmeogeotgae.family.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceTest {

    private final FamilyService familyService;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers({"58:AC-1", "R-FAMILY-1"})
    @Test
    void 가족을_만들면_정리한_이름의_가족이_남고_만든_회원이_구성원이자_가족장이다() {
        Long memberId = saveMember();

        Family created = familyService.createFamily(memberId, NewFamily.from("  우리   가족  "));

        assertThat(familyRepository.findAll()).singleElement().satisfies(family -> {
            assertThat(family.getId()).isEqualTo(created.getId());
            assertThat(family.getName().value()).isEqualTo("우리 가족");
            assertThat(family.isLeader(memberId)).isTrue();
        });
        assertThat(findMemberIds(created.getId())).containsExactly(memberId);
    }

    @Covers({"58:AC-3", "R-FAMILY-6"})
    @Test
    void 이름이_규칙에_맞지_않으면_거절하고_가족이_남지_않는다() {
        Long memberId = saveMember();

        assertThatThrownBy(() -> familyService.createFamily(memberId, NewFamily.from("   ")))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED)
            );
        assertThat(familyRepository.count()).isZero();
    }

    @Covers("58:AC-6")
    @Test
    void 내_가족이나_다른_회원의_가족과_같은_이름으로도_새_가족을_만든다() {
        Long memberId = saveMember();
        Family mine = createFamily(memberId, "우리 가족");
        Family others = createFamily(saveMember(), "우리 가족");

        Family another = createFamily(memberId, "우리 가족");

        assertThat(List.of(mine.getId(), others.getId(), another.getId())).doesNotHaveDuplicates();
        assertThat(familyRepository.count()).isEqualTo(3);
    }

    @Covers({"58:AC-7", "58:AC-8"})
    @Test
    void 여러_가족에_속한_회원은_속한_가족을_모두_보고_자기가_만든_가족에서만_가족장이다() {
        Long memberId = saveMember();
        Family mine = createFamily(memberId, "우리 가족");
        Family secondMine = createFamily(memberId, "할머니 댁");
        Family joined = createFamily(saveMember(), "본가");
        FamilyMemberRows.insert(jdbcTemplate, joined.getId(), memberId);

        List<Family> families = familyService.findFamilies(memberId);

        assertThat(families).extracting(Family::getId, family -> family.isLeader(memberId))
            .containsExactlyInAnyOrder(
                tuple(mine.getId(), true),
                tuple(secondMine.getId(), true),
                tuple(joined.getId(), false)
            );
    }

    @Covers("58:AC-9")
    @Test
    void 구성원이_아닌_가족과_삭제된_가족과_구성원_기록이_삭제된_가족은_목록에_없다() {
        Long memberId = saveMember();
        Family mine = createFamily(memberId, "우리 가족");
        createFamily(saveMember(), "남의 가족");
        Family deleted = createFamily(memberId, "삭제한 가족");
        deleted.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(deleted);
        Family removed = createFamily(saveMember(), "내보내진 가족");
        FamilyMemberRows.insert(jdbcTemplate, removed.getId(), memberId);
        FamilyMemberRows.delete(jdbcTemplate, removed.getId(), memberId);

        List<Family> families = familyService.findFamilies(memberId);

        assertThat(families).extracting(Family::getId)
            .containsExactly(mine.getId());
    }

    @Covers("58:AC-10")
    @Test
    void 속한_가족이_없는_회원의_목록은_비어_있다() {
        createFamily(saveMember(), "남의 가족");

        assertThat(familyService.findFamilies(saveMember())).isEmpty();
    }

    private Family createFamily(Long memberId, String name) {
        return familyService.createFamily(memberId, NewFamily.from(name));
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

    private List<Long> findMemberIds(Long familyId) {
        return jdbcTemplate.queryForList(
            "SELECT member_id FROM family_member WHERE family_id = ?",
            Long.class,
            familyId
        );
    }

}
