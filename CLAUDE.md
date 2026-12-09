# product-detail-api

## 프로젝트 개요
- 개인 사이드 프로젝트. 이커머스 상품 상세 페이지의 백엔드 API를 작게 재현한다.
- 상품 상세 API는 상품 기본 정보, 혜택가(쿠폰 적용가), 재고, 리뷰 요약을 모아 한 번에 응답한다.
- 핵심 주제: 혜택가 계산의 정확성, Redis 캐시(Cache-Aside), 외부 서비스 장애 전파 방지(타임아웃·서킷 브레이커·폴백).
- 모든 데이터는 직접 만든 샘플이다. 실제 회사의 코드·데이터·내부 정보는 쓰지 않는다.

## 기술 스택
- Java 17, Spring Boot 3.x, Gradle(Groovy DSL)
- Spring Web, Spring Data JPA, H2(메모리 DB), Validation
- 이후 단계에서 추가: Spring Data Redis, Resilience4j, Spring Boot Actuator, springdoc-openapi(Swagger UI), Docker Compose
- 테스트: JUnit 5, Mockito, Spring Boot Test

## 패키지 구조
기본 패키지: `com.chaseungyoon.productdetail`
```
product/      상품 (Controller, Service, Repository, Entity)
benefit/      쿠폰·혜택가 계산 (BenefitCalculator)
stock/        재고·판매 상태
review/       리뷰 클라이언트 (타임아웃·서킷 브레이커·폴백)
mockreview/   가짜 리뷰 서비스 (지연 시간·실패율 설정 가능)
detail/       상품 상세 조합 (ProductDetailService, 응답 DTO)
common/       캐시 설정, 예외 처리, 공통 응답
```
- 아직 만들지 않은 단계의 패키지는 미리 만들지 않는다.

## 명령어
- 테스트: `./gradlew test`
- 실행: `./gradlew bootRun`
- 예시 요청: `curl -s localhost:8080/api/products/1001`

## 도메인 규칙
- 판매 상태: `ON_SALE`(판매중), `SOLD_OUT`(품절), `STOPPED`(판매중지)
- 혜택가: 적용 가능한 쿠폰 중 할인 금액이 가장 큰 쿠폰 1장만 적용한다.
  - 할인 방식: 정률(%) 또는 정액
  - 최소 주문금액 미만이면 적용 불가 (최소 주문금액과 같으면 적용 가능)
  - 계산한 할인 금액이 최대 할인금액을 넘으면 최대 할인금액으로 제한
  - 유효기간이 지났거나 시작 전인 쿠폰은 제외
  - 금액은 `BigDecimal`, 원 단위 미만은 버림(`RoundingMode.DOWN`)
  - 할인 금액이 같으면 쿠폰 ID가 작은 쿠폰
  - 할인 금액이 0원이면 적용하지 않음
- 캐시: 상품 기본 정보만 캐시한다. 재고·리뷰는 자주 바뀌므로 캐시하지 않는다.
- 리뷰 서비스 장애 시: 리뷰 영역만 `reviewAvailable: false`로 비우고 상품 상세는 정상 응답한다.

## 코딩 규칙
- Controller → Service → Repository 계층을 분리한다. Controller에 비즈니스 로직을 두지 않는다.
- Entity를 응답으로 직접 내보내지 않고 응답 DTO(record)로 변환한다.
- 금액에 `double`·`float`를 쓰지 않는다.
- 예외는 `@RestControllerAdvice`에서 공통 처리하고, 에러 응답은 `{ "code", "message" }` 형식으로 통일한다.
- 타임아웃, TTL, 서킷 브레이커 임계값 같은 숫자는 `application.yml` 설정값으로 둔다(매직 넘버 금지).
- 의존성은 생성자 주입을 쓴다.
- 주석·문서·커밋 메시지는 한국어로 쓴다.

## 검증 규칙
- 기능을 추가하거나 바꾸면 관련 테스트를 함께 작성한다.
- 작업이 끝나면 `./gradlew test`를 실행하고 결과(통과·실패 개수)를 그대로 보고한다.
- 테스트가 실패하면 고치기 전에 원인이 코드인지 테스트인지 먼저 설명한다.
- 금액·경계값 로직은 경계값(직전·같음·직후) 테스트를 포함한다.
- 장애 대응 테스트는 실제로 지연·실패를 일으켜 폴백이 동작하는지 확인해야 한다.

## 작업 방식
- 요청받은 단계만 작업한다. 요청하지 않은 기능은 추가하지 않는다.
- 코드를 쓰기 전에 만들 파일 목록과 설계를 먼저 보여 주고 확인을 받는다.
- 작업이 끝나면 다음을 보고한다: 바뀐 파일, 테스트 결과, 직접 확인해 볼 방법(curl 등), 내가 가정했거나 확신이 없는 부분.
- `git commit`은 하지 않는다. 사용자가 코드를 읽고 직접 커밋한다.

## 하지 말 것
- 비밀 키·비밀번호를 코드나 설정 파일에 직접 쓰지 않는다.
- 테스트를 지우거나 `@Disabled`로 건너뛰어 통과시키지 않는다.
- `docs/ai-review-log.md`의 내용은 사용자가 직접 작성한다. 양식을 만드는 것 외에는 수정하지 않는다.
- 범위 밖: Kotlin, Kafka, Kubernetes, 프론트엔드 화면, 인증·회원

## 진행 상황
- [x] 1. 뼈대, 샘플 데이터, 상품 조회 API(캐시 없이)
- [ ] 2. 혜택가 계산 + 단위 테스트
- [ ] 3. Redis 캐시 + Docker Compose + 수정 API로 캐시 무효화
- [ ] 4. 가짜 리뷰 서비스 + 타임아웃·서킷 브레이커·폴백 + 테스트
- [ ] 5. 상세 응답 조합, 전체 테스트 통과
- [ ] 6. README, Swagger UI, AI 검증 기록 정리
