package ge.kiu.library.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Swagger UI: http://localhost:8080/swagger-ui.html
 * The basicAuth scheme adds an Authorize button for protected endpoints.
 * Every operation also gets an optional Accept-Language header (ka / en) to try the localization.
 */
@Configuration
public class OpenApiConfig {

    public static final String BASIC_AUTH = "basicAuth";

    @Bean
    public OpenAPI libraryOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Library Management API")
                        .version("2.0.0")
                        .description("""
                                Secure RESTful web service for a library: Authors, Books, Categories and Reviews.

                                **Authentication:** HTTP Basic. Click **Authorize** and use the demo account
                                `user` / `user123`.

                                **Access rules:** GET requests and Swagger UI are public; `/api/profile` and
                                POST / PUT / DELETE require authentication. Errors are returned as JSON.

                                **Languages (i18n):** Georgian (`ka`, default) and English (`en`).
                                Choose with the `Accept-Language` header or the `?lang=` parameter;
                                error, validation and status messages are returned in that language."""))
                .components(new Components().addSecuritySchemes(BASIC_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("basic")
                        .description("Username and password of a user stored in the database")))
                .addSecurityItem(new SecurityRequirement().addList(BASIC_AUTH));
    }

    /** Adds an optional Accept-Language header to every endpoint in Swagger UI. */
    @Bean
    public OperationCustomizer acceptLanguageHeader() {
        return (operation, handlerMethod) -> operation.addParametersItem(new HeaderParameter()
                .name("Accept-Language")
                .required(false)
                .description("Response language: ka (Georgian, default) or en (English)")
                .schema(new StringSchema()._enum(List.of("ka", "en"))._default("ka")));
    }
}
