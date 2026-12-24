package ge.kiu.library.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(

        @NotBlank(message = "{validation.review.reviewerName.required}")
        @Size(min = 2, max = 60, message = "{validation.review.reviewerName.size}")
        String reviewerName,

        @Email(message = "{validation.review.reviewerEmail.invalid}")
        @Size(max = 100, message = "{validation.review.reviewerEmail.size}")
        String reviewerEmail,

        @NotNull(message = "{validation.review.rating.required}")
        @Min(value = 1, message = "{validation.review.rating.range}")
        @Max(value = 5, message = "{validation.review.rating.range}")
        Integer rating,

        @Size(max = 1000, message = "{validation.review.comment.size}")
        String comment
) {
}
