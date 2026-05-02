# Spring News API

매일 아침 7시에 경제/부동산 뉴스를 요약하여 이메일로 발송하는 서비스입니다.

## 주요 기능

- **네이버 뉴스 랭킹 크롤링** - 사람들이 많이 본 경제 뉴스 수집
- **언론사 필터링** - 한국경제, 매일경제, 연합뉴스 등 27개 신뢰 언론사만 노출
- **AI 뉴스 요약** - Google Gemini API로 기사 본문 3~4문장 요약
- **이메일 발송** - 구독자에게 매일 오전 7시(KST) 자동 발송
- **JWT 인증** - 회원가입/로그인, ADMIN 역할 기반 접근 제어

## 기술 스택

| 분류 | 기술 |
|------|------|
| Framework | Spring Boot 3.3.5 |
| Language | Java 21 |
| Database | PostgreSQL 15 |
| ORM | Spring Data JPA (Hibernate 6) |
| Security | Spring Security + JWT (jjwt) |
| Crawling | Jsoup |
| LLM | Google Gemini API (gemini-2.5-flash-lite) |
| Email | Spring Mail (Gmail SMTP) |
| Build | Gradle |

## 프로젝트 구조

```
src/main/java/com/leo/newsapi/
├── NewsApiApplication.java
├── common/
│   ├── dto/NewsItem.java
│   ├── enums/UserRole.java
│   └── util/DateUtil.java
├── auth/
│   ├── controller/AuthController.java
│   ├── service/AuthService.java
│   ├── entity/User.java
│   ├── dto/
│   ├── repository/UserRepository.java
│   └── security/
│       ├── SecurityConfig.java
│       ├── JwtTokenProvider.java
│       └── JwtAuthenticationFilter.java
├── news/
│   ├── controller/NewsController.java
│   ├── service/NewsService.java
│   ├── entity/News.java
│   └── repository/NewsRepository.java
├── crawler/
│   └── service/CrawlerService.java
├── llm/
│   ├── controller/LlmController.java
│   └── service/LlmService.java
├── email/
│   └── service/EmailService.java
├── scheduler/
│   ├── controller/SchedulerController.java
│   └── service/SchedulerService.java
└── subscription/
    ├── controller/SubscriptionController.java
    ├── service/SubscriptionService.java
    ├── entity/Subscription.java
    ├── dto/SubscribeRequest.java
    └── repository/SubscriptionRepository.java
```

## 시작하기

### 사전 요구사항

- Java 21+
- Docker (PostgreSQL용)

### 실행

```bash
# 1. PostgreSQL 시작
docker compose up -d

# 2. 앱 실행 (dev 프로필)
./gradlew bootRun --args='--spring.profiles.active=dev'
```

### IntelliJ IDEA에서 실행

1. Run → Edit Configurations
2. `Active profiles` 필드에 `dev` 입력
3. 단축키로 실행 (Shift+F10 / Ctrl+R)

## 환경 설정

`src/main/resources/application-dev.yml` 파일에 설정값을 넣으세요:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/news_api
    username: postgres
    password: your_password
  mail:
    username: your_email@gmail.com
    password: your_app_password

app:
  mail:
    from: your_email@gmail.com
  naver:
    client-id: your_naver_client_id
    client-secret: your_naver_client_secret
  gemini:
    api-key: your_gemini_api_key
  jwt:
    access-secret: your_access_secret
    refresh-secret: your_refresh_secret
```

## API 엔드포인트

### 뉴스

| Method | Path | 설명 | 인증 |
|--------|------|------|------|
| GET | `/news/v1/economy` | 경제 뉴스 (랭킹 기반) | 불필요 |
| GET | `/news/v1/estate` | 부동산 뉴스 (랭킹 기반) | 불필요 |

### 인증

| Method | Path | 설명 |
|--------|------|------|
| POST | `/auth/signup` | 회원가입 |
| POST | `/auth/signin` | 로그인 |

### 구독 관리 (ADMIN 권한 필요)

| Method | Path | 설명 |
|--------|------|------|
| GET | `/subscription/subscribers` | 구독자 목록 조회 |
| POST | `/subscription/subscribe` | 구독 추가 |
| DELETE | `/subscription/unsubscribe?email=` | 구독 해제 |
| GET | `/subscription/test` | 헬스 체크 (인증 불필요) |

### 스케줄러

| Method | Path | 설명 |
|--------|------|------|
| GET | `/scheduler/test-email` | 수동 이메일 발송 테스트 |

### LLM

| Method | Path | 설명 |
|--------|------|------|
| POST | `/llm/insights` | 뉴스 인사이트 생성 |

## 뉴스 수집 흐름

```
1. 네이버 뉴스 랭킹 크롤링 (경제 섹션)
   ↓
2. 언론사 필터링 (27개 신뢰 언론사)
   ↓
3. 중복 제거 (URL + 제목 유사도 70%)
   ↓
4. [부동산] 키워드 필터링
   ↓
5. 기사 본문 크롤링 (Jsoup, 도메인별 셀렉터)
   ↓
6. Gemini AI 요약 (3~4문장)
   ↓
7. 이메일 발송 / API 응답
```

랭킹 크롤링 실패 시 네이버 검색 API로 자동 fallback됩니다.

## 지원 언론사

한국경제, 매일경제, 서울경제, 머니투데이, 이데일리, 파이낸셜뉴스, 이투데이, 뉴시스, 연합뉴스, 조선비즈, 헤럴드경제, 아시아경제, MBN, SBS, KBS, 조선일보, 중앙일보, 동아일보, YTN, JTBC, 한겨레, 경향신문, 세계일보, 국민일보 등

## 빌드

```bash
./gradlew build        # 빌드
./gradlew bootJar      # JAR 생성
./gradlew test         # 테스트
```
