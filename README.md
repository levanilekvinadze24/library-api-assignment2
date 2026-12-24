# Library Management API (logging + multi-language REST web service)

Spring Boot project: a backend for a library with **Authors, Books, Categories and Reviews**.
It started as the midterm project and became a secure, documented REST service in Assignment 1
(**Spring Security**, **centralized exception handling**, **Swagger**). This assignment adds
**logging** (console + rolling files, separate error log, dev/prod profiles) and
**localization (i18n)**: the API answers in **Georgian (`ka`, primary)** or **English (`en`)**.

## Background

- **Midterm:** library backend (Authors, Books, Categories, Reviews) with layered architecture, Spring Data JPA, validation, cover image upload and pagination. Repo: https://github.com/levanilekvinadze24/library-api_MIdterm_
- **Assignment 1:** the same API as a secure REST service: Spring Security (HTTP Basic, BCrypt, users in the database), JSON error handling and Swagger UI. Repo: https://github.com/levanilekvinadze24/library-api-assignment1
- **Assignment 2 (this repo):** logging (Logback) and localization (MessageSource, ka + en).

**Stack:** Java 21+ · Spring Boot 3.5 · Spring Web (JSON) · Spring Security (HTTP Basic, BCrypt) · Spring Data JPA (Hibernate) · PostgreSQL (H2 for quick runs/tests) · Bean Validation · springdoc-openapi (Swagger UI) · SLF4J + Logback · Spring MessageSource · Maven

---

## Database

| | PostgreSQL (default) | H2 (profile `h2`) |
|---|---|---|
| When to use | Main database | Quick run without installing anything; used by the tests |
| Connection | `jdbc:postgresql://localhost:5432/library_db` | `jdbc:h2:mem:library_db` (in memory) |
| User / password | `postgres` / `postgres` (change with `DB_USERNAME`, `DB_PASSWORD`, `DB_URL`) | `sa` / empty |
| Tables | created automatically by Hibernate (`ddl-auto: update`) | created on start, removed on stop |
| Demo data | inserted on first start (only if tables are empty) | inserted on every start |

Tables: `authors`, `books`, `categories`, `book_categories`, `reviews`, `app_users`.

---

## 1. How to run

### Option A — H2 (no database installation needed)

```bash
mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=h2      # Windows (or double-click run-app.cmd)
sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=h2     # macOS / Linux
```
In IntelliJ IDEA: *Run → Edit Configurations → LibraryApiApplication* → **Environment variables**:
`SPRING_PROFILES_ACTIVE=h2` (or VM options `-Dspring.profiles.active=h2`).

### Option B — PostgreSQL

1. Create the database `library_db` (pgAdmin → *Create → Database*) **or** run `docker compose up -d`.
2. If your password is not `postgres`, set `DB_PASSWORD` (and `DB_USERNAME` / `DB_URL` if needed).
3. `mvnw.cmd spring-boot:run`

### Open

| What | URL |
|---|---|
| **Swagger UI** (try every endpoint, incl. protected ones) | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| H2 console (profile `h2`) | http://localhost:8080/h2-console — JDBC URL `jdbc:h2:mem:library_db`, user `sa` |

### Production profile (logging)

```bash
mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=prod        # PostgreSQL + production logging
mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=h2,prod     # H2 + production logging
```

### Tests

```bash
mvnw.cmd test          # or double-click verify-build.cmd (result in build-log.txt)
```

---

## 2. Security

### Demo account (password stored as a BCrypt hash)

| Username | Password |
|---|---|
| `user` | `user123` |

### Access rules (`config/SecurityConfig.java`)

| Request | Who |
|---|---|
| Swagger UI, `/v3/api-docs`, `/uploads/**`, H2 console | everyone |
| `GET /api/**` (reading the catalogue) | everyone |
| `/api/profile` | authenticated |
| `POST` / `PUT` / `DELETE` on `/api/**` | authenticated |

### How it works

