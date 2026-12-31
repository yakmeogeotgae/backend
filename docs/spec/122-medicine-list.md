# Spec: 약 목록 보기

- 상태: 승인
- 관련: ADR-0005, ADR-0008, ADR-0018, `docs/domain/medication.md` R-MED-1, `docs/spec/121-medicine-register.md`, `features/prescription.md` 약을 등록한다, `policy/prescription.md` RX-1 약 등록, RX-2 약 목록의 소유

## 목표
가족의 구성원이 가족의 약 목록을 본다.

## 범위
- 할 것:
  - 가족의 약 목록 API
- 안 할 것:
  - 약 수정(#129), 약 삭제(#130), 처방 목록(#124)
  - 약마다 처방받은 반려동물을 함께 주기 (티켓 담당자의 결정). 앱은 처방 목록(#124)의 약 id와 맞춘다
  - 목록의 순서. 서버는 순서를 보장하지 않는다
  - 목록을 나눠 주기(페이지). 서버는 가족의 약을 한 번에 모두 준다
  - 탈퇴한 회원의 남은 액세스 토큰으로 온 요청의 처리 (`docs/spec/58-family-create-list.md`의 범위와 같다)
  - 숫자가 아닌 가족 id의 처리. 전역 예외 처리기가 400 `DEFAULT_MALFORMED_REQUEST`로 응답한다
- 먼저 필요: #121 (병합됨)

## 수용 기준
오류 응답의 모양은 `docs/spec/10-api-common-response.md`를, 액세스 토큰의 확인은 16:AC-2~AC-6을 따른다.

| 번호 | 상황 | 결과 |
|---|---|---|
| AC-1 | 약 둘(하나는 메모가 없다)을 등록한 가족의 구성원이 목록을 요청한다. 다른 가족에도 약이 있다 (RX-2) | 200. 두 약의 id, 이름, 단위가 있다. 메모는 적은 약에만 있다. 다른 가족의 약은 없다 |
| AC-2 | 약을 등록하지 않은 가족의 구성원이 목록을 요청한다 | 200. 빈 목록이다 |
| AC-3 | 그 가족의 구성원이 아닌 회원이 목록을 요청한다. 없는 가족이나 삭제된 가족의 목록을 요청한다. 조건마다 확인한다 (RX-2) | 404 `DEFAULT_NOT_FOUND` |

## API
요청 헤더에 액세스 토큰이 필요하다. 경로의 `{familyId}`는 가족의 id다.

```
Authorization: Bearer 액세스 토큰
```

### 가족의 약 목록
`GET /v1/families/{familyId}/medicines`

응답 (200). 약 하나의 모양은 약 등록의 응답과 같다(`docs/spec/121-medicine-register.md`).

```json
{
  "result": "SUCCESS",
  "data": [
    {
      "id": "1",
      "name": "아포퀠 5.4mg",
      "unit": "TABLET",
      "memo": "밥 먹고 먹이기"
    },
    {
      "id": "2",
      "name": "심장약",
      "unit": "ML"
    }
  ],
  "error": null
}
```

### 오류 코드
새 오류 코드는 없다. `DEFAULT_UNAUTHENTICATED`(401), `DEFAULT_NOT_FOUND`(404)를 쓴다.
