package ge.kiu.library.config;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/**
 * Localization (i18n).
 *
 * The MessageSource itself is created by Spring Boot from application.yml (spring.messages.*):
 * messages.properties (Georgian, fallback), messages_ka.properties, messages_en.properties.
 * This class connects Bean Validation to the same MessageSource, so annotation messages such as
 * {validation.book.title.required} are translated into the language of the current request.
 */
@Configuration
public class I18nConfig {

    @Bean
    public LocalValidatorFactoryBean validator(MessageSource messageSource) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setValidationMessageSource(messageSource);
        return validator;
    }
}