- **`SecurityConfig`**: `csrf.disable()`, `httpBasic(Customizer.withDefaults())`, `logout(Customizer.withDefaults())`, `SessionCreationPolicy.STATELESS`.
- **`AppUserDetailsService`**: implements `UserDetailsService`, loads the user from `app_users`.
- **`BCryptPasswordEncoder`**: hashes passwords in the database; used when checking login.
- **`JsonAuthenticationEntryPoint`**: returns **401** as JSON when credentials are missing.

### Using it

- **Swagger UI:** click **Authorize**, enter `user` / `user123`, then **Try it out**.
- **curl:** `curl -u user:user123 -X DELETE http://localhost:8080/api/reviews/1`

---

## 3. Centralized exception handling

`exception/GlobalExceptionHandler` (`@RestControllerAdvice`) turns exceptions into JSON:

```json
{
  "timestamp": "2026-12-24T10:15:30",
  "status": 404,
  "error": "ვერ მოიძებნა",
  "message": "წიგნი ვერ მოიძებნა (id: 99)",
  "path": "/api/books/99"
}
```
With `Accept-Language: en` the same error is `"error": "Not Found"`, `"message": "Book not found with id: 99"`
(see section 5).

| Status | When |
|---|---|
| 400 | validation errors (`@Valid`), bad parameters, malformed JSON |
| 401 | missing or wrong credentials |
| 404 | non-existent id / endpoint |
| 406 / 415 | response / request format other than JSON |
| 409 | duplicates and business rules |
| 500 | unexpected error, file storage failure (logged as ERROR with the stack trace) |

---

## 4. Logging

Spring Boot's built-in logging (**SLF4J + Logback**), configured in
[`src/main/resources/logback-spring.xml`](src/main/resources/logback-spring.xml).

### Appenders

| Appender | Target | Level / filter | Rolling policy |
|---|---|---|---|
| `CONSOLE` | console (colored) | profile level | — |
| `FILE` | `logs/library-api.log` | profile level | new file every day **or** at 10 MB, gzipped to `logs/archive/`, kept 30 days, max 1 GB |
| `ERROR_FILE` | `logs/library-api-error.log` | **ERROR only** (`ThresholdFilter`) | daily / 10 MB, kept 90 days, max 500 MB |

The folder is set by `logging.file.path` in `application.yml` (default `logs`, can be changed with
the `LOG_DIR` environment variable). The file name comes from `spring.application.name`.

### Pattern

```
2026-12-24 10:15:30.123 INFO  [http-nio-8080-exec-3] [3f2a9c1d] [user] ge.kiu.library.service.AuthorService - Author created: id=7, name='Ilia Chavchavadze'
   date/time              level  thread                request-id  user   logger                           message
```
`request-id` (also returned in the `X-Request-Id` response header) connects all lines of one request;
`user` is the authenticated user (`anonymous` otherwise). Both are put into the MDC.

### Profiles

| Profile | `ge.kiu.library` | everything else | Output |
|---|---|---|---|
| default / `h2` (development) | DEBUG | INFO | console + files |
| `prod` | INFO | WARN | files only |

### What is logged

| Flow | Example entries | Class |
|---|---|---|
| Every request | `POST /api/authors -> 201 (35 ms)` | `logging/RequestLoggingFilter` |
| CRUD | `Author created: id=7, name='Ilia Chavchavadze'`, `Book deleted: id=3, title='Dune'`, `Review created: id=12, bookId=4, rating=5` | services |
| Security | `Authentication failed for user 'user': BadCredentialsException`, `GET /api/profile -> 401 authentication required` | `logging/SecurityEventLogger`, `JsonAuthenticationEntryPoint` |
| Exceptions | 4xx as WARN: `GET /api/books/99 -> 404 Book not found with id: 99`; validation: field names only; 5xx as ERROR with stack trace (also in the error log) | `GlobalExceptionHandler` |

### What is never logged (safe logging)

- passwords (the demo user is logged as `username=user`, the password exists only as a BCrypt hash)
- the `Authorization` header / Basic token, request bodies, full query strings
- e-mail addresses of authors and reviewers (masked as `***@library.ge` in error messages)
- submitted values of invalid body / form fields (only the field names); a wrong URL parameter such as `sort=xyz` is named in its error entry
- log injection is prevented: line breaks inside a message are replaced in the log pattern (`%replace`), so a client cannot forge log lines

