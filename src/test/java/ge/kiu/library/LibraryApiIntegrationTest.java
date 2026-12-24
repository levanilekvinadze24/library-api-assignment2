package ge.kiu.library;

import ge.kiu.library.dto.ErrorResponse;
import ge.kiu.library.entity.AppUser;
import ge.kiu.library.entity.Author;
import ge.kiu.library.entity.Book;
import ge.kiu.library.exception.FileStorageException;
import ge.kiu.library.exception.GlobalExceptionHandler;
import ge.kiu.library.logging.RequestLoggingFilter;
import ge.kiu.library.repository.AppUserRepository;
import ge.kiu.library.repository.AuthorRepository;
import ge.kiu.library.repository.BookRepository;
import ge.kiu.library.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests against an in-memory H2 database filled with the demo data
 * (6 authors, 5 categories, 11 books, 11 reviews, user/user123).
 * Every test is rolled back.
 *
 * Three MockMvc clients are used:
 *  - mockMvc:   sends user/user123 (HTTP Basic) and Accept-Language: en, used by the functional tests
 *  - anonymous: sends no credentials and Accept-Language: en, used with httpBasic(...) by the security tests
 *  - plain:     sends nothing extra, so the API answers in its default language (Georgian), used by the i18n tests
 *
 * Log files are written to target/test-logs, so the logging test can read them.
 */
