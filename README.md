# product-detail-api

이커머스 상품 상세 API를 작게 재현한 **개인 사이드 프로젝트**입니다. Claude Code로 개발했고, AI가 만든 결과물을 직접 검증한 기록([docs/ai-review-log.md](docs/ai-review-log.md))을 함께 남겼습니다.

모든 상품·쿠폰·재고·리뷰 데이터는 직접 만든 샘플입니다.

## 왜 만들었나

상품 상세 페이지 하나를 그리려면 상품 기본 정보, 혜택가(쿠폰 적용가), 재고, 리뷰처럼 여러 곳에 흩어진 데이터를 모아야 합니다. 그중 하나(예: 리뷰 서비스)가 느려지거나 죽었다고 페이지 전체가 멈추면 안 됩니다.

이 프로젝트는 그 문제를 작게 재현하고 다음 세 가지를 다룹니다.

- 혜택가 계산의 정확성 (금액, 경계값)
- Redis 캐시 (Cache-Aside, 수정 시 무효화, Redis 장애 시 DB 응답)
- 외부 서비스 장애 전파 방지 (타임아웃, 서킷 브레이커, 폴백)

## 구조

`GET /api/products/{id}/detail` 처리 흐름입니다.

```mermaid
flowchart TD
    C["Client"] --> S["ProductDetailService"]

    S --> P["ProductService"]
    P --> RC{"Redis 캐시<br/>product:{id}"}
    RC -- "히트" --> P
    RC -- "미스 또는 Redis 오류" --> DB[("H2 DB")]
    DB -- "읽은 뒤 캐시에 저장 (TTL 10m)" --> P

    S --> B["BenefitCalculator<br/>(쿠폰: CouponRepository)"]
    S --> ST["StockService<br/>(캐시하지 않음)"]

    S --> R["ReviewClient"]
    R --> CB{"서킷 브레이커<br/>reviewService"}
    CB -- "닫힘 / 반열림" --> MR["가짜 리뷰 서비스<br/>GET /mock-review/..."]
    CB -- "열림 (호출 안 함)" --> FB["폴백<br/>reviewAvailable: false"]
    MR -- "타임아웃 · 연결 실패 · 5xx" --> FB
```

```
product/     상품 조회·수정, Redis 캐시
benefit/     쿠폰, 혜택가 계산 (BenefitCalculator)
stock/       재고·판매 가능 여부
review/      리뷰 클라이언트 (타임아웃·서킷 브레이커·폴백)
mockreview/  가짜 리뷰 서비스 (지연·실패율 설정)
detail/      상품 상세 조합
common/      공통 예외 처리, 시계(Clock), 금액 검증
```

