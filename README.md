# CS AI 상담 분석 MVP

쇼핑몰 CS 상담 내용을 AI가 요약하고 상담 유형을 추천하는 MVP 프로젝트입니다.  
상담원이 상담 내용을 직접 요약하고 분류를 선택하는 시간을 줄이는 것을 목표로 합니다.

현재 로컬 MVP는 별도 DB나 실제 Claude API 없이 바로 실행해 볼 수 있도록 Spring Boot + 정적 UI + 메모리 저장소 + Mock AI 분석 방식으로 구성되어 있습니다. 이후 Oracle, MyBatis, Claude API Client를 붙일 수 있는 구조로 확장하는 것을 전제로 합니다.

## 주요 기능

- API 수신 시뮬레이션 영역에서 고객번호와 상담 원문 입력
- 음성 파일 또는 `.txt` 파일 업로드 시 상담 원문 영역에 전사 결과 세팅
- 샘플 1, 2, 3 버튼으로 상담 유형별 테스트 데이터 입력
- 상담 ID 자동 채번
- AI 분석 요청 시 상담 요약, VOC 여부, 긴급도, 고객 감정, 키워드, 추천 조치, 처리결과 초안 생성
- AI 추천 상담분류 후보 3개 표시
- 상담원은 후보 3개 중 하나를 반드시 선택해야 확정 가능
- `전체/전체` 분류는 초기값 또는 조회용 값이며 확정 불가
- 분석 이력 조회 및 클릭 시 상단 입력/추천 결과 영역에 데이터 세팅
- 화면 중앙 알림창으로 안내 메시지 표시

## 기술 스택

- Java 8 기준
- Spring Boot 2.7.x
- Maven
- REST API
- HTML / CSS / Vanilla JavaScript
- 로컬 MVP 저장소: In-memory `ConcurrentHashMap`
- 향후 연동 대상
  - MyBatis
  - Oracle DB
  - Claude API
  - 외부 STT API 또는 음성 인식 모듈

## 제약조건 및 설계 원칙

- AI 분석 결과는 바로 최종 반영하지 않습니다.
- 상담원이 BO 화면에서 추천 결과를 확인, 수정, 확정해야 최종 확정됩니다.
- 개인정보 원문은 외부 AI API로 전송하지 않고, 마스킹된 텍스트만 전송하는 구조를 목표로 합니다.
- 이름, 전화번호, 이메일, 주소, 주문번호로 보이는 값은 AI API 전송 전에 마스킹하는 것을 전제로 합니다.
- AI 응답 JSON 파싱 실패, 호출 실패, 필수값 누락, DB 저장 실패를 고려한 예외처리 구조로 확장할 수 있어야 합니다.
- AI 응답의 분류값이 기준에 없으면 기본값은 `기타`로 처리하는 것을 목표로 합니다.
- MVP에서는 복잡한 아키텍처보다 실행 가능한 단순 구조를 우선합니다.

## 현재 구현 범위

현재 프로젝트는 포트폴리오 시연과 화면 흐름 검증을 위한 로컬 MVP입니다.

- 실제 Claude API 호출 대신 Mock 분석 로직 사용
- 실제 Oracle DB 저장 대신 메모리 저장소 사용
- 실제 STT 대신 Mock 전사 사용
- `.txt` 파일은 파일 내용을 그대로 상담 원문으로 사용
- 음성 파일은 파일명 키워드에 따라 샘플 전사 문구 반환

운영형 구조로 확장할 때는 Controller / Service / Client / Mapper / DTO 계층으로 분리하고, Oracle + MyBatis + Claude API Client를 붙이는 방식이 적합합니다.

## 프로젝트 구조

```text
cs-ai-analysis-mvp
├── pom.xml
├── Dockerfile
├── DEPLOY.md
├── README.md
└── src
    └── main
        ├── java
        │   └── com/example/csai
        │       ├── CsAiAnalysisApplication.java
        │       └── AiAnalysisController.java
        └── resources
            └── static
                ├── index.html
                ├── app.js
                └── styles.css
```

## 실행 방법

프로젝트 폴더로 이동합니다.

```powershell
cd "C:\Users\yhjeong\Documents\New project\cs-ai-analysis-mvp"
```

Maven으로 실행합니다.

```powershell
mvn spring-boot:run
```

브라우저에서 아래 주소로 접속합니다.

```text
http://localhost:8080/
```

빌드만 확인하려면 아래 명령을 사용합니다.

```powershell
mvn test
```

## VS Code에서 열기

```powershell
code "C:\Users\yhjeong\Documents\New project\cs-ai-analysis-mvp"
```

주요 확인 파일은 다음과 같습니다.

- 화면 구조: `src/main/resources/static/index.html`
- 화면 동작: `src/main/resources/static/app.js`
- 화면 스타일: `src/main/resources/static/styles.css`
- API 및 Mock 분석: `src/main/java/com/example/csai/AiAnalysisController.java`

## 화면 사용법

1. `API 수신 시뮬레이션` 영역에서 고객번호와 상담 원문을 입력합니다.
2. 직접 입력 대신 `샘플 1`, `샘플 2`, `샘플 3` 버튼을 눌러 테스트 데이터를 넣을 수 있습니다.
3. 음성 파일 또는 `.txt` 파일을 선택한 뒤 `음성 파일 API 전송`을 누르면 상담 원문 영역에 전사 결과가 세팅됩니다.
4. `API 전송` 버튼을 누르면 하단의 `입력된 상담 세팅` 영역에 고객번호와 상담 원문이 반영됩니다.
5. `AI 분석 요청` 버튼을 누르면 오른쪽 `AI 추천 결과` 영역에 요약과 추천 분류가 생성됩니다.
6. 상담분류 후보 3개 중 하나를 체크합니다.
7. 필요하면 대분류, 중분류, 요약, VOC 여부, 긴급도, 처리결과 초안을 수정합니다.
8. `수정/확정` 버튼을 누르면 `CONFIRM_YN = Y`에 해당하는 확정 상태로 변경됩니다.
9. `분석 이력`의 항목을 클릭하면 해당 분석 정보가 상단 입력 영역과 추천 결과 영역에 다시 세팅됩니다.