`logs/` is in `.gitignore`. The test `crudSecurityAndErrorEventsAreLoggedWithoutSecrets` checks the
log file for the CRUD, security and exception entries and that it contains no password or token.

---

## 5. Localization (i18n)

| | |
|---|---|
| Languages | **Georgian `ka` (primary / default)**, English `en` |
| Messages | [`messages.properties`](src/main/resources/messages.properties) (Georgian, fallback), [`messages_ka.properties`](src/main/resources/messages_ka.properties), [`messages_en.properties`](src/main/resources/messages_en.properties), UTF-8 |
| `MessageSource` | Spring Boot, configured in `application.yml` (`spring.messages.*`, `fallback-to-system-locale: false`) |
| Locale resolution | `config/LanguageLocaleResolver`: 1) `?lang=en` parameter, 2) `Accept-Language` header, 3) Georgian |
| Fallback | an unsupported language (e.g. `fr`) or a missing key → Georgian (`messages.properties`) |

### What is localized

| Kind | How |
|---|---|
| **Validation messages** | DTO annotations use keys, e.g. `@NotBlank(message = "{validation.book.title.required}")`; `config/I18nConfig` connects Bean Validation to the `MessageSource`. `{min}`, `{max}`, `{value}` come from the annotation. Default messages for `@Min` etc. on request parameters are translated too (`jakarta.validation.constraints.*.message`). |
| **Error responses** | custom exceptions carry a message key + arguments (`new ResourceNotFoundException("error.book.notFound", id)`); `GlobalExceptionHandler` translates `message` and the `error` title (`http.404` …). The 401 from Spring Security is translated in `JsonAuthenticationEntryPoint`. |
| **Status messages** | `GET /api/status` (public) and the `message` of `PUT /api/authors/{id}/books/discount` |
| **Swagger** | every endpoint has an optional `Accept-Language` header (ka / en) |

### Example

```bash
curl http://localhost:8080/api/status
# {"status":"UP","message":"ბიბლიოთეკის სერვისი მუშაობს","language":"ka","supportedLanguages":["ka","en"],...}

curl -H "Accept-Language: en" http://localhost:8080/api/status
# {"status":"UP","message":"The library service is running","language":"en",...}

curl "http://localhost:8080/api/books/99?lang=en"
# {"status":404,"error":"Not Found","message":"Book not found with id: 99",...}

curl -u user:user123 -H "Content-Type: application/json" -d "{\"firstName\":\"Nino\",\"lastName\":\"X\",\"email\":\"bad\"}" http://localhost:8080/api/authors
# {"status":400,"error":"არასწორი მოთხოვნა","message":"ვალიდაცია ვერ გაიარა",
#  "validationErrors":{"lastName":"გვარი უნდა შედგებოდეს 2-დან 50 სიმბოლომდე","email":"ელფოსტის ფორმატი არასწორია"}}
```

### Screenshots

Georgian status message (`/api/status?lang=ka`):

![Status in Georgian](docs/status-ka.png)

English status message (`/api/status?lang=en`):

![Status in English](docs/status-en.png)

Localized 404 error (`/api/books/99999?lang=ka`):

![404 error in Georgian](docs/error-ka.png)

---

## 6. Requirement checklist

### Assignment 2: Logging + i18n

