package com.yakmeogeotgae.notification.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.yakmeogeotgae.auth.domain.RefreshToken;
import com.yakmeogeotgae.auth.implement.TokenHasher;
import com.yakmeogeotgae.auth.infrastructure.RefreshTokenRepository;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.medication.domain.DoseGiven;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.FakePushClient;
import com.yakmeogeotgae.notification.domain.DeviceToken;
import com.yakmeogeotgae.notification.infrastructure.DeviceTokenRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.DatabaseCleaner;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.annotation.DirtiesContext.HierarchyMode;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestContextManager;

/** 다른 테스트가 함께 쓰는 앱을 끄지 않으려고 앱을 따로 띄운다. */
class DoseGivenNotifierShutdownTest {

    @Covers("202:AC-3")
    @Test
    void 완료_알림을_보내는_중이거나_대기열에_있을_때_서버를_끄면_남은_알림을_보낸_뒤_꺼진다() throws Exception {
        var testContext = new TestContextManager(App.class).getTestContext();
        var context = testContext.getApplicationContext();
        DatabaseCleaner.clean(context.getBean(DataSource.class));
        var pushClient = context.getBean(FakePushClient.class);
        var executor = context.getBean("notificationExecutor", ThreadPoolTaskExecutor.class);
        var doseGiven = saveDoseGiven(context);
        pushClient.hang();
        for (int i = 0; i < 10 + 2; i++) {
            context.getBean(DoseGivenNotifier.class).notifyDoseGiven(doseGiven);
        }
        Thread.startVirtualThread(() -> {
            await().until(() -> executor.getThreadPoolExecutor().isShutdown());
            pushClient.respond();
        });

        testContext.markApplicationContextDirty(HierarchyMode.EXHAUSTIVE);

        assertThat(pushClient.pushes()).hasSize(10 + 2);
    }

    private static DoseGiven saveDoseGiven(ApplicationContext context) {
        var recorderId = saveMember(context);
        var receiverId = saveMember(context);
        var login = context.getBean(RefreshTokenRepository.class)
            .saveAndFlush(RefreshToken.issue(receiverId, TokenHasher.hash("login-of-receiver")));
        context.getBean(DeviceTokenRepository.class)
            .saveAndFlush(DeviceToken.register(login.getId(), "receiver-phone"));
        var familyManager = context.getBean(FamilyManager.class);
        var familyMemberManager = context.getBean(FamilyMemberManager.class);
        var familyId = familyManager.create(recorderId, "우리 가족").getId();
        familyMemberManager.join(familyId, receiverId);
        var petId = PetFixture.savePet(context.getBean(PetRepository.class), familyId, "콩이").getId();
        var medicineId = context.getBean(MedicineRepository.class)
            .saveAndFlush(
                MedicineFixture.medicine()
                    .familyId(familyId)
                    .create()
            )
            .getId();
        var prescriptionId = PrescriptionFixture
            .savePrescription(context.getBean(PrescriptionRepository.class), petId, medicineId)
            .getId();
        var now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        var doseId = DoseFixture.saveDose(context.getBean(DoseRepository.class), prescriptionId, now).getId();

        return new DoseGiven(doseId, recorderId);
    }

    private static Long saveMember(ApplicationContext context) {
        return context.getBean(MemberRepository.class).saveAndFlush(MemberFixture.member().create()).getId();
    }

    @IntegrationTest
    @ContextConfiguration(initializers = SeparateDatabase.class)
    static class App {

    }

    /** 앱이 꺼지며 H2의 테이블을 지우므로, 다른 테스트와 DB를 나눈다. 바깥 DB의 테이블은 지우지 않아 그대로 쓴다. */
    static class SeparateDatabase implements ApplicationContextInitializer<ConfigurableApplicationContext> {

        @Override
        public void initialize(ConfigurableApplicationContext context) {
            var url = context.getEnvironment().getRequiredProperty("spring.datasource.url");
            TestPropertyValues.of("spring.datasource.url=" + url.replace("h2:mem:", "h2:mem:shutdown-"))
                .applyTo(context);
        }

    }

}