## 상담분류 기준

현재 MVP 화면에는 아래 대분류와 중분류를 사용합니다.

| 대분류 | 중분류 |
| --- | --- |
| 전체 | 전체 |
| 주문/결제 | 결제 수단 변경, 결제 오류/실패, 입금 확인 요청 |
| 배송 | 배송 조회, 배송 지연, 배송지 변경/오배송 |
| 취소/교환/반품 | 주문 취소, 교환 접수, 반품 접수, 환불 지연/확인 |
| 회원 | 회원정보 변경, 로그인/비밀번호, 탈퇴/휴면 |
| 쿠폰/프로모션 | 쿠폰 적용 오류, 프로모션 문의, 할인 혜택 확인 |
| 상품문의 | 상품 정보 문의, 재고/입고 문의, 옵션/사이즈 문의 |
| 기타 | 일반 문의, 기타 요청 |

`전체/전체`는 초기화와 조회용 기본값입니다. 이 값으로는 확정 저장할 수 없습니다.

## API 목록

### 1. 상담 텍스트 분석 요청

```http
POST /api/cs/ai-analysis
Content-Type: application/json
```

Request 예시:

```json
{
  "customerNo": "CUST001",
  "counselText": "고객이 어제 주문한 상품이 아직 배송 출발하지 않았다고 문의함. 고객은 내일까지 받아야 한다고 요청했고, 지연 시 취소하겠다고 불만을 표시함."
}
```

Response 예시:

```json
{
  "analysisId": 10001,
  "counselId": "CS202605291103290010001",
  "customerNo": "CUST001",
  "summary": "고객은 주문 상품의 배송 지연 상태를 문의했으며 빠른 확인을 요청했다.",
  "mainCategory": "배송",
  "subCategory": "배송 지연",
  "vocYn": "Y",
  "urgency": "주의",
  "customerSentiment": "부정",
  "keywords": ["배송지연", "출고확인", "불만"],
  "recommendedAction": "물류센터 출고 상태와 배송 예정일을 확인 후 고객에게 안내",
  "draftResult": "배송 지연 문의 건으로 출고 상태 확인 후 고객에게 재안내 예정",
  "aiModel": "mock-claude-local",
  "aiStatus": "SUCCESS",
  "confirmYn": "N"
}
```

### 2. 음성 파일 전사 요청

```http
POST /api/cs/ai-analysis/transcribe
Content-Type: multipart/form-data
```

Form field:

```text
file: 업로드 파일
```

지원 형태:

- `audio/*`
- `.txt`

현재 MVP에서는 실제 음성 인식이 아니라 Mock 전사입니다.

### 3. 분석 결과 단건 조회

```http
GET /api/cs/ai-analysis/{analysisId}
```

### 4. 분석 결과 목록 조회

```http
GET /api/cs/ai-analysis
```

상담 ID로 필터링:

```http
GET /api/cs/ai-analysis?counselId=CS202605291103290010001
```

### 5. 상담원 확정

```http
POST /api/cs/ai-analysis/{analysisId}/confirm
Content-Type: application/json
```

Request 예시:

```json
{
  "summary": "고객은 배송 지연을 문의했고 내일까지 수령을 요청했다.",
  "mainCategory": "배송",
  "subCategory": "배송 지연",
  "selectedClassificationIndex": 1,
  "vocYn": "Y",
  "urgency": "주의",
  "customerSentiment": "부정",
  "keywords": ["배송지연", "취소요청", "불만"],
  "recommendedAction": "출고 상태 확인 후 고객에게 배송 예정일을 재안내",
  "draftResult": "배송 지연 문의 건으로 물류센터 출고 상태 확인 후 고객에게 재안내 예정"
}
```

주의:

- 분류 후보 3개 중 하나를 선택해야 합니다.
- `mainCategory` 또는 `subCategory`가 `전체`이면 확정할 수 없습니다.

## curl 테스트 예시

분석 요청:

```powershell
curl -X POST "http://localhost:8080/api/cs/ai-analysis" `
  -H "Content-Type: application/json" `
  -d "{\"customerNo\":\"CUST001\",\"counselText\":\"고객이 어제 주문한 상품이 아직 배송 출발하지 않았다고 문의함. 내일까지 받아야 하며 지연 시 취소하겠다고 불만을 표시함.\"}"
```

목록 조회:

```powershell
curl "http://localhost:8080/api/cs/ai-analysis"
```

파일 전사:

```powershell
curl -X POST "http://localhost:8080/api/cs/ai-analysis/transcribe" `
  -F "file=@sample.txt"
```

## 향후 확장 방향

- DTO 클래스를 별도 패키지로 분리
- `AiAnalysisService` 도입
- `ClaudeApiClient` 도입 및 `RestTemplate` 기반 외부 API 호출
- `MaskingService` 분리
- MyBatis Mapper Interface / XML 추가
- Oracle `TCS_AI_ANALYSIS` 테이블 저장
- Claude 응답 JSON 파싱 및 유효성 검증
- 실제 STT API 연동
- 상담원 BO 권한, 감사 로그, 확정 이력 관리 추가
