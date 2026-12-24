package ge.kiu.library.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Incoming payload for creating / updating an author (validated with @Valid in the controller). */
public record AuthorRequest(

        @NotBlank(message = "{validation.author.firstName.required}")
        @Size(min = 2, max = 50, message = "{validation.author.firstName.size}")
        String firstName,

        @NotBlank(message = "{validation.author.lastName.required}")
        @Size(min = 2, max = 50, message = "{validation.author.lastName.size}")
        String lastName,

        @NotBlank(message = "{validation.author.email.required}")
        @Email(message = "{validation.author.email.invalid}")
        @Size(max = 100, message = "{validation.author.email.size}")
        String email,

        @Size(max = 50, message = "{validation.author.nationality.size}")
        String nationality,

        @Past(message = "{validation.author.birthDate.past}")
        LocalDate birthDate,

        @Size(max = 1000, message = "{validation.author.biography.size}")
        String biography
) {
}