@SpringBootTest(properties = {
        "app.upload.dir=target/test-uploads",
        "logging.file.path=target/test-logs"
})
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@Transactional
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class LibraryApiIntegrationTest {

    // a tiny valid PNG header is enough for the upload test
    private static final byte[] PNG_BYTES = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    private static final Path LOG_FILE = Path.of("target/test-logs/library-api.log");
    private static final Path ERROR_LOG_FILE = Path.of("target/test-logs/library-api-error.log");

    private final MockMvc mockMvc;
    private final MockMvc anonymous;
    private final MockMvc plain;
    private final GlobalExceptionHandler exceptionHandler;
    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;
    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;

    // Constructor injection in tests too (enabled by @TestConstructor above)
    LibraryApiIntegrationTest(WebApplicationContext context, MockMvc plain,
                              RequestLoggingFilter requestLoggingFilter,
                              GlobalExceptionHandler exceptionHandler,
                              AuthorRepository authorRepository, BookRepository bookRepository,
                              CategoryRepository categoryRepository, AppUserRepository appUserRepository,
                              PasswordEncoder passwordEncoder) {
        String userCredentials = Base64.getEncoder()
                .encodeToString("user:user123".getBytes(StandardCharsets.UTF_8));
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(requestLoggingFilter)
                .apply(springSecurity())
                .defaultRequest(get("/")
                        .header(HttpHeaders.AUTHORIZATION, "Basic " + userCredentials)
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .build();
        this.anonymous = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(requestLoggingFilter)
                .apply(springSecurity())
                .defaultRequest(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .build();
        this.plain = plain;
        this.exceptionHandler = exceptionHandler;
        this.authorRepository = authorRepository;
        this.bookRepository = bookRepository;
        this.categoryRepository = categoryRepository;
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ---------------- pagination & sorting ----------------

    @Test
    void booksArePaginatedAndSorted() throws Exception {
        mockMvc.perform(get("/api/books").param("page", "0").param("size", "3").param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.totalPages").value(4))
                .andExpect(jsonPath("$.content[0].title").value("The Lord of the Rings"));
    }

    @Test
    void authorsUseExplicitPageRequestAndSort() throws Exception {
        mockMvc.perform(get("/api/authors")
                        .param("page", "0").param("size", "2")
                        .param("sortBy", "birthDate").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].lastName").value("Rowling"))
                .andExpect(jsonPath("$.totalElements").value(6));
    }

    @Test
    void booksCanBeFilteredByCategoryAndYear() throws Exception {
        Long mysteryId = categoryRepository.findByNameIgnoreCase("Mystery").orElseThrow().getId();

        mockMvc.perform(get("/api/books").param("categoryId", mysteryId.toString()).param("maxYear", "1935"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Murder on the Orient Express"));
    }

    @Test
    void unsupportedSortFieldReturns400() throws Exception {
        mockMvc.perform(get("/api/books").param("sort", "password,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", startsWith("Cannot sort by \"password\"")));
    }

    // ---------------- validation ----------------

    @Test
    void invalidAuthorReturns400WithFieldErrors() throws Exception {
        String body = """
                {"firstName": "", "lastName": "X", "email": "not-an-email"}
                """;
        mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.firstName").exists())
                .andExpect(jsonPath("$.validationErrors.lastName").exists())
                .andExpect(jsonPath("$.validationErrors.email").value("Email must be a valid email address"));
    }

    @Test
    void invalidRequestParamReturns400() throws Exception {
        mockMvc.perform(get("/api/books/top-rated").param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.limit").exists());
    }

    // ---------------- CRUD ----------------

    @Test
    void createUpdateAndDeleteAuthor() throws Exception {
        String body = """
                {"firstName": "Mikheil", "lastName": "Javakhishvili", "email": "mikheil@library.ge",
                 "nationality": "Georgian", "birthDate": "1880-11-08"}
                """;
        MvcResult result = mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.fullName").value("Mikheil Javakhishvili"))
                .andReturn();
        Long id = authorRepository.findByEmailIgnoreCase("mikheil@library.ge").orElseThrow().getId();
        assertThat(result.getResponse().getHeader("Location")).endsWith("/api/authors/" + id);

        // duplicate email -> 409
        mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());

        String update = """
                {"firstName": "Mikheil", "lastName": "Javakhishvili", "email": "mikheil@library.ge",
                 "nationality": "Georgia"}
                """;
        mockMvc.perform(put("/api/authors/{id}", id).contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nationality").value("Georgia"));

        mockMvc.perform(delete("/api/authors/{id}", id)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/authors/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void authorWithBooksCannotBeDeleted() throws Exception {
        Long orwellId = authorRepository.findByEmailIgnoreCase("orwell@library.ge").orElseThrow().getId();
        mockMvc.perform(delete("/api/authors/{id}", orwellId))
                .andExpect(status().isConflict());
    }

    @Test
    void createBookWithUnknownAuthorReturns404() throws Exception {
        String body = """
                {"title": "Ghost", "isbn": "9781111111111", "publishedYear": 2020, "price": 5.00, "authorId": 9999}
                """;
        mockMvc.perform(post("/api/books").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void manyToManyCategoriesCanBeChanged() throws Exception {
        Book robot = bookRepository.findByIsbn("9780553382563").orElseThrow();
        Long classicId = categoryRepository.findByNameIgnoreCase("Classic").orElseThrow().getId();

        mockMvc.perform(post("/api/books/{b}/categories/{c}", robot.getId(), classicId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[*].name", hasItem("Classic")));

        mockMvc.perform(delete("/api/books/{b}/categories/{c}", robot.getId(), classicId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories.length()").value(1));
    }

    // ---------------- custom queries ----------------

    @Test
    void statisticsQueriesWork() throws Exception {
        mockMvc.perform(get("/api/authors/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].bookCount").value(2));

        mockMvc.perform(get("/api/categories/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].categoryName").value("Classic"))
                .andExpect(jsonPath("$[0].bookCount").value(7));

        mockMvc.perform(get("/api/books/top-rated").param("limit", "3").param("minReviews", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].averageRating").value(4.5));
    }

    @Test
    void bulkDiscountUpdatesPrices() throws Exception {
        Long orwellId = authorRepository.findByEmailIgnoreCase("orwell@library.ge").orElseThrow().getId();

        mockMvc.perform(put("/api/authors/{id}/books/discount", orwellId).param("percent", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedBooks").value(2))
                .andExpect(jsonPath("$.message").value("A 10% discount was applied to 2 book(s)"));

        mockMvc.perform(get("/api/books/isbn/{isbn}", "9780451524935"))
                .andExpect(jsonPath("$.price").value(8.99));
    }

    @Test
    void derivedQueryEndpointsWork() throws Exception {
        mockMvc.perform(get("/api/books/affordable").param("fromYear", "1940").param("toYear", "1960")
                        .param("maxPrice", "9.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].publishedYear", everyItem(org.hamcrest.Matchers.lessThanOrEqualTo(1960))))
                .andExpect(jsonPath("$[0].title").value("Animal Farm"));

        mockMvc.perform(get("/api/categories/by-name").param("name", "fantasy"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fantasy"));
    }

    @Test
    void reviewsCanBeAddedAndAveraged() throws Exception {
        Book none = bookRepository.findByIsbn("9780062073488").orElseThrow();
        String review = """
                {"reviewerName": "Keti", "reviewerEmail": "keti@example.com", "rating": 4, "comment": "Clever!"}
                """;
        mockMvc.perform(post("/api/books/{id}/reviews", none.getId())
                        .contentType(MediaType.APPLICATION_JSON).content(review))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookTitle").value("And Then There Were None"));

        mockMvc.perform(get("/api/books/{id}/reviews/average", none.getId()))
                .andExpect(jsonPath("$.averageRating").value(4.0));

        String invalid = """
                {"reviewerName": "K", "rating": 7}
                """;
        mockMvc.perform(post("/api/books/{id}/reviews", none.getId())
                        .contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.rating").value("Rating must be between 1 and 5"));
    }

    // ---------------- file upload ----------------

    @Test
    void coverImageIsStoredOnDiskAndPathSavedInDatabase() throws Exception {
        Book hobbit = bookRepository.findByIsbn("9780547928227").orElseThrow();
        MockMultipartFile file = new MockMultipartFile("file", "hobbit.png", "image/png", PNG_BYTES);

        mockMvc.perform(multipart("/api/books/{id}/cover", hobbit.getId()).file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverImageName", endsWith(".png")))
                .andExpect(jsonPath("$.coverImagePath", startsWith("target/test-uploads/covers/")))
                .andExpect(jsonPath("$.coverImageUrl", startsWith("/uploads/covers/")));

        Book saved = bookRepository.findById(hobbit.getId()).orElseThrow();
        assertThat(saved.getCoverImagePath()).isNotNull();
        assertThat(Files.exists(Path.of(saved.getCoverImagePath()))).isTrue();

        // the stored file is publicly downloadable as a static resource
        anonymous.perform(get("/uploads/covers/{name}", saved.getCoverImageName()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PNG_BYTES));
    }

    @Test
    void nonImageUploadIsRejected() throws Exception {
        Book hobbit = bookRepository.findByIsbn("9780547928227").orElseThrow();
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes());

        mockMvc.perform(multipart("/api/books/{id}/cover", hobbit.getId()).file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", startsWith("Only image files are allowed")));
    }

    @Test
    void bookCanBeCreatedWithCoverUsingModelAttribute() throws Exception {
        Author dumbadze = authorRepository.findByEmailIgnoreCase("dumbadze@library.ge").orElseThrow();
        Long classicId = categoryRepository.findByNameIgnoreCase("Classic").orElseThrow().getId();
        MockMultipartFile cover = new MockMultipartFile("cover", "sun.png", "image/png", PNG_BYTES);

        mockMvc.perform(multipart("/api/books/with-cover").file(cover)
                        .param("title", "I See the Sun")
                        .param("isbn", "9789941000028")
                        .param("publishedYear", "1962")
                        .param("pages", "180")
                        .param("price", "9.50")
                        .param("authorId", dumbadze.getId().toString())
                        .param("categoryIds", classicId.toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorName").value("Nodar Dumbadze"))
                .andExpect(jsonPath("$.coverImageName", endsWith(".png")))
                .andExpect(jsonPath("$.categories[0].name").value("Classic"));

        // validation also works for @ModelAttribute
        mockMvc.perform(multipart("/api/books/with-cover").param("title", "").param("isbn", "123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.title").exists())
                .andExpect(jsonPath("$.validationErrors.isbn").exists())
                .andExpect(jsonPath("$.validationErrors.authorId").exists());
    }

    // ---------------- Spring Security ----------------

    @Test
    void publicReadsWorkWithoutLoginButWritesNeedAuthentication() throws Exception {
        anonymous.perform(get("/api/books"))
                .andExpect(status().isOk());

        String body = """
                {"firstName": "Ilia", "lastName": "Chavchavadze", "email": "ilia@library.ge"}
                """;
        anonymous.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message", startsWith("Authentication required")));

        anonymous.perform(post("/api/authors").with(httpBasic("user", "user123"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void profileAndDeletesRequireAuthentication() throws Exception {
        anonymous.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        anonymous.perform(get("/api/profile").with(httpBasic("user", "wrong-password")))
                .andExpect(status().isUnauthorized());

        anonymous.perform(get("/api/profile").with(httpBasic("user", "user123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("user"))
                .andExpect(jsonPath("$.password").doesNotExist());

        AppUser saved = appUserRepository.findByUsernameIgnoreCase("user").orElseThrow();
        assertThat(saved.getPassword()).startsWith("$2").isNotEqualTo("user123");
        assertThat(passwordEncoder.matches("user123", saved.getPassword())).isTrue();

        // PUT also needs a logged-in user
        Long fantasyId = categoryRepository.findByNameIgnoreCase("Fantasy").orElseThrow().getId();
        anonymous.perform(put("/api/categories/{id}", fantasyId).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Fantasy", "description": "Changed"}
                                """))
                .andExpect(status().isUnauthorized());

        Book robot = bookRepository.findByIsbn("9780553382563").orElseThrow();
        anonymous.perform(delete("/api/books/{id}", robot.getId()))
                .andExpect(status().isUnauthorized());
        anonymous.perform(delete("/api/books/{id}", robot.getId()).with(httpBasic("user", "user123")))
                .andExpect(status().isNoContent());
        anonymous.perform(get("/api/books/{id}", robot.getId()))
                .andExpect(status().isNotFound());
    }

    // ---------------- centralized exception handling ----------------

    @Test
    void notFoundIsReturnedAsJson() throws Exception {
        anonymous.perform(get("/api/books/{id}", 99999))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Book not found with id: 99999"))
                .andExpect(jsonPath("$.path").value("/api/books/99999"));
    }

    // ---------------- Swagger / OpenAPI ----------------

    @Test
    void openApiDocumentationIsPublicAndDescribesBasicAuth() throws Exception {
        anonymous.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Library Management API"))
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(jsonPath("$.paths['/api/profile']").exists());
    }

    // ---------------- Localization (i18n) ----------------

    @Test
    void errorsAreInGeorgianByDefault() throws Exception {
        plain.perform(get("/api/books/{id}", 99999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("ვერ მოიძებნა"))
                .andExpect(jsonPath("$.message").value("წიგნი ვერ მოიძებნა (id: 99999)"));
    }

    @Test
    void languageIsChosenByAcceptLanguageHeaderOrLangParameter() throws Exception {
        plain.perform(get("/api/books/{id}", 99999).header(HttpHeaders.ACCEPT_LANGUAGE, "en-US,en;q=0.9"))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Book not found with id: 99999"));

        plain.perform(get("/api/books/{id}", 99999).param("lang", "en"))
                .andExpect(jsonPath("$.message").value("Book not found with id: 99999"));

        // ?lang= wins over the header
        plain.perform(get("/api/books/{id}", 99999).param("lang", "ka").header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(jsonPath("$.message").value("წიგნი ვერ მოიძებნა (id: 99999)"));

        // unsupported language -> fallback to Georgian
        plain.perform(get("/api/books/{id}", 99999).header(HttpHeaders.ACCEPT_LANGUAGE, "fr"))
                .andExpect(jsonPath("$.message").value("წიგნი ვერ მოიძებნა (id: 99999)"));
    }

    @Test
    void validationMessagesAreLocalized() throws Exception {
        String body = """
                {"firstName": "Nino", "lastName": "X", "email": "not-an-email"}
                """;
        plain.perform(post("/api/authors").with(httpBasic("user", "user123"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("არასწორი მოთხოვნა"))
                .andExpect(jsonPath("$.message").value("ვალიდაცია ვერ გაიარა"))
                .andExpect(jsonPath("$.validationErrors.email").value("ელფოსტის ფორმატი არასწორია"))
                .andExpect(jsonPath("$.validationErrors.lastName").value("გვარი უნდა შედგებოდეს 2-დან 50 სიმბოლომდე"));

        plain.perform(post("/api/authors").with(httpBasic("user", "user123"))
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors.lastName").value("Last name must be between 2 and 50 characters"));

        // constraints on request parameters use the localized default messages
        plain.perform(get("/api/books/top-rated").param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.limit").value("უნდა იყოს 1 ან მეტი"));
        plain.perform(get("/api/books/top-rated").param("limit", "0").param("lang", "en"))
                .andExpect(jsonPath("$.validationErrors.limit").value("must be greater than or equal to 1"));
    }

    @Test
    void conflictAndUnauthorizedMessagesAreLocalized() throws Exception {
        plain.perform(post("/api/categories").with(httpBasic("user", "user123"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name": "Fantasy"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("კონფლიქტი"))
                .andExpect(jsonPath("$.message").value("კატეგორია „Fantasy“ უკვე არსებობს"));

        // 401 comes from a security filter, before any controller, and is still localized
        plain.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("ავტორიზაცია საჭიროა"))
                .andExpect(jsonPath("$.message", startsWith("საჭიროა ავტორიზაცია")));
        plain.perform(get("/api/profile").header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message", startsWith("Authentication required")));
    }

    @Test
    void statusMessageIsLocalized() throws Exception {
        plain.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.language").value("ka"))
                .andExpect(jsonPath("$.message").value("ბიბლიოთეკის სერვისი მუშაობს"))
                .andExpect(jsonPath("$.supportedLanguages", hasItems("ka", "en")));

        plain.perform(get("/api/status").header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(jsonPath("$.language").value("en"))
                .andExpect(jsonPath("$.message").value("The library service is running"));
    }

    // ---------------- Logging ----------------

    @Test
    void crudSecurityAndErrorEventsAreLoggedWithoutSecrets() throws Exception {
        String lastName = "Log" + UUID.randomUUID().toString().substring(0, 8);
        String body = """
                {"firstName": "Akaki", "lastName": "%s", "email": "%s@library.ge"}
                """.formatted(lastName, lastName.toLowerCase());

        mockMvc.perform(post("/api/authors").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().exists(RequestLoggingFilter.REQUEST_ID_HEADER));
        anonymous.perform(get("/api/profile").with(httpBasic("user", "wrong-secret-42")))
                .andExpect(status().isUnauthorized());
        anonymous.perform(get("/api/books/{id}", 424242))
                .andExpect(status().isNotFound());

        String log = Files.readString(LOG_FILE, StandardCharsets.UTF_8);
        // CRUD flow
        assertThat(log).contains("Author created").contains("Akaki " + lastName);
        assertThat(log).contains("POST /api/authors -> 201");
        // Security flow
        assertThat(log).contains("Authentication failed for user 'user': BadCredentialsException");
        assertThat(log).contains("GET /api/profile -> 401");
        // Exception flow
        assertThat(log).contains("GET /api/books/424242 -> 404 Book not found with id: 424242");
        // nothing secret: no passwords, no Basic token, no e-mail addresses of the new author
        assertThat(log)
                .doesNotContain("user123")
                .doesNotContain("wrong-secret-42")
                .doesNotContain("dXNlcjp1c2VyMTIz")
                .doesNotContain(lastName.toLowerCase() + "@library.ge");
        // separate error log file exists
        assertThat(ERROR_LOG_FILE).exists();
    }

    @Test
    void serverErrorsGoToTheSeparateErrorLogAndDetailsAreNotSentToTheClient() throws Exception {
        String marker = "simulated-" + UUID.randomUUID();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/simulated");
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        try {
            ErrorResponse unexpected = exceptionHandler
                    .handleUnexpected(new IllegalStateException(marker), request).getBody();
            assertThat(unexpected).isNotNull();
            assertThat(unexpected.status()).isEqualTo(500);
            assertThat(unexpected.message()).isEqualTo("Unexpected server error");

            // a disk problem is a server error, not a bad request
            var storage = exceptionHandler.handleFileStorage(new FileStorageException(
                    new IOException(marker + "-disk"), "error.file.storeFailed", "cover.png"), request);
            assertThat(storage.getStatusCode().value()).isEqualTo(500);
        } finally {
            LocaleContextHolder.resetLocaleContext();
        }

        String errorLog = Files.readString(ERROR_LOG_FILE, StandardCharsets.UTF_8);
        assertThat(errorLog)
                .contains("ERROR")
                .contains("Unexpected error on GET /api/simulated")
                .contains("IllegalStateException: " + marker)
                .contains("IOException: " + marker + "-disk");
        assertThat(errorLog).doesNotContain(" WARN ").doesNotContain(" INFO ");
    }

    @Test
    void lineBreaksFromTheClientCannotForgeLogLines() throws Exception {
        String marker = "Forged" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Safe\\n%s"}
                        """.formatted(marker)))
                .andExpect(status().isCreated());

        assertThat(Files.readAllLines(LOG_FILE, StandardCharsets.UTF_8))
                .anyMatch(line -> line.contains("Category created") && line.contains(marker))
                .noneMatch(line -> line.startsWith(marker));
    }

    @Test
    void wrongFormValueAndUnsupportedFormatAreLocalized() throws Exception {
        plain.perform(multipart("/api/books/with-cover").param("price", "abc")
                        .with(httpBasic("user", "user123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.price").value("მნიშვნელობის ფორმატი არასწორია"));

        plain.perform(get("/api/status").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable())
                .andExpect(jsonPath("$.message").value("სერვისი პასუხს მხოლოდ JSON ფორმატში აბრუნებს"));
    }
}
