# product-detail-api

상품 상세 API를 작게 재현한 개인 사이드 프로젝트입니다. Claude Code로 개발하고, AI가 만든 결과물을 직접 검증한 기록을 남겼습니다.

## 다룬 문제
- 혜택가 계산: 쿠폰 조건에 따라 할인이 가장 큰 쿠폰 1장을 적용하고, 금액은 원 단위로 정확하게 계산
- Redis 캐시: 상품 기본 정보만 캐시하고, 수정하면 캐시 삭제
- 장애 전파 방지: 리뷰 서비스가 느리거나 죽어도 타임아웃과 서킷 브레이커로 끊고, 리뷰만 비운 채 응답

API: 상품 조회 `GET /api/products/{id}`, 상세 조회 `GET /api/products/{id}/detail`, 상품 수정 `PUT /api/products/{id}`

## 구조
상품 상세 요청 하나가 처리되는 흐름입니다. (`GET /api/products/{id}/detail`)

```mermaid
flowchart TD
    C[Client] --> D["ProductDetailService<br/>(상세 정보 모으기)"]
    D --> P["ProductService<br/>(상품 기본 정보)"]
    D --> B["BenefitCalculator<br/>(혜택가 계산)"]
    D --> S["StockService<br/>(재고, 캐시하지 않음)"]
    D --> R["ReviewClient<br/>(리뷰 서비스 호출)"]

    P --> RC{"Redis 캐시<br/>product:{id}"}
    RC -- "캐시 있음(히트)" --> P
    RC -- "캐시 없음(미스) 또는 Redis 오류" --> DB[("H2 DB<br/>(상품 저장)")]
    DB -- "DB에서 읽어 캐시에 저장 (10분 유지)" --> P

    R --> CB{서킷 브레이커}
    CB -- "닫힘(정상) / 반열림(시험 호출)" --> M["모의 리뷰 서비스<br/>GET /mock-review/..."]
    CB -- "열림(호출 차단)" --> F[폴백: 리뷰 없이 응답]
    M -- "실패 (타임아웃·연결 실패·5xx 오류)" --> F

    P --> O[하나의 응답으로 합쳐 Client에 반환]
    B --> O
    S --> O
    M -- 성공 --> O
    F --> O
```

## 실행
```
docker compose up -d
./gradlew bootRun
curl localhost:8080/api/products/1001/detail
```
- 리뷰 장애 재현: `./gradlew bootRun --args='--app.mock-review.failure-rate=1.0'`로 실행하면 리뷰만 비운 채 응답하고, 5번 호출하면 서킷이 열려 그 뒤 10초 동안은 리뷰 서비스를 부르지 않습니다.
- 테스트: `./gradlew test` (134개, Docker 없이 실행)

## AI 활용과 검증
[CLAUDE.md](CLAUDE.md)에 규칙을 정하고, AI의 계획을 먼저 검토한 뒤 구현했습니다. AI가 만든 커밋과 검증 후 고친 커밋을 나눠 남겼고, 검토하면서 찾아 고친 문제 3건은 [docs/ai-review-log.md](docs/ai-review-log.md)에 있습니다.

## 한계
- Redis에는 서킷 브레이커를 적용하지 않았고, 외부 호출은 병렬로 하지 않았습니다.
- 쿠폰·재고는 메모리 샘플이고, 리뷰 서비스는 같은 앱 안의 모의(Mock) API입니다.

## 기술 스택
Java 17, Spring Boot 3.5, Spring Data JPA, H2, Redis, Resilience4j, Docker Compose, JUnit 5
