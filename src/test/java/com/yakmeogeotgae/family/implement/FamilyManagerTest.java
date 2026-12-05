package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyManagerTest {

    private final FamilyManager familyManager;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers({"58:AC-1", "R-FAMILY-1"})
    @Test
    void 가족을_만들면_정리한_이름의_가족이_남고_만든_회원이_구성원이자_가족장이다() {
        var memberId = saveMember();

        var created = familyManager.create(memberId, "  우리   가족  ");

        assertThat(familyRepository.findAll()).singleElement().satisfies(family -> {
            assertThat(family.getId()).isEqualTo(created.getId());
            assertThat(family.getName().value()).isEqualTo("우리 가족");
            assertThat(family.isLeader(memberId)).isTrue();
        });
        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.getFamilyId()).isEqualTo(created.getId());
            assertThat(saved.getMemberId()).isEqualTo(memberId);
        });
    }

    @Covers("58:AC-6")
    @Test
    void 같은_이름의_가족이_있어도_새_가족을_만든다() {
        var memberId = saveMember();
        var first = familyManager.create(memberId, "우리 가족");

        var second = familyManager.create(memberId, "우리 가족");

        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(familyRepository.count()).isEqualTo(2);
    }

    @Covers("61:AC-5")
    @Test
    void 다른_가족의_구성원인_회원도_참여하면_그_가족의_구성원이_된다() {
        var memberId = saveMember();
        var otherFamilyId = saveFamily();
        FamilyMemberRows.insert(jdbcTemplate, otherFamilyId, memberId);
        var familyId = saveFamily();

        familyManager.join(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).extracting(FamilyMember::getFamilyId)
            .containsExactlyInAnyOrder(otherFamilyId, familyId);
    }

    @Covers({"61:AC-7", "R-FAMILY-2"})
    @Test
    void 이미_구성원인_회원이_참여해도_구성원_기록은_늘지_않는다() {
        var familyId = saveFamily();
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        familyManager.join(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).extracting(FamilyMember::getMemberId)
            .containsExactly(memberId);
    }

    @Covers({"96:AC-10", "R-FAMILY-1"})
    @Test
    void 가족장의_구성원_기록을_저장하지_못하면_가족도_남지_않는다() {
        var memberId = saveMember();
        // 저장소를 대역으로 바꾸지 않고, 구성원 기록의 저장이 실패하도록 DB에 잠깐 제약을 건다.
        jdbcTemplate.execute("ALTER TABLE family_member ADD CONSTRAINT reject_member CHECK (member_id < 0)");
        try {
            assertThatThrownBy(() -> familyManager.create(memberId, "우리 가족"))
                .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            jdbcTemplate.execute("ALTER TABLE family_member DROP CONSTRAINT reject_member");
        }

        assertThat(familyRepository.count()).isZero();
    }

    @Covers("64:AC-1")
    @Test
    void 가족_이름을_바꾸면_정리한_새_이름이_남는다() {
        var familyId = saveFamily();

        familyManager.rename(familyId, "  콩이네   본가  ");

        assertThat(familyRepository.findById(familyId))
            .hasValueSatisfying(family -> assertThat(family.getName().value()).isEqualTo("콩이네 본가"));
    }

    @Covers("64:AC-5")
    @Test
    void 구성원이_가족장뿐인_가족을_삭제하면_가족과_구성원_기록이_삭제한_것으로_남는다() {
        var familyId = createFamily(saveMember());

        familyManager.delete(familyId);

        assertThat(familyRepository.findById(familyId))
            .hasValueSatisfying(family -> assertThat(family.isDeleted()).isTrue());
        assertThat(familyMemberRepository.findAll()).singleElement()
            .satisfies(member -> assertThat(member.isDeleted()).isTrue());
    }

    @Covers({"64:AC-6", "R-FAMILY-7"})
    @Test
    void 다른_구성원이_있는_가족은_삭제를_거절하고_그대로_남는다() {
        var familyId = createFamily(saveMember());
        FamilyMemberRows.insert(jdbcTemplate, familyId, saveMember());

        assertThatThrownBy(() -> familyManager.delete(familyId))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FAMILY_HAS_OTHER_MEMBERS)
            );
        assertThat(familyRepository.findById(familyId))
            .hasValueSatisfying(family -> assertThat(family.isActive()).isTrue());
        assertThat(familyMemberRepository.findAll()).hasSize(2)
            .allMatch(FamilyMember::isActive);
    }

    @Covers({"62:AC-1", "R-FAMILY-3"})
    @Test
    void 구성원을_내보내면_구성원_기록이_차단된_삭제_상태로_남는다() {
        var family = findFamily(saveFamily());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        familyManager.remove(family, memberId);

        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.isDeleted()).isTrue();
            assertThat(saved.isBanned()).isTrue();
            assertThat(saved.isRemovalNoticePending()).isTrue();
        });
    }

    @Covers({"62:AC-2", "R-FAMILY-1"})
    @Test
    void 가족장을_내보내면_충돌로_거절하고_가족장은_차단되지_않은_구성원으로_남는다() {
        var family = findFamily(saveFamily());
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), family.getLeaderId());

        assertThatThrownBy(() -> familyManager.remove(family, family.getLeaderId()))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_CONFLICT)
            );
        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.isActive()).isTrue();
            assertThat(saved.isBanned()).isFalse();
        });
    }

    @Covers("62:AC-3")
    @Test
    void 그_가족의_구성원이_아닌_회원을_내보내면_찾을_수_없다고_거절한다() {
        var family = findFamily(saveFamily());
        var strangerId = saveMember();
        var otherFamilyMemberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, saveFamily(), otherFamilyMemberId);
        var removedId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), removedId);
        familyManager.remove(family, removedId);

        assertNotFound(() -> familyManager.remove(family, strangerId));
        assertNotFound(() -> familyManager.remove(family, otherFamilyMemberId));
        assertNotFound(() -> familyManager.remove(family, removedId));
        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isBanned)
            .extracting(FamilyMember::getMemberId)
            .containsExactly(removedId);
    }

    @Covers({"62:AC-6", "R-FAMILY-3"})
    @Test
    void 차단된_회원이_참여하면_거절하고_구성원이_되지_않는다() {
        var family = findFamily(saveFamily());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);
        familyManager.remove(family, memberId);

        assertThatThrownBy(() -> familyManager.join(family.getId(), memberId))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FAMILY_BANNED)
            );
        assertThat(familyMemberRepository.findAll()).singleElement()
            .satisfies(saved -> assertThat(saved.isDeleted()).isTrue());
    }

    @Covers("62:AC-7")
    @Test
    void 한_가족에서_차단된_회원도_다른_가족에_참여하면_그_가족의_구성원이_된다() {
        var family = findFamily(saveFamily());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);
        familyManager.remove(family, memberId);
        var otherFamilyId = saveFamily();

        familyManager.join(otherFamilyId, memberId);

        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isActive)
            .extracting(FamilyMember::getFamilyId)
            .containsExactly(otherFamilyId);
    }

    @Covers({"62:AC-11", "62:AC-17", "R-FAMILY-2", "R-FAMILY-10"})
    @Test
    void 차단이_풀린_회원이_다시_참여하면_있던_구성원_기록이_되살아나고_안내가_없어진다() {
        var familyId = saveFamily();
        var memberId = saveMember();
        saveUnbannedMember(familyId, memberId);

        familyManager.join(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.isActive()).isTrue();
            assertThat(saved.isRemovalNoticePending()).isFalse();
        });
    }

    @Covers("62:AC-9")
    @Test
    void 차단을_풀면_구성원이_아닌_채로_차단만_없어진다() {
        var family = findFamily(saveFamily());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);
        familyManager.remove(family, memberId);

        familyManager.unban(family.getId(), memberId);

        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.isBanned()).isFalse();
            assertThat(saved.isDeleted()).isTrue();
        });
    }

    @Covers("62:AC-10")
    @Test
    void 그_가족에서_차단되지_않은_회원의_차단을_풀면_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var unbannedId = saveMember();
        saveUnbannedMember(familyId, unbannedId);
        var strangerId = saveMember();

        assertNotFound(() -> familyManager.unban(familyId, memberId));
        assertNotFound(() -> familyManager.unban(familyId, unbannedId));
        assertNotFound(() -> familyManager.unban(familyId, strangerId));
    }

    @Covers({"62:AC-15", "R-FAMILY-10"})
    @Test
    void 내보내짐_안내를_확인하면_안내가_없어지고_차단은_남는다() {
        var family = findFamily(saveFamily());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);
        familyManager.remove(family, memberId);

        familyManager.confirmRemovalNotice(family.getId(), memberId);

        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.isRemovalNoticePending()).isFalse();
            assertThat(saved.isBanned()).isTrue();
        });
    }

    @Covers("62:AC-16")
    @Test
    void 자기에게_안내가_없는_가족의_안내를_확인하면_찾을_수_없다고_거절하고_다른_회원의_안내는_남는다() {
        var family = findFamily(saveFamily());
        var removedId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), removedId);
        familyManager.remove(family, removedId);
        var neverRemovedFamilyId = saveFamily();
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, neverRemovedFamilyId, memberId);
        var confirmedFamilyId = saveFamily();
        saveUnbannedMember(confirmedFamilyId, memberId);
        familyManager.confirmRemovalNotice(confirmedFamilyId, memberId);

        assertNotFound(() -> familyManager.confirmRemovalNotice(neverRemovedFamilyId, memberId));
        assertNotFound(() -> familyManager.confirmRemovalNotice(confirmedFamilyId, memberId));
        assertNotFound(() -> familyManager.confirmRemovalNotice(family.getId(), memberId));
        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isRemovalNoticePending)
            .extracting(FamilyMember::getMemberId)
            .containsExactly(removedId);
    }

    @Covers("65:AC-4")
    @Test
    void 탈퇴하는_회원을_속한_모든_가족에서_빼고_삭제한_가족의_ID를_돌려준다() {
        var memberId = saveMember();
        var firstNextId = saveMember();
        var firstLedId = createFamily(memberId);
        FamilyMemberRows.insert(jdbcTemplate, firstLedId, firstNextId);
        var secondNextId = saveMember();
        var secondLedId = createFamily(memberId);
        FamilyMemberRows.insert(jdbcTemplate, secondLedId, secondNextId);
        var aloneId = createFamily(memberId);
        var otherLeaderId = saveMember();
        var joinedId = createFamily(otherLeaderId);
        FamilyMemberRows.insert(jdbcTemplate, joinedId, memberId);

        var deletedFamilyIds = familyManager.leaveAll(
            memberId,
            Map.of(firstLedId, firstNextId, secondLedId, secondNextId)
        );

        assertThat(deletedFamilyIds).containsExactly(aloneId);
        assertThat(findFamily(firstLedId).getLeaderId()).isEqualTo(firstNextId);
        assertThat(findFamily(secondLedId).getLeaderId()).isEqualTo(secondNextId);
        assertThat(findFamily(aloneId).isDeleted()).isTrue();
        assertThat(findFamily(joinedId).getLeaderId()).isEqualTo(otherLeaderId);
        assertThat(familyMemberRepository.findAll()).filteredOn(member -> member.getMemberId().equals(memberId))
            .hasSize(4)
            .allMatch(FamilyMember::isDeleted);
        assertThat(familyMemberRepository.findAll()).filteredOn(member -> !member.getMemberId().equals(memberId))
            .hasSize(3)
            .allMatch(FamilyMember::isActive);
    }

    @Covers({"65:AC-2", "R-FAMILY-10"})
    @Test
    void 내보낸_회원만_남은_가족의_가족장이_탈퇴하면_가족이_삭제되고_내보내짐_안내는_남는다() {
        var memberId = saveMember();
        var familyId = createFamily(memberId);
        var removedId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, removedId);
        familyManager.remove(findFamily(familyId), removedId);

        var deletedFamilyIds = familyManager.leaveAll(memberId, Map.of());

        assertThat(deletedFamilyIds).containsExactly(familyId);
        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isRemovalNoticePending)
            .extracting(FamilyMember::getMemberId)
            .containsExactly(removedId);
    }

    @Covers("65:AC-5")
    @Test
    void 내보낸_회원을_다음_가족장으로_고르면_탈퇴하는_회원을_빼지_않는다() {
        var memberId = saveMember();
        var familyId = createFamily(memberId);
        FamilyMemberRows.insert(jdbcTemplate, familyId, saveMember());
        var removedId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, removedId);
        familyManager.remove(findFamily(familyId), removedId);

        assertThatThrownBy(() -> familyManager.leaveAll(memberId, Map.of(familyId, removedId)))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FAMILY_NEXT_LEADER_REQUIRED)
            );
        assertThat(findFamily(familyId).getLeaderId()).isEqualTo(memberId);
        assertThat(familyMemberRepository.findByFamilyIdAndMemberId(familyId, memberId))
            .hasValueSatisfying(member -> assertThat(member.isActive()).isTrue());
    }

    private Long createFamily(Long leaderId) {
        return familyManager.create(leaderId, "우리 가족").getId();
    }

    private void saveUnbannedMember(Long familyId, Long memberId) {
        var familyMember = FamilyMember.join(familyId, memberId);
        familyMember.remove(LocalDateTime.now());
        familyMember.unban();
        familyMemberRepository.saveAndFlush(familyMember);
    }

    private void assertNotFound(ThrowingCallable call) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    private Family findFamily(Long familyId) {
        return familyRepository.findById(familyId).orElseThrow();
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

    private Long saveFamily() {
        var leaderId = saveMember();

        return familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        ).getId();
    }

}
