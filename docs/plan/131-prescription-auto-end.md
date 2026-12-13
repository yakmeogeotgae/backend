# Plan: 처방 자동 종료

- 상태: 승인
- spec: `docs/spec/131-prescription-auto-end.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | 끝나는 날이 지난 처방을 모두 종료하는 구현 계층 메서드와 저장소 조회 | `PrescriptionManagerTest`: AC-1, AC-2(오늘, 내일), AC-3, AC-4 |
| 2 | 1시간마다 구현 계층을 부르는 스케줄러, 스케줄 설정, 테스트에서 스케줄 끄기 | 테스트를 더하지 않는다(Spring의 기능). 전체 테스트가 통과한다 |

## 구조
- `PrescriptionScheduler`(`medication/presentation`): `endPastEndDate()` → `prescriptionManager.endAllPastEndDate()`. 넘기기만 하는 흐름이라 서비스를 거치지 않는다
  - `@Scheduled(cron = "0 0 * * * *")`
- `PrescriptionManager.endAllPastEndDate()`: `@Transactional`
  1. 현재 시각을 한 번 읽는다
  2. 끝나는 날이 오늘보다 앞이고, 진행 중이고, 삭제하지 않은 처방을 `PrescriptionRepository`에서 찾는다
  3. 처방마다 `end(now)`를 부른다
- `SchedulingConfig`(`shared/config`): `@EnableScheduling`. `scheduling.enabled=false`면 켜지 않는다
- 테스트의 `application-test.yml`: `scheduling.enabled: false`. 테스트의 `config/application.yml`이 `test` 프로필을 켠다. 도는 스케줄러가 다른 테스트의 데이터를 바꾸지 않게 한다
- 입력 DTO와 응답 DTO는 없다. 마이그레이션은 없다
