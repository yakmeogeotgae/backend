package com.yakmeogeotgae.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

/** {@code BaseEntity}의 동작을 회원으로 확인한다. */
@IntegrationTest
class BaseEntityTest {

    private final EntityManager entityManager;
    private final TransactionTemplate transactionTemplate;

    BaseEntityTest(EntityManager entityManager, TransactionTemplate transactionTemplate) {
        this.entityManager = entityManager;
        this.transactionTemplate = transactionTemplate;
    }

    @Covers("9:AC-10")
    @Test
    void 새_엔티티를_저장하면_식별자와_시각이_채워지고_삭제되지_않은_상태다() {
        // DB의 시각은 마이크로초까지라 범위도 같은 단위로 맞춘다.
        LocalDateTime before = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        Long id = save(member());

        LocalDateTime after = LocalDateTime.now().plus(1, ChronoUnit.MICROS);
        Member saved = find(id);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isBetween(before, after);
        assertThat(saved.getUpdatedAt()).isBetween(before, after);
        assertThat(saved.getStatus()).isEqualTo(EntityStatus.ACTIVE);
        assertThat(saved.getDeletedAt()).isNull();
    }

    @Covers("9:AC-11")
    @Test
    void 저장한_엔티티를_삭제하면_행은_남고_삭제_상태와_삭제한_시각이_남는다() {
        Long id = save(member());
        LocalDateTime deletedAt = LocalDateTime.of(2026, 12, 1, 9, 30, 15);

        transactionTemplate.executeWithoutResult(status -> entityManager.find(Member.class, id).delete(deletedAt));

        Member deleted = find(id);
        assertThat(deleted).isNotNull();
        assertThat(deleted.getStatus()).isEqualTo(EntityStatus.DELETED);
        assertThat(deleted.getDeletedAt()).isEqualTo(deletedAt);
    }

    private Member member() {
        return Member.signUp(new Nickname("콩이 누나"), ProfileIcon.ICON_1, new SignUpConsent(true, true, true));
    }

    private Long save(Member member) {
        transactionTemplate.executeWithoutResult(status -> entityManager.persist(member));

        return member.getId();
    }

    private Member find(Long id) {
        return transactionTemplate.execute(status -> entityManager.find(Member.class, id));
    }

}
