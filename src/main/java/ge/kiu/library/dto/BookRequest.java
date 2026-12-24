package ge.kiu.library.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Set;

/** Incoming JSON payload for creating / updating a book (bound with @RequestBody + @Valid). */
public record BookRequest(

        @NotBlank(message = "{validation.book.title.required}")
        @Size(max = 200, message = "{validation.book.title.size}")
        String title,

        @NotBlank(message = "{validation.book.isbn.required}")
        @Pattern(regexp = ValidationPatterns.ISBN, message = ValidationPatterns.ISBN_MESSAGE)
        String isbn,

        @NotNull(message = "{validation.book.publishedYear.required}")
        @Min(value = 1450, message = "{validation.book.publishedYear.min}")
        @Max(value = 2100, message = "{validation.book.publishedYear.max}")
        Integer publishedYear,

        @Min(value = 1, message = "{validation.book.pages.min}")
        @Max(value = 20000, message = "{validation.book.pages.max}")
        Integer pages,

        @NotNull(message = "{validation.book.price.required}")
        @DecimalMin(value = "0.00", message = "{validation.book.price.negative}")
        @Digits(integer = 8, fraction = 2, message = "{validation.book.price.digits}")
        BigDecimal price,

        @Size(max = 2000, message = "{validation.book.description.size}")
        String description,

        @NotNull(message = "{validation.book.authorId.required}")
        @Positive(message = "{validation.book.authorId.positive}")
        Long authorId,

        @Size(max = 10, message = "{validation.book.categories.size}")
        Set<@NotNull @Positive Long> categoryIds
) {
}
