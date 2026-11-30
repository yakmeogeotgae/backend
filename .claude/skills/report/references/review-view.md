# 코드 리뷰 화면 (템플릿)

1. [code-review-data.md](code-review-data.md)를 읽는다.
2. `.review/review-data.js`를 쓴 뒤 저장소 최상위에서 검사한다. 통과하면 스크립트가 화면 `.review/code-review.html`을 만든다. **통과할 때까지 승인을 요청하지 않는다.** 화면의 경고는 AI가 볼 수 없다.
   ```bash
   python3 .claude/skills/report/scripts/check_review.py
   ```
   - 화면 템플릿을 직접 복사하거나 고치지 않는다. 모양이 매번 같아야 읽는 곳을 찾기 쉽다. `.claude/`에서 복사하는 명령은 권한 검사에 막힐 수 있다.
   - 코드가 파일과 다르다고 하면 파일을 다시 읽어 데이터를 고친다.
   - 판정이나 테스트가 리뷰어 응답과 다르다고 하면 데이터를 고친다. 리뷰어의 응답 파일은 고치지 않는다.
   - 검사를 실행할 수 없으면 그 사실을 알리고 터미널에 보고 전체를 보인다.
3. 리뷰어 응답의 원문 화면을 만든다. 꾸미지 않은 마크다운 미리보기다. 추가 리뷰를 했으면 그 응답 파일도 뒤에 적는다.
   ```bash
   python3 .claude/skills/report/scripts/render.py --plain --out .review/review.html --no-open .review/review.md
   ```
4. `.review/code-review.html`을 브라우저로 연다. macOS는 `open`, Linux는 `xdg-open`, Windows는 `start`다.

## 터미널의 선택지
코드 리뷰(승인 ②)는 항상 아래 세 줄을 보인다. "정해 주세요"가 남았으면 승인할 때 함께 정해 달라고 한다.
```
- /explain-diff : (선택) 코드 설명과 퀴즈 보기
- 승인 : 커밋 정리 후 push, PR 생성
- 고칠 점 : 말하면 고친 뒤 다시 보고
```
리뷰 뒤에 코드나 수용 기준이 바뀌었으면 한 줄을 더 보이고, 리뷰어가 확인하지 않은 것이 무엇인지 적는다.
```
- 추가분 리뷰해 : 리뷰 뒤에 바뀐 부분만 다시 리뷰하고 보고
```