| Requirement | Where |
|---|---|
| **Spring Boot's built-in logging** | SLF4J + Logback (`spring-boot-starter-logging`), `logback-spring.xml` |
| **Console appender** | `CONSOLE` (colored pattern) |
| **File appender: level, pattern, path and name** | `FILE` → `logs/library-api.log`, `logging.file.path`, `FILE_PATTERN` |
| **Rolling policy** | `SizeAndTimeBasedRollingPolicy`: daily + 10 MB, gzip archive, `maxHistory`, `totalSizeCap` |
| **Separate error logging** | `ERROR_FILE` → `logs/library-api-error.log` (`ThresholdFilter` ERROR) |
| **Profiles (dev / prod)** | `<springProfile name="!prod">` / `<springProfile name="prod">` + `prod` profile in `application.yml` |
| **Meaningful, safe entries: CRUD** | `AuthorService`, `BookService`, `CategoryService`, `ReviewService` |
| **… Security** | `SecurityEventLogger`, `JsonAuthenticationEntryPoint`, `RequestLoggingFilter` |
| **… Exceptions** | `GlobalExceptionHandler` (WARN 4xx / ERROR 5xx) |
| **No passwords or tokens** | see "What is never logged"; checked by a test |
| **`MessageSource` + locale resolution** | `spring.messages.*`, `LanguageLocaleResolver` (`Accept-Language`, `?lang=`) |
| **Primary language Georgian + English** | `messages.properties` / `messages_ka.properties` (ka), `messages_en.properties` (en) |
| **messages*.properties with fallback** | unknown language / key → Georgian; `fallback-to-system-locale: false` |
| **Localized validation messages** | DTOs (`{validation.*}`), `I18nConfig` |
| **Localized error responses** | `LocalizedException` + `GlobalExceptionHandler`, `JsonAuthenticationEntryPoint` |
| **Localized status messages** | `StatusController` (`/api/status`), discount response |
| **Tests** | `LibraryApiIntegrationTest`: Georgian default, header / parameter / fallback, validation, 401, status, log file |

### Assignment 1 (still included)

| Requirement | Where |
|---|---|
| **`@RestController`, JSON only** | `AuthorController`, `BookController`, `CategoryController`, `ReviewController`, `ProfileController` (`produces = application/json`) |
| **CRUD: GET, POST, PUT, DELETE** | authors, books, categories, reviews |
| **`SecurityConfig`** | `config/SecurityConfig.java` |
| **Protected endpoints, public Swagger** | `/api/profile` and POST/PUT/DELETE require login; Swagger UI and GET are public |
| **HTTP Basic** | `httpBasic(Customizer.withDefaults())` |
| **Logout** | `logout(Customizer.withDefaults())` |
| **CSRF disabled** | `csrf(csrf -> csrf.disable())` |
| **`UserDetailsService` + DB** | `AppUserDetailsService` + `AppUser` + `AppUserRepository` |
| **`BCryptPasswordEncoder`** | bean in `SecurityConfig` |
| **`@RestControllerAdvice`** | `GlobalExceptionHandler` |
| **Swagger / OpenAPI** | springdoc + `OpenApiConfig` (Authorize / basicAuth) + `@Operation` |

---

## 7. REST endpoints

### Profile and status
| Method | Path | Access |
|---|---|---|
| GET | `/api/profile` | authenticated |
| GET | `/api/status` | everyone (localized status message) |

### Authors / Books / Categories / Reviews
Same midterm CRUD API under `/api/authors`, `/api/books`, `/api/categories`, `/api/reviews`.
GET is public; POST, PUT and DELETE require authentication.

---

## 8. Project structure

```
src/main/java/ge/kiu/library
├── LibraryApiApplication.java
├── config/       SecurityConfig, OpenApiConfig, WebConfig, DataInitializer,
│                 JsonAuthenticationEntryPoint, I18nConfig, LanguageLocaleResolver
├── controller/   AuthorController, BookController, CategoryController,
│                 ReviewController, ProfileController, StatusController
├── dto/
├── entity/       Author, Book, Category, Review, AppUser, Role
├── exception/    LocalizedException + custom exceptions, GlobalExceptionHandler
├── logging/      RequestLoggingFilter, SecurityEventLogger
├── repository/
└── service/      AuthorService, BookService, CategoryService, ReviewService,
                  UserService, AppUserDetailsService, FileStorageService, CoverArtService,
                  LocalizedMessageService

src/main/resources
├── application.yml            (profiles: default/PostgreSQL, h2, prod; messages; logging path)
├── logback-spring.xml         (console, rolling file, error file, dev/prod)
├── messages.properties        (Georgian, fallback)
├── messages_ka.properties     (Georgian)
└── messages_en.properties     (English)
```