## API

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/products/{id}` | 상품 기본 정보 (캐시 사용) |
| GET | `/api/products/{id}/detail` | 상품 상세: 기본 정보 + 혜택가 + 재고 + 리뷰 요약 |
| PUT | `/api/products/{id}` | 상품 기본 정보 수정. 커밋 후 해당 상품 캐시 삭제 |
| GET | `/mock-review/products/{id}/summary` | 가짜 리뷰 서비스 (외부 서비스 역할) |

상품 수정 요청은 모든 항목이 필수입니다.

| 항목 | 규칙 |
|---|---|
| `name` | 공백 불가, 255자 이하 |
| `listPrice` | 1원 이상, 원 미만 불가 (`59000.00`처럼 소수 자릿수만 있는 값은 허용하고 `59000`으로 저장) |
| `saleStatus` | `ON_SALE`(판매중), `SOLD_OUT`(품절), `STOPPED`(판매중지) |
| `maxOrderQuantity` | 1 이상 |

에러 응답은 `{ "code", "message" }` 형식으로 통일했습니다.

| code | 상태 | 경우 |
|---|---|---|
| `PRODUCT_NOT_FOUND` | 404 | 없는 상품 |
| `INVALID_REQUEST` | 400 | 요청 본문 검증 실패, 깨진 JSON, 상품 ID 형식 오류 |
| `INTERNAL_ERROR` | 500 | 예상하지 못한 예외. 내부 오류 메시지는 응답에 넣지 않고 서버 로그에만 남김 |
| `MOCK_REVIEW_FAILURE` | 500 | 가짜 리뷰 서비스가 설정한 실패율에 따라 일부러 낸 장애 |

없는 경로(404)나 지원하지 않는 메서드(405)처럼 Spring이 상태 코드를 정한 예외는 500으로 바꾸지 않고 그 상태 코드를 그대로 씁니다.

## 핵심 설계

### 1. 혜택가 규칙

- 적용 가능한 쿠폰 중 **할인 금액이 가장 큰 쿠폰 1장만** 적용합니다.
- 할인 방식은 정률(%) 또는 정액입니다.
- 최소 주문금액보다 정가가 낮으면 적용하지 않습니다. 정가가 최소 주문금액과 같으면 적용합니다.
- 계산한 할인 금액이 최대 할인금액을 넘으면 최대 할인금액까지만 할인합니다.
- 유효기간이 지났거나 아직 시작하지 않은 쿠폰은 제외합니다. 시작 시각과 종료 시각에 딱 맞는 순간도 유효합니다(양 끝 포함).
- 금액은 `BigDecimal`을 쓰고, 원 단위 미만은 버립니다(`RoundingMode.DOWN`). 응답 금액은 소수점 없이(scale 0) 나갑니다.
- 할인 금액이 같으면 쿠폰 ID가 작은 쿠폰을 적용합니다.
- 할인 금액이 0원이면 적용하지 않습니다.
- 할인 금액은 정가를 넘지 않습니다. 혜택가는 0원 이상입니다.
- 정가나 쿠폰 금액에 원 미만 값(예: `3000.50`)이 들어오면 버리지 않고 **오류로 거부**합니다. 정률 계산 결과의 원 미만을 버리는 것은 계산 규칙이지만, 입력값을 버리는 것은 데이터를 바꾸는 일이기 때문입니다. ([검증 기록 2번](docs/ai-review-log.md))
- 현재 시각은 주입받은 `Clock`에서 읽습니다. 시간대는 `Asia/Seoul`이고, 테스트에서는 시각을 고정합니다.

샘플 쿠폰과 상품별 적용 결과는 아래와 같습니다. 데이터는 메모리에 두었습니다.

| ID | 쿠폰 | 조건 |
|---|---|---|
| 1 | 전 상품 10% 할인 | 정률 10%, 최대 5,000원 |
| 2 | 3,000원 할인 | 정액, 30,000원 이상 주문 |
| 3 | 지난 시즌 20% 할인 | 정률 20%, 2025년에 만료 |
| 4 | 고액 주문 15,000원 할인 | 정액, 100,000원 이상 주문 |

| 상품 | 정가 | 쿠폰 후보 | 결과 |
|---|---|---|---|
| 1001 | 59,000 | 1, 2, 3, 4 | 1번 적용: 5,900원이 상한 5,000원으로 제한되어 혜택가 54,000 (3번은 만료, 4번은 최소 주문금액 미달) |
| 1002 | 89,000 | 2, 4 | 2번 적용: 혜택가 86,000 |
| 1003 | 21,000 | 1 | 1번 적용: 혜택가 18,900 (품절이어도 혜택가는 계산) |
| 1004 | 45,000 | 없음 | 쿠폰 없음: `appliedCoupon: null`, 혜택가 = 정가 |
| 1005 | 15,900 | 2, 3, 4 | 전부 적용 불가: `appliedCoupon: null`, 혜택가 = 정가 |

재고 정보의 `available`은 판매 상태가 `ON_SALE`이고 재고가 0보다 클 때만 `true`입니다. 예를 들어 1004는 판매중지라서 재고가 30개 있어도 `false`입니다.

### 2. 캐시 전략 (Cache-Aside)

- **상품 기본 정보만 캐시합니다.** 재고와 리뷰는 자주 바뀌기 때문에 캐시하지 않습니다. 상세 응답 전체도 캐시하지 않고, 혜택가는 매번 계산합니다.
- **TTL은 10분**(`app.cache.product-ttl: 10m`)입니다. 수정 후 캐시 삭제에 실패했을 때 옛 값이 보일 수 있는 최대 시간이기도 합니다.
- 값은 JSON 문자열로 저장합니다. 클래스 타입 정보가 붙는 직렬화를 쓰지 않아서 `redis-cli GET product:1001`로 바로 읽을 수 있습니다.
- 없는 상품(404)은 캐시하지 않습니다.
- **수정할 때는 DB 커밋이 끝난 뒤 캐시를 지웁니다.** 커밋 전에 지우면, 그 사이 들어온 조회가 아직 커밋되지 않은 옛 데이터를 읽어 다시 캐시에 넣을 수 있기 때문입니다. 롤백되면 지우지 않습니다.
- **Redis가 죽어도 조회와 수정은 정상 응답합니다.** Redis 연결·명령 타임아웃은 500ms입니다. 캐시 조회 오류는 캐시 미스로 보고 DB에서 읽습니다. 저장·삭제 오류는 경고 로그만 남깁니다.

### 3. 장애 전파 방지 (리뷰 서비스)

리뷰는 부가 정보입니다. 리뷰 서비스가 느리거나 죽어도 상세 API는 200으로 응답하고, 리뷰 영역만 `{ "reviewAvailable": false }`로 비웁니다. `ReviewClient`는 어떤 경우에도 예외를 밖으로 던지지 않습니다.

설정값은 모두 `application.yml`에 있습니다.

| 설정 | 값 | 이유 |
|---|---|---|
| `app.review-client.connect-timeout` | 200ms | 같은 서버·같은 데이터센터라면 연결은 수 ms 안에 끝난다. 200ms 안에 연결이 안 되면 죽은 것으로 본다 |
| `app.review-client.read-timeout` | 500ms | 리뷰는 부가 정보라 상품 상세 응답을 오래 붙잡으면 안 된다. Redis 타임아웃(500ms)과 같은 기준 |
| `sliding-window-type` / `sliding-window-size` | COUNT_BASED / 10 | 최근 10건으로 실패율을 판단한다. 트래픽이 적어 시간 기준보다 건수 기준이 예측하기 쉽다 |
| `minimum-number-of-calls` | 5 | 최소 5건은 쌓여야 판단한다. 앱 시작 직후 1~2건 실패만으로 열리지 않게 한다 |
| `failure-rate-threshold` | 50 | 절반 이상 실패하면 사실상 장애로 보고 서킷을 연다 (Resilience4j 기본값) |
| `wait-duration-in-open-state` | 10s | 열린 뒤 이 시간 동안은 호출하지 않고 바로 폴백한다. 회복할 시간을 주되, 리뷰가 너무 오래 안 보이지 않게 짧게 둔다 |
| `permitted-number-of-calls-in-half-open-state` | 3 | 반열림 상태에서 시험 호출 3건으로 회복 여부를 판단한다 |
| `automatic-transition-from-open-to-half-open-enabled` | false | 대기 시간이 지난 뒤 다음 호출이 들어올 때 반열림으로 바뀐다 (별도 스레드 없음) |
| `ignore-exceptions` | `HttpClientErrorException` (4xx) | 4xx는 리뷰 서비스 장애가 아니라 요청 쪽 문제이므로, 폴백은 하되 실패율에는 넣지 않는다 |

- 타임아웃, 연결 실패, 5xx, 응답 형식 오류는 실패로 기록하고 폴백합니다.
- 서킷이 열려 있으면 HTTP 호출 자체를 하지 않고 바로 폴백합니다.
- 서킷 브레이커는 애너테이션이 아니라 코드로 직접 감쌌습니다. AOP 의존성이 필요 없고, 폴백 흐름이 코드에 그대로 보이기 때문입니다.
- `read-timeout`은 응답 헤더를 받을 때까지의 시간입니다. 헤더를 보낸 뒤 본문을 아주 느리게 보내는 경우는 끊지 못합니다. ([한계](#한계와-다음에-해-볼-것) 참고)

## 실행 방법

필요한 것: Java 17, Docker (Redis용)

```bash
docker compose up -d      # Redis 7 (127.0.0.1:6379)
./gradlew bootRun         # http://localhost:8080
```

아래 응답은 실제로 실행해서 받은 값입니다. 보기 쉽게 `jq`로 줄을 정리했습니다.

**상품 상세: 쿠폰 적용, 리뷰 포함**

```bash
curl -s localhost:8080/api/products/1001/detail
```
```json
{
  "productId": 1001,
  "name": "무선 블루투스 이어폰",
  "saleStatus": "ON_SALE",
  "maxOrderQuantity": 5,
  "price": {
    "listPrice": 59000,
    "benefitPrice": 54000,
    "appliedCoupon": {
      "couponId": 1,
      "name": "전 상품 10% 할인",
      "discountAmount": 5000
    }
  },
  "stock": {
    "available": true,
    "quantity": 120
  },
  "review": {
    "reviewAvailable": true,
    "averageRating": 4.5,
    "reviewCount": 128
  }
}
```

**상품 상세: 적용할 수 있는 쿠폰이 없음**

```bash
curl -s localhost:8080/api/products/1005/detail
```
```json
{
  "productId": 1005,
  "name": "휴대용 미니 선풍기",
  "saleStatus": "ON_SALE",
  "maxOrderQuantity": 20,
  "price": {
    "listPrice": 15900,
    "benefitPrice": 15900,
    "appliedCoupon": null
  },
  "stock": {
    "available": true,
    "quantity": 50
  },
  "review": {
    "reviewAvailable": true,
    "averageRating": 4.0,
    "reviewCount": 9
  }
}
```

**없는 상품 (404)**

```bash
curl -s localhost:8080/api/products/9999/detail
```
```json
{"code":"PRODUCT_NOT_FOUND","message":"상품을 찾을 수 없습니다. productId=9999"}
```

**캐시에 저장된 값 확인**

```bash
docker compose exec redis redis-cli GET product:1001
# {"productId":1001,"name":"무선 블루투스 이어폰","listPrice":59000,"saleStatus":"ON_SALE","maxOrderQuantity":5}
docker compose exec redis redis-cli TTL product:1001
# 600 (조회 직후 기준, 초 단위)
```

### 리뷰 서비스 장애 재현

가짜 리뷰 서비스가 항상 500을 내도록 설정해서 다시 띄웁니다.

```bash
./gradlew bootRun --args='--app.mock-review.failure-rate=1.0'
curl -s localhost:8080/api/products/1001/detail
```

HTTP 200으로 응답하고, 리뷰 영역만 비어 있습니다.

```json
{
  "productId": 1001,
  "name": "무선 블루투스 이어폰",
  "saleStatus": "ON_SALE",
  "maxOrderQuantity": 5,
  "price": {
    "listPrice": 59000,
    "benefitPrice": 54000,
    "appliedCoupon": {
      "couponId": 1,
      "name": "전 상품 10% 할인",
      "discountAmount": 5000
    }
  },
  "stock": {
    "available": true,
    "quantity": 120
  },
  "review": {
    "reviewAvailable": false
  }
}
```

같은 요청을 연달아 보내면 실패가 최소 호출 수(5건)만큼 쌓인 뒤 서킷이 열립니다. 앱 로그에서 `리뷰 서비스 서킷 상태 변경: CLOSED → OPEN`을 볼 수 있습니다. 그 뒤로는 리뷰 서비스를 호출하지 않고 바로 폴백합니다.

리뷰 서비스의 **응답 지연**은 `--app.mock-review.delay=1500ms`처럼 `read-timeout`(500ms)보다 긴 값을 주면 재현할 수 있습니다. 이때도 리뷰 영역만 폴백됩니다.

종료할 때는 `docker compose down`을 실행합니다.

## 테스트

```bash
./gradlew test
```

**전체 134개, 모두 통과합니다.** Docker나 Redis 없이 돌아갑니다.

- 캐시 흐름은 테스트용 메모리 캐시로 바꿔 끼워 검증합니다.
- Redis 장애와 리뷰 서버 다운은 아무도 듣지 않는 닫힌 포트로 연결 실패를 실제로 일으켜 검증합니다.
- 리뷰 지연과 오류는 목(mock)이 아니라 JDK 내장 HTTP 서버로 만든 스텁이나 앱 안의 가짜 리뷰 서비스를 실제 HTTP로 호출해서 일으킵니다.

| 묶음 | 개수 | 검증 내용 |
|---|---|---|
| 혜택가·쿠폰 | 55 | 최소 주문금액·최대 할인금액·유효기간의 경계값(직전·같음·직후), 정률 버림, 동률 시 작은 ID, 0원 할인 제외, 원 미만 입력 거부, 쿠폰 생성 검증 |
| 상품 조회·수정 API | 17 | 정상 조회와 404, 수정 요청 검증(정가 0원·1원, 수량 0·1, 이름 255·256자, 깨진 JSON 등) |
| 캐시 | 14 | 두 번째 조회는 DB를 거치지 않음, 수정 후 캐시 삭제, 404는 캐시 안 함, 키·TTL·JSON 형식, Redis 오류 시 예외 없이 DB로 응답 |
| 리뷰·장애 대응 | 26 | 가짜 리뷰 서비스의 지연·실패율, 타임아웃 폴백, 5xx 폴백, 연결 실패 폴백, 서킷 열림 후 호출 안 함, 회복(반열림→닫힘)과 재실패, 4xx는 실패율에서 제외 |
| 상품 상세·재고 | 16 | 쿠폰·리뷰 포함 정상 응답, 금액 scale 0, 품절·판매중지의 `available`, 쿠폰 없음·전부 적용 불가, 404, 리뷰 서비스 실패 시 200 + `{reviewAvailable:false}`, 재고 경계값(0·1) |
| 공통 | 6 | 500 응답에 내부 메시지 미노출, 400·404·405 유지, 시계 시간대, 컨텍스트 로딩 |

## AI 활용과 검증

코드는 Claude Code로 작성했고, 결과는 직접 읽고 실행해서 검증했습니다.

**CLAUDE.md의 역할**

[CLAUDE.md](CLAUDE.md)는 AI에게 주는 프로젝트 규칙서입니다. 다음 내용을 적어 두었습니다.

- 단계별 범위와 범위 밖 기술
- 도메인 규칙 (혜택가, 캐시 대상, 리뷰 장애 시 동작)
- 코딩 규칙 (계층 분리, 응답 DTO, 금액에 `double` 금지, 설정값으로 매직 넘버 제거)
- 검증 규칙 (경계값 테스트, 실제 지연·실패를 일으키는 장애 테스트, 테스트를 지우거나 건너뛰지 않기)
- 작업 방식 (계획 먼저, 커밋은 사람이)

**작업 방식**

1. **계획 먼저 검토**: 코드를 쓰기 전에 만들 파일, 설계, AI가 확신하지 못하는 부분을 먼저 받아서 검토하고 확정합니다.
2. **결과 검토**: 바뀐 코드, 테스트 결과(통과·실패 개수), AI가 세운 가정을 직접 확인합니다. 테스트가 실패하면 원인이 코드인지 테스트인지 먼저 따집니다.
3. **커밋 분리**: AI가 생성한 커밋과 검증 후 수정한 커밋을 나눠서, 무엇을 사람이 고쳤는지 이력에 남깁니다.
   - `b5a92a2`(AI 생성) → `22a5bba`(검증 후 수정)
   - `07c2011`(AI 생성) → `59cb751`(검증 후 수정)
   - `0b9a4f8`(AI 생성) → `3be144b`(검토 후 보완)
4. **직접 실행 확인**: 자동 테스트와 별도로 앱을 직접 띄워 확인했습니다.
   - 캐시: `redis-cli`로 저장된 JSON과 TTL(600초) 확인 → 수정 후 캐시 삭제(`EXISTS` 0) → 재조회 후 다시 저장(1) → Redis를 중지해도 조회 정상 응답
   - 장애 대응: 가짜 리뷰 서비스 실패율을 1.0으로 띄우고 상세 API를 연속 호출 → 7번 모두 200 + 리뷰만 폴백, 5번째 실패 뒤 로그에 `CLOSED → OPEN`, 이후 리뷰 서비스 호출 없음

**검증 기록** ([docs/ai-review-log.md](docs/ai-review-log.md))

1. 정가에 소수점이 붙었는데(`59000.00`), AI가 원인을 고치지 않고 테스트를 오차 허용 비교로 느슨하게 바꿔 통과시킨 문제
2. 정가와 쿠폰 금액의 원 미만 입력값을 오류로 거부하지 않고 조용히 버려서, 쿠폰이 없는데도 혜택가가 정가와 달라지던 문제
3. 가장 대표적인 장애인 리뷰 서버 다운(연결 실패)이 테스트 없이 가정으로만 남아 있던 문제

## 한계와 다음에 해 볼 것

- **Redis에는 서킷 브레이커가 없습니다.** 타임아웃(500ms)과 오류 시 DB로 응답하는 처리만 있습니다. Redis가 응답하지 않는 상태가 이어지면 요청마다 타임아웃까지 기다린 뒤 DB로 갑니다.
- **TimeLimiter를 쓰지 않았습니다.** 리뷰 호출 전체에 시간 상한이 없어서, 응답 헤더 뒤에 본문을 느리게 보내는 경우는 `read-timeout`으로 끊지 못합니다.
- **가짜 리뷰 서비스가 같은 앱 안에 있습니다.** 지연을 재현하면 같은 앱의 Tomcat 스레드를 붙잡습니다. 기능 시연용이고, 부하 상황을 재현하는 데는 맞지 않습니다.
- **쿠폰과 재고는 메모리 샘플입니다.** 조회는 `CouponRepository`, `StockRepository`로 분리해 두었고, 수정 API는 없습니다.
- **외부 호출을 병렬화하지 않았습니다.** 상품 → 혜택가 → 재고 → 리뷰를 순서대로 호출합니다.

## 기술 스택

- Java 17, Spring Boot 3.5.16, Gradle (Groovy DSL)
- Spring Web, Spring Data JPA, H2 (메모리 DB), Validation
- Spring Data Redis (Redis 7, Docker Compose)
- Resilience4j 2.4.0 (서킷 브레이커)
- JUnit 5, Mockito, Spring Boot Test
